package jp.m.multi.service.academic;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ConcurrentModificationException;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import javax.sql.DataSource;
import jp.m.multi.dao.Jdbc;
import jp.m.multi.dao.academic.EnrollmentDao;
import jp.m.multi.dto.academic.EnrollmentPage;
import jp.m.multi.dto.academic.EnrollmentPage.Student;
import jp.m.multi.dto.academic.EnrollmentPage.Subject;
import jp.m.multi.dto.academic.EnrollmentPage.Term;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;

public final class EnrollmentService {
    private final DataSource source;
    private final Clock clock;
    private final EnrollmentDao dao = new EnrollmentDao();

    public EnrollmentService(DataSource source, Clock clock) {
        this.source = source;
        this.clock = clock;
    }

    public EnrollmentPage load(LoginUserDto actor, long student, long term, long course, String status)
            throws SQLException {
        requireStaff(actor);
        try (var c = source.getConnection()) {
            // 表示中に別の教職員が保存しても、所属と履修には同じ時点の版を使う。
            c.setReadOnly(true);
            c.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            c.setAutoCommit(false);
            try {
                var page = read(c, student, term, course, status, false);
                c.commit();
                return page;
            } catch (RuntimeException | SQLException failure) {
                c.rollback();
                throw failure;
            }
        }
    }

    private EnrollmentPage read(Connection c, long studentId, long termId, long courseId,
            String status, boolean lock) throws SQLException {
        var student = dao.student(c, studentId, lock);
        var terms = dao.terms(c, studentId, lock);
        if (termId == 0 && courseId == 0 && status.isEmpty()) {
            return new EnrollmentPage(student, terms, null, List.of(), null, "", List.of(), List.of(), "", "");
        }
        var term = terms.stream().filter(t -> t.id() == termId).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("学期を確認してください。"));
        String reason = readOnlyReason(student, terms, term, LocalDate.now(clock));
        var courses = dao.courses(c, term, lock);
        if (term.courseId() == 0 && courseId == 0 && status.isEmpty()) {
            return new EnrollmentPage(student, terms, term, courses, null, "", List.of(), List.of(), "", reason);
        }
        if (term.courseId() != 0 && courseId == 0 && status.isEmpty()) status = term.status();
        if (!Set.of("ENROLLED","LEAVE").contains(status)) throw new IllegalArgumentException("在籍区分を選んでください。");
        long id = courseId == 0 ? term.courseId() : courseId;
        var course = courses.stream().filter(x -> x.id() == id).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("この学期の教育課程を選んでください。"));
        var subjects = dao.subjects(c, studentId, id, lock);
        var previous = term.courseId() == 0 ? List.<Subject>of()
                : (term.courseId() == id ? subjects : dao.subjects(c, studentId, term.courseId(), lock))
                    .stream().filter(Subject::enrolled).toList();
        // 開講・所属・個別の履修をまとめて比較し、別画面からの変更や二重送信を検出する。
        String revision = digest(List.of(student, term, course, status, subjects, previous).toString());
        return new EnrollmentPage(student, terms, term, courses, course, status, subjects, previous, revision, reason);
    }

    static String readOnlyReason(Student student, List<Term> terms, Term term, LocalDate today) {
        if (!today.isBefore(term.start())) return "学期が始まったため、所属・履修は変更できません。";
        if (student.exitOn() != null && !student.exitOn().isAfter(term.start())) return "卒業・退学日以降の学期です。";
        if (term.courseId() == 0 && term.number() == 2
                && terms.stream().noneMatch(t -> t.courseId() != 0 && t.start().isBefore(term.start()))) {
            return "途中入学には対応していません。初めての所属は前期から登録してください。";
        }
        return "";
    }

    public void save(LoginUserDto actor, long student, long term, long course, String status,
            String revision, Set<Long> electives) throws SQLException {
        requireStaff(actor);
        if (student <= 0 || term <= 0 || course <= 0 || status.isEmpty() || revision.isEmpty()) {
            throw new IllegalArgumentException("登録内容を確認してください。");
        }
        try {
            Jdbc.transaction(source, c -> {
                var page = read(c, student, term, course, status, true);
                if (!page.readOnlyReason().isEmpty()) throw new IllegalArgumentException(page.readOnlyReason());
                if (!page.revision().equals(revision)) {
                    throw new ConcurrentModificationException("所属・履修または開講情報が更新されました。再表示してください。");
                }
                var changes = changes(page, electives);
                if (page.term().courseId() != 0 && !page.isCorrection() && changes.isEmpty()) {
                    throw new IllegalArgumentException("所属・履修に変更がありません。");
                }
                dao.apply(c, page, changes);
            });
        } catch (SQLException e) {
            if ("45000".equals(e.getSQLState())) {
                throw new IllegalArgumentException(constraintMessage(e.getMessage()), e);
            }
            if (e.getErrorCode() == 1217 || e.getErrorCode() == 1451) {
                throw new IllegalArgumentException("出欠や成績の実績がある所属・履修は変更できません。", e);
            }
            if (Set.of(1062, 1205, 1213, 1216, 1452).contains(e.getErrorCode())) {
                throw new ConcurrentModificationException("他の登録と競合しました。学期を再表示してください。", e);
            }
            throw e;
        }
    }

    static String constraintMessage(String detail) {
        // SQL本文・個人情報はエラー画面に出さず、DBの業務エラーを対処できる案内へ変換する。
        if (detail != null) {
            if (detail.contains("学期開始前")) return "学期が始まったため、選択履修を変更できません。";
            if (detail.contains("生徒") && detail.contains("重複")) {
                return "同じ時間帯に複数の授業が入ります。選択科目と時間割を確認してください。";
            }
            if (detail.contains("座席")) return "授業の座席割当に競合があります。座席表を確認してください。";
            if (detail.contains("時限時刻")) return "週時間割の時限の開始・終了時刻を設定してください。";
            if (detail.contains("対象者")) return "出欠の記録がある授業では履修者を変更できません。";
        }
        return "履修を保存できません。学期の開始日、授業時間の重複、座席や時限の設定を確認してください。";
    }

    static List<Subject> changes(EnrollmentPage page, Set<Long> electives) {
        var selected = changes(page.subjects(), page.status(), electives);
        if (!page.isCorrection()) return selected;
        // 新課程の科目IDだけを受け付け、旧課程の選択履修を同名科目に自動移行しない。
        return java.util.stream.Stream.concat(page.previous().stream(), selected.stream()).toList();
    }

    static List<Subject> changes(List<Subject> subjects, String status, Set<Long> electives) {
        var unknown = new HashSet<>(electives);
        if ("ENROLLED".equals(status)) {
            for (var s : subjects) if ("ELECTIVE".equals(s.requirement())) unknown.remove(s.id());
        }
        if (!unknown.isEmpty()) throw new IllegalArgumentException("この所属の選択科目だけを指定してください。");
        if ("LEAVE".equals(status)) return List.of();
        return subjects.stream().filter(s -> s.id() != 0 &&
                s.enrolled() != ("REQUIRED".equals(s.requirement()) || electives.contains(s.id()))).toList();
    }

    private static String digest(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void requireStaff(LoginUserDto actor) {
        if (actor == null || actor.getAccountType() != AccountType.STAFF) throw new SecurityException();
    }
}
