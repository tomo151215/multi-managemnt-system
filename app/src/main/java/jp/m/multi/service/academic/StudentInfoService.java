package jp.m.multi.service.academic;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import javax.sql.DataSource;
import jp.m.multi.dao.academic.StudentAttendanceDao;
import jp.m.multi.dao.academic.StudentAttendanceDao.Count;
import jp.m.multi.dao.academic.StudentGradeDao;
import jp.m.multi.dao.academic.StudentInfoDao;
import jp.m.multi.dto.academic.AttendanceDto;
import jp.m.multi.dto.academic.GradeDto;
import jp.m.multi.dto.academic.StudentInfoDto;
import jp.m.multi.dto.academic.StudentInfoDto.Membership;
import jp.m.multi.dto.academic.StudentInfoDto.Profile;
import jp.m.multi.dto.academic.StudentInfoDto.Qualification;
import jp.m.multi.dto.academic.StudentInfoFilter;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;

public final class StudentInfoService {
    private final DataSource dataSource;
    private final StudentInfoDao info;
    private final StudentAttendanceDao attendance;
    private final StudentGradeDao grades;
    private final Clock schoolClock;

    public StudentInfoService(DataSource dataSource, StudentInfoDao info, StudentAttendanceDao attendance,
            StudentGradeDao grades, Clock schoolClock) {
        this.dataSource = dataSource;
        this.info = info;
        this.attendance = attendance;
        this.grades = grades;
        this.schoolClock = schoolClock;
    }

    public StudentInfoDto load(LoginUserDto actor, StudentInfoFilter filter) throws SQLException {
        requireStudent(actor);
        try (Connection c = dataSource.getConnection()) {
            // 画面を構成する複数の読取りに同じ時点の所属・出欠・公開状態を使う。
            c.setReadOnly(true);
            c.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            c.setAutoCommit(false);
            try {
                StudentInfoDto result = read(c, actor, filter, LocalDate.now(schoolClock));
                c.commit();
                return result;
            } catch (SQLException | RuntimeException failure) {
                c.rollback();
                throw failure;
            }
        }
    }

    public String photoKey(LoginUserDto actor) throws SQLException {
        requireStudent(actor);
        try (Connection c = dataSource.getConnection()) {
            Profile profile = info.profile(c, actor.getProfileId(), actor.getAccountId());
            return profile == null ? null : profile.photoKey();
        }
    }

    private static void requireStudent(LoginUserDto actor) {
        if (actor == null || actor.getAccountType() != AccountType.STUDENT) {
            throw new SecurityException("生徒本人のみ閲覧できます。");
        }
    }

    private StudentInfoDto read(Connection c, LoginUserDto actor, StudentInfoFilter f, LocalDate today)
            throws SQLException {
        long student = actor.getProfileId();
        Profile profile = info.profile(c, student, actor.getAccountId());
        if (profile == null) throw new SecurityException("生徒情報を参照できません。");
        List<Membership> memberships = info.memberships(c, student, today);
        List<Qualification> exams = info.qualifications(c, student);
        var years = new TreeSet<Integer>(Comparator.reverseOrder());
        memberships.forEach(m -> years.add(m.year()));
        exams.forEach(q -> years.add(q.getYear()));
        if (years.isEmpty()) years.add(today.minusMonths(3).getYear());
        int year = f.year() == null ? years.first() : f.year();
        if (!years.contains(year)) throw new IllegalArgumentException("本人の記録がある年度を選択してください。");
        if (f.date() != null && f.date().minusMonths(3).getYear() != year) {
            throw new IllegalArgumentException("選択した年度内の日付を指定してください。");
        }
        List<Membership> terms = memberships.stream().filter(m -> m.year() == year).toList();
        // 現年度は効力発生日、過年度は最後に所属した学期を基準にする。
        Membership affiliation = terms.stream().filter(m -> !m.start().isAfter(today)
                        && (profile.exitOn() == null || !m.start().isAfter(profile.exitOn())))
                .max(Comparator.comparing(Membership::start)).orElse(terms.isEmpty() ? null : terms.getFirst());
        LocalDate yearEnd = LocalDate.of(year + 1, 3, 31);
        LocalDate until = profile.exitOn() != null && profile.exitOn().isBefore(yearEnd) ? profile.exitOn() : yearEnd;
        String status = status(profile, affiliation, today.isBefore(yearEnd) ? today : yearEnd);
        List<Qualification> selectedExams = exams.stream().filter(q -> q.getYear() == year).toList();
        AttendanceDto report = attendance(c, student, year, today, until, f);
        List<GradeDto> marks = f.tab().equals("grades") ? grades.grades(c, student, year).stream()
                .filter(g -> f.term() == 0 || g.period() == f.term())
                .filter(g -> f.publication().equals("all")
                        || (g.score() != null) == f.publication().equals("public")).toList() : List.of();
        return new StudentInfoDto(profile, List.copyOf(years), year, today, terms, affiliation, status,
                report, grades.summary(c, student, year), marks, selectedExams,
                selectedExams.stream().filter(Qualification::isPassed).count());
    }

    private static String status(Profile profile, Membership term, LocalDate asOf) {
        if (profile.exitOn() != null && !profile.exitOn().isAfter(asOf)) {
            return "GRADUATED".equals(profile.exitKind()) ? "卒業" : "退学";
        }
        if (term == null) return "所属未登録";
        if (term.start().isAfter(asOf)) return "履修開始前";
        return "LEAVE".equals(term.status()) ? "休学" : "在籍";
    }

    private AttendanceDto attendance(Connection c, long student, int year, LocalDate today,
            LocalDate until, StudentInfoFilter f) throws SQLException {
        List<Count> counts = attendance.counts(c, student, year, today);
        int total = 0;
        int credited = 0;
        Map<String,Integer> byStatus = new HashMap<>();
        for (Count count : counts) {
            if (count.status() == null) continue;
            if (count.countable()) {
                total += count.lessons();
                if (AttendanceReport.credited(count)) credited += count.lessons();
            }
            if (f.term() == 0 || f.term() == count.term()) {
                byStatus.merge(count.status(), count.lessons(), Integer::sum);
            }
        }
        List<AttendanceDto.Lesson> history = f.tab().equals("attendance")
                ? attendance.history(c, student, year, today, f) : List.of();
        boolean more = history.size() > StudentInfoFilter.PAGE_SIZE;
        if (more) history = List.copyOf(history.subList(0, StudentInfoFilter.PAGE_SIZE));
        List<AttendanceDto.Subject> subjects = List.of();
        if (f.tab().equals("subjects")) {
            LocalDate nextMonday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY));
            subjects = AttendanceReport.subjects(attendance.plans(c, student, year, nextMonday, until),
                    counts, nextMonday, until);
        }
        return new AttendanceDto(total, credited, byStatus, history, more, subjects);
    }
}
