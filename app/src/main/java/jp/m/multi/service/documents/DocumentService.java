package jp.m.multi.service.documents;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.NoSuchElementException;
import java.util.Set;
import javax.sql.DataSource;
import jp.m.multi.dao.Jdbc;
import jp.m.multi.dao.academic.JdbcStudentInfoDao;
import jp.m.multi.dao.documents.DocumentDao;
import jp.m.multi.dto.academic.StudentInfoDto.Profile;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.documents.DocumentPage;
import jp.m.multi.dto.documents.DocumentPage.*;
import jp.m.multi.security.SchoolEmail;

public final class DocumentService {
    private final DataSource source;
    private final Clock clock;
    private final DocumentDao documents = new DocumentDao();
    private final JdbcStudentInfoDao students = new JdbcStudentInfoDao();

    public DocumentService(DataSource source, Clock clock) {
        this.source = source;
        this.clock = clock;
    }

    public static long studentId(LoginUserDto actor, Long requested) {
        if (actor == null || actor.getProfileId()<=0) throw new SecurityException();
        if (actor.getAccountType() == AccountType.STUDENT) {
            if (requested == null || requested == actor.getProfileId()) return actor.getProfileId();
        } else if (actor.getAccountType() == AccountType.STAFF && requested != null && requested > 0) {
            return requested;
        }
        throw new SecurityException("この生徒の文書は操作できません。");
    }

    private Profile profile(Connection c, LoginUserDto actor, long student) throws SQLException {
        Profile result = actor.getAccountType() == AccountType.STUDENT
                ? students.profile(c, student, actor.getAccountId()) : students.profileForStaff(c, student);
        if (result == null) throw new NoSuchElementException("対象の生徒が見つかりません。");
        return result;
    }

    public DocumentPage load(LoginUserDto actor, Long requested, Long resumeId, String search, String sort)
            throws SQLException {
        long student = studentId(actor, requested);
        try (Connection c = source.getConnection()) {
            c.setReadOnly(true);
            c.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            c.setAutoCommit(false);
            try {
                Profile owner = profile(c, actor, student);
                boolean certificate = actor.getAccountType() == AccountType.STUDENT;
                LocalDate today = LocalDate.now(clock);
                var affiliation = certificate ? students.memberships(c, student, today).stream()
                        .filter(m -> !today.isBefore(m.start()) && !today.isAfter(m.end())).findFirst().orElse(null) : null;
                Resume draft = null;
                if (resumeId != null) {
                    draft = resumeId == 0 ? Resume.initial(owner) : documents.read(c, student, resumeId);
                    if (draft == null) throw new NoSuchElementException("履歴書が見つかりません。");
                }
                var page = new DocumentPage(student, owner, affiliation, certificate ? documents.contact(c) : null,
                        documents.list(c, student, search == null ? "" : search.strip(), sort), draft,
                        draft != null && draft.id() != 0 ? documents.photo(c, student, draft.id()) : null,
                        draft == null ? null : documents.schoolName(c), today);
                c.commit();
                return page;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        }
    }

    public long save(LoginUserDto actor, Long requested, Resume draft, byte[] image) throws SQLException {
        long student = studentId(actor, requested);
        validate(draft);
        return Jdbc.transactionResult(source, c -> {
            profile(c, actor, student);
            Photo photo = image == null ? null : ResumePhotos.store(image);
            // コミットや接続解放で例外になっても、既に確定した履歴書の写真は消さない。
            try {
                return documents.save(c, student, draft, photo);
            } catch (SQLException | RuntimeException failure) {
                if (photo != null) ResumePhotos.discard(photo, failure);
                throw failure;
            }
        });
    }

    static void validate(Resume draft) {
        if (draft.title() == null || draft.title().isBlank()) {
            throw new IllegalArgumentException("履歴書のタイトルを入力してください。");
        }
        limit(draft.title(), 180, "タイトル");
        limit(draft.fullName(), 201, "氏名");
        limit(draft.nameKana(), 201, "ふりがな");
        limit(draft.gender(), 20, "性別");
        limit(draft.postalCode(), 12, "郵便番号");
        limit(draft.address(), 500, "住所");
        limit(draft.addressKana(), 500, "住所ふりがな");
        limit(draft.phone(), 30, "電話番号");
        limit(draft.email(), 254, "連絡先メール");
        text(draft.motivation());
        text(draft.selfPr());
        text(draft.preferences());
        for (Entry entry : draft.entries()) {
            if (!Set.of("EDUCATION", "WORK", "QUALIFICATION", "OTHER").contains(entry.kind())
                    || entry.year() != null && (entry.year() < 0 || entry.year() > 65535)
                    || entry.month() != null && (entry.month() < 1 || entry.month() > 12)) {
                throw new IllegalArgumentException("経歴の区分・年・月を確認してください。月は1〜12の範囲で入力してください。");
            }
            text(entry.content());
        }
    }

    private static void limit(String value, int max, String label) {
        if (value != null && value.codePointCount(0, value.length()) > max) {
            throw new IllegalArgumentException(label + "は" + max + "文字以内で入力してください。");
        }
    }

    private static void text(String value) {
        if (value != null && value.getBytes(StandardCharsets.UTF_8).length > 65535) {
            throw new IllegalArgumentException("履歴書の本文または経歴が保存容量を超えています。各欄をUTF-8で65,535バイト以内にしてください。");
        }
    }

    public static String blockedReason(DocumentPage page) {
        Contact contact = page.contact();
        if (contact == null) return "証明書の担当者が設定されていません。教職員にご相談ください。";
        if (!contact.active()) return "証明書の担当者のアカウントが停止されています。教職員にご相談ください。";
        if (!SchoolEmail.isValid(contact.email())) {
            return "担当者の学校配布メールアドレスが無効です。教職員にご相談ください。";
        }
        var m = page.affiliation();
        if (m == null || m.grade() < 1 || blank(m.department()) || blank(m.course()) || blank(page.profile().name())) {
            return "現在の学年・学科・コース・氏名を確認できません。教職員に登録内容をご確認ください。";
        }
        return null;
    }

    /** 確認画面専用。宛先・所属・氏名はPOSTの入力を信用せず、学校の登録情報から取得する。 */
    public static Mail confirm(LoginUserDto actor, DocumentPage page, Application form) {
        if (actor==null || actor.getAccountType() != AccountType.STUDENT || actor.getProfileId() != page.studentId()) {
            throw new SecurityException("証明書を申請できるのは本人のみです。");
        }
        String block = blockedReason(page);
        if (block != null) throw new IllegalArgumentException(block);
        if (!("成績証明書".equals(form.kind()) || "卒業見込み証明書".equals(form.kind()))
                || blank(form.company()) || blank(form.purpose()) || blank(form.neededOn())
                || blank(form.count()) || !form.count().matches("[0-9]+")
                || form.count().chars().allMatch(digit -> digit=='0')) {
            throw new IllegalArgumentException("種類、提出先企業、必要部数（1部以上の整数）、希望日、用途を入力してください。");
        }
        try {
            LocalDate.parse(form.neededOn());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("希望日を正しく入力してください。");
        }
        var m = page.affiliation();
        String name = page.profile().name();
        String recipient = page.contact().email();
        String subject = form.kind() + "の申請（" + name + "）";
        String body = """
                %s 様

                %s %s %d年の%sです。
                以下のとおり証明書の発行をお願いします。

                種類　%s
                提出先企業　%s
                必要部数　%s部
                希望日　%s
                用途　%s
                """.formatted(page.contact().name(), m.department(), m.course(), m.grade(), name,
                        form.kind(), form.company(), form.count(), form.neededOn(), form.purpose());
        String url = "https://mail.google.com/mail/?view=cm&fs=1&to=" + encode(recipient)
                + "&su=" + encode(subject) + "&body=" + encode(body);
        // 通常のGmail連絡と同じ上限。長文は確認画面のコピーで全文を渡す。
        boolean copyRequired=url.length()>4000;
        if (copyRequired) url="https://mail.google.com/mail/?view=cm&fs=1&to="+encode(recipient);
        return new Mail(recipient, subject, body, url, copyRequired);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
