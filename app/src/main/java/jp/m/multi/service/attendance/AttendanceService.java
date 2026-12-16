package jp.m.multi.service.attendance;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.ConcurrentModificationException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import jp.m.multi.dao.attendance.AttendanceDao;
import jp.m.multi.dao.attendance.NoticeDao;
import jp.m.multi.dto.attendance.AttendancePage;
import jp.m.multi.dto.attendance.AttendancePage.*;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;

public final class AttendanceService {
    private static final Set<String> CODES = Set.of("PRESENT", "ABSENT", "LATE", "EARLY", "EXCUSED");
    private final DataSource source;
    private final Clock clock;
    private final AttendanceDao dao = new AttendanceDao();
    private final NoticeDao notices = new NoticeDao();

    public AttendanceService(DataSource source, Clock clock) {
        this.source = source;
        this.clock = clock;
    }

    public LocalDate today() { return LocalDate.now(clock); }

    private static void requireStaff(LoginUserDto actor) {
        if (actor == null || actor.getAccountType() != AccountType.STAFF) {
            throw new SecurityException("教職員のみ操作できます。");
        }
    }

    public AttendancePage load(LoginUserDto actor, Filter filter) throws SQLException {
        requireStaff(actor);
        try (Connection c = source.getConnection()) {
            c.setReadOnly(true);
            c.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            c.setAutoCommit(false);
            try {
                String kind = dao.dayKind(c, filter.date());
                AttendancePage page = filter.tab().equals("notices") ? noticePage(c, filter, kind)
                        : lessonsPage(c, filter, kind, actor.getProfileId());
                c.commit();
                return page;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        }
    }

    private AttendancePage lessonsPage(Connection c, Filter filter, String kind, long staff) throws SQLException {
        List<Lesson> all = dao.lessons(c, filter.date());
        var stream = all.stream()
                .filter(l -> filter.scope().equals("all") || l.teacherId() == staff)
                .filter(l -> !filter.tab().equals("history") || l.isOverwrite())
                .filter(l -> String.join(" ", l.title(), l.course(), l.teacher(), l.room(), l.className())
                        .contains(filter.query()));
        if (filter.order().equals("course")) stream = stream.sorted(Comparator.comparing(Lesson::course));
        List<Entry> entries = new ArrayList<>();
        List<Lesson> event = List.of();
        if (filter.lesson() > 0) {
            // 担当は一覧の初期条件。担当外も含め、全教職員が訂正できる。
            Lesson selected = all.stream().filter(l -> l.id() == filter.lesson()).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("指定日の授業が見つかりません。"));
            if (selected.event() != 0) {
                event = all.stream().filter(l -> l.event() == selected.event()).toList();
            }
            if (filter.batch() && (event.size() < 2 || !event.getFirst().starts().equals(selected.starts()))) {
                throw new IllegalArgumentException("行事の一括入力は同日の最初の対象時限から開いてください。");
            }
            for (Lesson l : filter.batch() ? event : List.of(selected)) {
                entries.add(entry(c, l, filter.date()));
            }
        }
        boolean overwrite = entries.stream().anyMatch(e -> e.lesson().isOverwrite());
        return new AttendancePage(filter, kind, stream.toList(), entries, event, overwrite,
                List.of(), List.of(), null, List.of(), -1, null, Map.of());
    }

    private Entry entry(Connection c, Lesson lesson, LocalDate date) throws SQLException {
        if (lesson.people() == 0) throw new IllegalArgumentException("授業対象者がいません。履修と時間割の設定を確認してください。");
        if (lesson.layout() == 0) throw new IllegalArgumentException("授業の座席表を設定してから出欠画面を開いてください。");
        List<Pupil> people = dao.roster(c, lesson.id());
        var assigned = people.stream().filter(p -> p.row() > 0)
                .collect(Collectors.toMap(p -> new Position(p.row(), p.col(), true), p -> p));
        var unseated = people.stream().filter(p -> p.row() == 0).toList();
        Map<Integer, List<Seat>> rows = new LinkedHashMap<>();
        for (var position : dao.positions(c, lesson.layout())) {
            rows.computeIfAbsent(position.row(), key -> new ArrayList<>()).add(new Seat(position, assigned.remove(position)));
        }
        if (rows.isEmpty() || !assigned.isEmpty()) {
            throw new IllegalArgumentException("座席位置の設定が未完了です。教室・座席表の設定を確認してください。");
        }
        boolean started = !LocalDateTime.of(date, LocalTime.parse(lesson.starts())).isAfter(LocalDateTime.now(clock));
        return new Entry(lesson, people, List.copyOf(rows.values()), unseated, started);
    }

    public void confirm(LoginUserDto actor, Submission submission) throws SQLException {
        requireStaff(actor);
        var filter = new Filter("classes", submission.date(), "all", "", "time", submission.lesson(),
                submission.batch(), 0);
        List<Entry> entries = load(actor, filter).entries();
        List<Confirmation> data = confirmations(entries, submission);
        // confirm_attendance が自らトランザクションを開始し、全授業の版をロック下で再検査する。
        try (Connection c = source.getConnection()) {
            dao.confirm(c, data, submission.overwrite());
        } catch (SQLException e) {
            if ("45000".equals(e.getSQLState()) || (e.getSQLState() != null && e.getSQLState().startsWith("23"))
                    || e.getErrorCode() == 1205 || e.getErrorCode() == 1213) {
                throw new ConcurrentModificationException("授業または出欠が更新されました。対象者・座席表・確定状況を再確認してください。", e);
            }
            throw e;
        }
    }

    static List<Confirmation> confirmations(List<Entry> entries, Submission form) {
        if (entries.isEmpty() || !entries.getFirst().started()) {
            throw new IllegalArgumentException("授業が始まってから出欠を確定してください。");
        }
        if (entries.size() != form.versions().size()
                || !form.versions().keySet().containsAll(form.marks().keySet())
                || entries.stream().anyMatch(e -> form.versions().getOrDefault(e.lesson().id(), -1L) < 0)) {
            throw new IllegalArgumentException("対象時限が一致しません。");
        }
        // 一括確定でも全時限の版を先に照合し、保存手続き中に生じた競合と同じ409を返す。
        for (Entry entry : entries) {
            Lesson lesson = entry.lesson();
            if (form.versions().get(lesson.id()) != lesson.version()) {
                throw new ConcurrentModificationException("授業が更新されました。画面を開き直してください。");
            }
        }
        List<Confirmation> result = new ArrayList<>();
        // 同じ時限の選択授業は全て初回の入力対象。後続だけの参加者には毎回、個別入力を求める。
        String firstStart = entries.getFirst().lesson().starts();
        Map<Long, String> first = new HashMap<>();
        for (Entry entry : entries) {
            Lesson lesson = entry.lesson();
            boolean initial = firstStart.equals(lesson.starts());
            if (lesson.isOverwrite() && !form.overwrite()) {
                throw new IllegalArgumentException("保存済みの出欠を確認し、上書きにチェックしてください。");
            }
            Map<Long, String> given = form.marks().getOrDefault(lesson.id(), Map.of());
            Set<Long> required = new HashSet<>();
            List<Mark> marks = new ArrayList<>();
            for (Pupil pupil : entry.people()) {
                long id = pupil.student().id();
                boolean inherit = !initial && first.containsKey(id);
                String value = inherit ? first.get(id) : given.get(id);
                if (!inherit) required.add(id);
                if (value == null || !CODES.contains(value)) {
                    throw new IllegalArgumentException("未登録の出欠があります。全員分の区分を選んでください。");
                }
                if (initial && first.putIfAbsent(id, value) != null) {
                    throw new IllegalArgumentException("最初の時限で授業対象者が重複しています。時間割を確認してください。");
                }
                marks.add(new Mark(id, value));
            }
            if (marks.isEmpty() || !required.equals(given.keySet())) {
                throw new IllegalArgumentException("出欠対象者と入力した生徒が一致しません。");
            }
            result.add(new Confirmation(lesson.id(), lesson.version(), marks));
        }
        return result;
    }

    private AttendancePage noticePage(Connection c, Filter filter, String kind) throws SQLException {
        var students = notices.students(c);
        var all = notices.notices(c, filter.date());
        Student target = filter.student() == 0 ? null
                : students.stream().filter(s -> s.id() == filter.student()).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("生徒が見つかりません。"));
        var visible = students.stream().filter(s -> matchesStudent(s, filter.query())).toList();
        var matchingNotices = all.stream().filter(n -> matchesStudent(n.student(), filter.query())).toList();
        long version = -1;
        String whole = null;
        Map<Long, String> codes = new HashMap<>();
        for (Notice n : all) {
            if (n.student().id() != filter.student()) continue;
            version = n.version();
            if (n.period() == null) whole = n.code();
            else codes.put(n.period(), n.code());
        }
        return new AttendancePage(filter, kind, List.of(), List.of(), List.of(), false,
                visible, matchingNotices, target, notices.periods(c, filter.date()), version, whole, codes);
    }

    static boolean matchesStudent(Student student, String query) {
        String compact = query.replace(" ", "").replace("　", "");
        return student.number().contains(compact)
                || student.name().replace(" ", "").replace("　", "").contains(compact);
    }

    public void replaceNotice(LoginUserDto actor, NoticeChange change) throws SQLException {
        requireStaff(actor);
        try (Connection c = source.getConnection()) {
            c.setAutoCommit(false);
            try {
                if ("UNSET".equals(dao.dayKind(c, change.date()))) {
                    throw new IllegalArgumentException("学校日程が未設定です。対象日の登録を確認してください。");
                }
                validateNotice(change, notices.periods(c, change.date()));
                notices.replace(c, change);
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            if (e.getErrorCode() == 1205 || e.getErrorCode() == 1213 || e.getErrorCode() == 1062) {
                throw new ConcurrentModificationException("保存が競合しました。事前連絡を開き直してください。", e);
            }
            throw e;
        }
    }

    static void validateNotice(NoticeChange change, List<Period> periods) {
        if (change.delete()) return;
        if (change.whole().isEmpty() == change.codes().isEmpty()) {
            throw new IllegalArgumentException("終日または時限ごとのいずれか一方を入力してください。");
        }
        var allowed = periods.stream().map(Period::id).collect(Collectors.toSet());
        if (!allowed.containsAll(change.codes().keySet())) {
            throw new IllegalArgumentException("対象日の時限を選択してください。");
        }
        List<String> values = new ArrayList<>(change.codes().values());
        if (!change.whole().isEmpty()) values.add(change.whole());
        if (values.stream().anyMatch(value -> "PRESENT".equals(value) || !CODES.contains(value))) {
            throw new IllegalArgumentException("事前連絡は欠席・遅刻・早退・公欠から選択してください。");
        }
    }
}
