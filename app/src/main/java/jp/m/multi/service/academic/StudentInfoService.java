package jp.m.multi.service.academic;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.ConcurrentModificationException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.TreeSet;
import javax.sql.DataSource;
import jp.m.multi.dao.Jdbc;
import jp.m.multi.dao.academic.StudentAttendanceDao;
import jp.m.multi.dao.academic.StudentAttendanceDao.Count;
import jp.m.multi.dao.academic.StudentGradeDao;
import jp.m.multi.dao.academic.StudentInfoDao;
import jp.m.multi.dto.academic.AttendanceDto;
import jp.m.multi.dto.academic.AttendanceOutlook;
import jp.m.multi.dto.academic.AttendanceOutlook.Target;
import jp.m.multi.dto.academic.GradeDto;
import jp.m.multi.dto.academic.QualificationEdit;
import jp.m.multi.dto.academic.StudentDirectoryDto;
import jp.m.multi.dto.academic.StudentDirectoryFilter;
import jp.m.multi.dto.academic.StudentEdit;
import jp.m.multi.dto.academic.StudentInfoDto;
import jp.m.multi.dto.academic.StudentInfoDto.Membership;
import jp.m.multi.dto.academic.StudentInfoDto.Profile;
import jp.m.multi.dto.academic.StudentInfoDto.Qualification;
import jp.m.multi.dto.academic.StudentInfoFilter;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;

public final class StudentInfoService {
    private enum Display { DASHBOARD, SECTION, FULL_RECORD }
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

    public StudentInfoDto.Dashboard dashboard(LoginUserDto actor) throws SQLException {
        requireStudent(actor);
        long id = actor.getProfileId();
        var filter = new StudentInfoFilter(null, "attendance", 0, "all", null, "all", 1);
        return snapshot(c -> new StudentInfoDto.Dashboard(
                read(c, actor, id, filter, LocalDate.now(schoolClock), Display.DASHBOARD, false), info.careerDigest(c, id)));
    }

    public StudentInfoDto load(LoginUserDto actor, StudentInfoFilter filter) throws SQLException {
        return load(actor, filter, true);
    }

    public StudentInfoDto load(LoginUserDto actor, StudentInfoFilter filter, boolean includeActivity) throws SQLException {
        requireStudent(actor);
        return snapshot(c -> read(c, actor, actor.getProfileId(), filter, LocalDate.now(schoolClock), Display.SECTION, includeActivity));
    }

    public StudentInfoDto loadForStaff(LoginUserDto actor, long student, StudentInfoFilter filter) throws SQLException {
        return loadForStaff(actor, student, filter, true, false);
    }

    public StudentInfoDto loadForStaff(LoginUserDto actor, long student, StudentInfoFilter filter,
            boolean includeActivity, boolean focused) throws SQLException {
        requireStaff(actor);
        return snapshot(c -> read(c, actor, student, filter, LocalDate.now(schoolClock),
                focused ? Display.SECTION : Display.FULL_RECORD, includeActivity));
    }

    public byte[] attendancePdf(LoginUserDto actor, long student, LocalDate from, LocalDate through, String note)
            throws SQLException, IOException {
        requireStaff(actor);
        if (from == null || through == null || from.isAfter(through) || from.getYear() < 1000 || through.getYear() > 9999) {
            throw new IllegalArgumentException("対象期間は開始日から終了日の順に指定してください。");
        }
        String schoolNote = attendanceNote(note);
        LocalDate today = LocalDate.now(schoolClock);
        var report = snapshot(c -> {
            var profile = info.profileForStaff(c, student);
            var terms = info.memberships(c, student, today).stream()
                    .filter(m -> !m.end().isBefore(from) && !m.start().isAfter(through)).toList();
            var header = header(c, profile, terms, today);
            var forecasts = new LinkedHashMap<Integer, List<AttendanceDto.Subject>>();
            LocalDate monday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY));
            for (int year : terms.stream().map(Membership::year).distinct().sorted().toList()) {
                LocalDate until = lastEnrolledDay(LocalDate.of(year + 1, 3, 31), profile.exitOn());
                forecasts.put(year, AttendanceReport.subjects(attendance.plans(c, student, year, monday, until),
                        attendance.counts(c, student, year, today), monday, until));
            }
            return new AcademicPdf.Attendance(header, from, through, schoolNote,
                    attendance.totals(c, student, from, through, today), forecasts);
        });
        return AcademicPdf.attendance(report);
    }

    /** textarea と同じく、改行を LF に統一した後の UTF-16 長で検証。末尾の空行も数える。 */
    static String attendanceNote(String raw) {
        String note = raw == null ? "" : raw.replace("\r\n", "\n").replace('\r', '\n');
        if (note.length() > 2000 || note.chars().filter(ch -> ch == '\n').count() >= 40) {
            throw new IllegalArgumentException("学校連絡事項は2,000文字以内、40行以内で入力してください。");
        }
        return note;
    }

    public byte[] gradesPdf(LoginUserDto actor, long student, int year, int term) throws SQLException, IOException {
        requireStaff(actor);
        if (year < 1000 || year > 9998 || term < 0 || term > 2) {
            throw new IllegalArgumentException("年度と学期の指定を確認してください。");
        }
        LocalDate today = LocalDate.now(schoolClock);
        var report = snapshot(c -> {
            var terms = info.memberships(c, student, today).stream()
                    .filter(m -> m.year() == year && (term == 0 || m.term() == term)).toList();
            var header = header(c, info.profileForStaff(c, student), terms, today);
            return new AcademicPdf.Grades(header, year, term, grades.gradesForStaff(c, student, year));
        });
        return AcademicPdf.grades(report);
    }

    private AcademicPdf.Header header(Connection c, Profile profile, List<Membership> terms, LocalDate today)
            throws SQLException {
        if (profile == null) throw new NoSuchElementException("指定された生徒は見つかりません。");
        String school = info.schoolName(c);
        if (school == null || school.isBlank()) throw new IllegalArgumentException("学校名を設定してから出力してください。");
        if (profile.name().isBlank() || profile.number().isBlank() || terms.isEmpty()
                || terms.stream().anyMatch(m -> m.department().isBlank() || m.course().isBlank())) {
            throw new IllegalArgumentException("生徒の氏名・学籍番号と、対象期間の学科・コースの登録を確認してください。");
        }
        return new AcademicPdf.Header(school, profile.name(), profile.number(), today, terms);
    }

    public void saveQualification(LoginUserDto actor, QualificationEdit edit) throws SQLException {
        requireStaff(actor);
        LocalDate today = LocalDate.now(schoolClock);
        if (edit.exam().isAfter(today)) {
            throw new IllegalArgumentException("受験日は本日以前を指定してください。受験予定は登録できません。");
        }
        if (edit.acquired() != null && edit.acquired().isAfter(today)) {
            throw new IllegalArgumentException("取得日は本日以前を指定してください。");
        }
        try {
            Jdbc.transaction(dataSource, c -> {
                if (info.saveQualification(c, edit) != 1) {
                    throw new ConcurrentModificationException("受験記録が変更されました。最新の内容を確認してください。");
                }
            });
        } catch (SQLException failure) {
            if (failure.getErrorCode() == 1062) {
                throw new ConcurrentModificationException("同じ受験回が登録済みです。受験履歴を確認してください。");
            }
            if (failure.getErrorCode() == 1216 || failure.getErrorCode() == 1452) {
                throw new IllegalArgumentException("生徒または資格が登録されていません。");
            }
            if (failure.getErrorCode() == 1205 || failure.getErrorCode() == 1213) {
                throw new ConcurrentModificationException("保存が競合しました。受験履歴を開き直してください。", failure);
            }
            throw failure;
        }
    }

    public void updatePhoto(LoginUserDto actor, long student, long version, byte[] image) throws SQLException {
        requireStaff(actor);
        if (student<=0 || version<0 || image==null) throw new IllegalArgumentException("対象の生徒と写真を確認してください。");
        try (Connection c=dataSource.getConnection()) {
            c.setAutoCommit(false);
            String key=StudentPhotos.store(student,image);
            try {
                checkStudentVersion(info.updatePhoto(c,student,version,key));
            } catch (SQLException | RuntimeException ex) {
                try {
                    c.rollback();
                } catch (SQLException rollback) {
                    ex.addSuppressed(rollback);
                }
                StudentPhotos.discard(student, key, ex);
                throw ex;
            }
            // コミット中の切断ではDBに反映された可能性があるため、写真は残す。
            c.commit();
        } catch (SQLException e) {
            throw studentWriteError(e);
        }
    }

    public void updateProfile(LoginUserDto actor, StudentEdit edit) throws SQLException {
        requireStaff(actor);
        if (edit.birthDate() != null && (edit.birthDate().getYear() < 1000
                || edit.birthDate().isAfter(LocalDate.now(schoolClock)))) {
            throw new IllegalArgumentException("生年月日は本日以前の有効な日付を入力してください。");
        }
        try (Connection c = dataSource.getConnection()) {
            checkStudentVersion(info.updateProfile(c, edit));
        } catch (SQLException e) {
            throw studentWriteError(e);
        }
    }

    private static ConcurrentModificationException studentWriteError(SQLException e) throws SQLException {
        if (e.getErrorCode() == 1205 || e.getErrorCode() == 1213) {
            return new ConcurrentModificationException("生徒情報が更新されました。個票を開き直してください。", e);
        }
        throw e;
    }

    public void registerExit(LoginUserDto actor, long student, long version, String kind, LocalDate date)
            throws SQLException {
        registerExit(actor, student, version, kind, date, null);
    }

    public void registerExit(LoginUserDto actor, long student, long version, String kind, LocalDate date, Long exitVersion)
            throws SQLException {
        requireStaff(actor);
        if (student <= 0 || version < 0 || exitVersion != null && exitVersion < 0
                || !("GRADUATED".equals(kind) || "WITHDRAWN".equals(kind))) {
            throw new IllegalArgumentException("対象の生徒と異動区分を確認してください。");
        }
        if (date == null || date.getYear() < 1000 || date.getYear() > 9999) {
            throw new IllegalArgumentException("卒業・退学日は有効な日付を指定してください。");
        }
        try {
            Jdbc.transaction(dataSource, c -> {
                if (info.lockForExit(c, student, version) != 1) {
                    throw new ConcurrentModificationException("生徒情報が更新されたか、アカウントが停止されました。個票を開き直してください。");
                }
                if (info.hasLaterRecords(c, student, date)) {
                    throw new IllegalArgumentException("卒業・退学日以降に所属・授業・事前連絡・就職活動・会場予約・資格の記録があります。日付を確認し、関連する予定を先に整理してください。");
                }
                // 停止は当日以降にアカウント管理から手動で行う。訂正による再有効化もしない。
                if (exitVersion == null) {
                    info.insertExit(c, student, date, kind);
                } else {
                    checkStudentVersion(info.updateExit(c, student, date, kind, exitVersion));
                }
            });
        } catch (SQLException e) {
            if ("45000".equals(e.getSQLState())) {
                throw new IllegalArgumentException(EnrollmentService.constraintMessage(e.getMessage()), e);
            }
            if (e.getErrorCode() == 1062) {
                throw new ConcurrentModificationException(exitVersion == null ? "卒業・退学日が既に登録されています。"
                        : "授業名簿または座席が競合しました。対象期間の授業を確認してください。", e);
            }
            if (e.getErrorCode() == 1205 || e.getErrorCode() == 1213) {
                throw new ConcurrentModificationException("異動の処理が競合しました。個票を開き直してください。", e);
            }
            throw e;
        }
    }

    private static void checkStudentVersion(int count) {
        if (count != 1) throw new ConcurrentModificationException("生徒情報が更新されました。個票を開き直してください。");
    }

    public StudentDirectoryDto directory(LoginUserDto actor, StudentDirectoryFilter filter) throws SQLException {
        requireStaff(actor);
        return snapshot(c -> {
            LocalDate today = LocalDate.now(schoolClock);
            int current = today.minusMonths(3).getYear();
            var years = new TreeSet<Integer>(Comparator.reverseOrder());
            years.add(current);
            years.addAll(info.schoolYears(c));
            int year = filter.year() == null ? current : filter.year();
            if (!years.contains(year)) throw new IllegalArgumentException("一覧にある年度を選択してください。");
            var rows = info.students(c, actor.getProfileId(), year, today, filter);
            boolean more = rows.size() > StudentDirectoryFilter.PAGE_SIZE;
            if (more) rows = rows.subList(0, StudentDirectoryFilter.PAGE_SIZE);
            return new StudentDirectoryDto(year, List.copyOf(years), today, List.copyOf(rows), more);
        });
    }

    public static final List<String> OUTLOOK_STATES = List.of("達成困難", "設定未完了", "達成見込みあり",
            "見込み必要数達成", "実績なし", "年度確定・基準未満", "年度確定・基準以上");

    public AttendanceOutlook outlook(LoginUserDto actor, StudentDirectoryFilter filter, String state, String subject,
            Integer minRate) throws SQLException {
        requireStaff(actor);
        if ((!state.isEmpty() && !OUTLOOK_STATES.contains(state)) || subject.length() > 150
                || (minRate != null && minRate < 0)) {
            throw new IllegalArgumentException("予測状態、科目名、必要出席率を確認してください。");
        }
        return snapshot(c -> {
            LocalDate today = LocalDate.now(schoolClock);
            int current = today.minusMonths(3).getYear();
            var years = new TreeSet<Integer>(Comparator.reverseOrder());
            years.add(current);
            years.addAll(info.schoolYears(c));
            int year = filter.year() == null ? current : filter.year();
            if (!years.contains(year)) throw new IllegalArgumentException("一覧にある年度を選択してください。");
            LocalDate end = LocalDate.of(year + 1, 3, 31);
            LocalDate monday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY));
            var targets = info.outlookTargets(c, actor.getProfileId(), year, today, filter);
            int skip = (filter.page() - 1) * StudentDirectoryFilter.PAGE_SIZE;
            int total = 0;
            var rows = new java.util.ArrayList<AttendanceOutlook.Row>();
            // 個票と同じ元記録をまとめて取得する。状態の絞り込み後にページを切る。
            for (int from = 0; from < targets.size(); from += 250) {
                var batch = targets.subList(from, Math.min(from + 250, targets.size()));
                var ids = batch.stream().map(Target::id).toList();
                var plans = attendance.batchPlans(c, ids, year, monday, end);
                var counts = attendance.batchCounts(c, ids, year, today);
                for (var student : batch) {
                    LocalDate until = lastEnrolledDay(end, student.exitOn());
                    var reports = AttendanceReport.subjects(plans.getOrDefault(student.id(), List.of()),
                            counts.getOrDefault(student.id(), List.of()), monday, until);
                    if (reports.isEmpty()) {
                        // 在籍する学期があるのに集計対象の科目がない場合は設定の確認を促す。
                        reports = List.of(new AttendanceDto.Subject("履修科目なし", 0, 0, 0, 0, false, false, List.of()));
                    }
                    for (var report : reports) {
                        if (!report.name().contains(subject) || !state.isEmpty() && !state.equals(report.getOutlook())) continue;
                        if (minRate != null && (!report.ready() || report.remaining() == 0
                                || 100L * report.getStillRequired() < (long) minRate * report.remaining())) continue;
                        if (total++ >= skip && rows.size() < StudentDirectoryFilter.PAGE_SIZE) {
                            rows.add(new AttendanceOutlook.Row(student, report));
                        }
                    }
                }
            }
            return new AttendanceOutlook(year, List.copyOf(years), today, List.copyOf(rows), total);
        });
    }

    @FunctionalInterface
    private interface Read<T> {
        T run(Connection connection) throws SQLException;
    }

    private <T> T snapshot(Read<T> query) throws SQLException {
        try (Connection c = dataSource.getConnection()) {
            // 画面を構成する複数の読取りに同じ時点の所属・出欠・公開状態を使う。
            c.setReadOnly(true);
            c.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            c.setAutoCommit(false);
            try {
                T result = query.run(c);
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

    public String photoKeyForStaff(LoginUserDto actor, long student) throws SQLException {
        requireStaff(actor);
        try (Connection c = dataSource.getConnection()) {
            Profile profile = info.profileForStaff(c, student);
            return profile == null ? null : profile.photoKey();
        }
    }

    private static void requireStaff(LoginUserDto actor) {
        if (actor == null || actor.getAccountType() != AccountType.STAFF) {
            throw new SecurityException("教職員のみ閲覧できます。");
        }
    }

    private static void requireStudent(LoginUserDto actor) {
        if (actor == null || actor.getAccountType() != AccountType.STUDENT) {
            throw new SecurityException("生徒本人のみ閲覧できます。");
        }
    }

    private StudentInfoDto read(Connection c, LoginUserDto actor, long student, StudentInfoFilter f, LocalDate today,
            Display display, boolean includeActivity) throws SQLException {
        boolean dashboard = display == Display.DASHBOARD;
        boolean full = display == Display.FULL_RECORD;
        boolean staff = actor.getAccountType() == AccountType.STAFF;
        Profile profile = staff ? info.profileForStaff(c, student) : info.profile(c, student, actor.getAccountId());
        if (staff && profile == null) throw new NoSuchElementException("指定された生徒は見つかりません。");
        if (profile == null) throw new SecurityException("生徒情報を参照できません。");
        List<Membership> memberships = info.memberships(c, student, today);
        boolean withExams = dashboard || full || f.tab().equals("qualifications");
        List<Qualification> exams = withExams ? info.qualifications(c, student) : List.of();
        var years = new TreeSet<Integer>(Comparator.reverseOrder());
        memberships.forEach(m -> years.add(m.year()));
        if (!dashboard && !withExams) years.addAll(info.qualificationYears(c, student));
        exams.forEach(q -> years.add(q.getYear()));
        // 要件 3.1・6.3・8.1。次年度の事前登録で当年度の初期表示を切り替えない。
        int current = today.minusMonths(3).getYear();
        years.add(current);
        if (staff) years.addAll(info.schoolYears(c));
        else years.removeIf(y -> y > current);
        int year = f.year() == null ? current : f.year();
        if (!years.contains(year)) throw new IllegalArgumentException("一覧にある年度を選択してください。");
        if (f.date() != null && (f.date().isBefore(LocalDate.of(year, 4, 1))
                || f.date().isAfter(LocalDate.of(year + 1, 3, 31)))) {
            throw new IllegalArgumentException("選択した年度内の日付を指定してください。");
        }
        List<Membership> terms = memberships.stream().filter(m -> m.year() == year).toList();
        // 現年度は効力発生日、過年度は最後に所属した学期を基準にする。
        Membership affiliation = terms.stream().filter(m -> !m.start().isAfter(today)
                        && (profile.exitOn() == null || m.start().isBefore(profile.exitOn())))
                .max(Comparator.comparing(Membership::start)).orElse(dashboard || terms.isEmpty() ? null : terms.getFirst());
        LocalDate yearEnd = LocalDate.of(year + 1, 3, 31);
        LocalDate until = lastEnrolledDay(yearEnd, profile.exitOn());
        String status = status(profile, affiliation, today.isBefore(yearEnd) ? today : yearEnd);
        if (affiliation == null && year == current && !memberships.isEmpty()
                && memberships.stream().allMatch(m -> m.start().isAfter(today))) {
            status = "履修開始前";
        }
        List<Qualification> selectedExams = dashboard ? exams
                : exams.stream().filter(q -> q.getYear() == year).toList();
        AttendanceDto report = dashboard || full || f.tab().equals("attendance") || f.tab().equals("subjects")
                ? attendance(c, student, year, today, until, f, includeActivity, staff, dashboard) : null;
        var gradeYears = new LinkedHashMap<Integer,List<GradeDto>>();
        List<GradeDto> marks = List.of();
        if (dashboard) {
            marks = studentGrades(c, student, year);
        } else if (f.tab().equals("grades")) {
            var reportYears = new TreeSet<Integer>(Comparator.reverseOrder());
            reportYears.add(year);
            if (!staff && f.year() == null) {
                memberships.stream().filter(m -> !m.start().isAfter(today)).forEach(m -> reportYears.add(m.year()));
            }
            for (int academicYear : reportYears) {
                var visible = staff ? grades.gradesForStaff(c, student, academicYear) : studentGrades(c, student, academicYear);
                var rows = visible.stream().filter(g -> f.term() == 0 || g.period() == f.term())
                        .filter(g -> f.publication().equals("all")
                                || g.state().equals("PUBLIC") == f.publication().equals("public")).toList();
                if (!rows.isEmpty()) gradeYears.put(academicYear, rows);
                if (academicYear == year) marks = rows;
            }
        }
        return new StudentInfoDto(profile, List.copyOf(years), year, today, terms, affiliation, status,
                report, dashboard || full || f.tab().equals("grades") ? grades.summary(c, student, year) : null,
                marks, gradeYears, selectedExams,
                selectedExams.stream().filter(Qualification::isPassed).count(),
                staff && f.tab().equals("qualifications") ? info.qualificationNames(c) : List.of(),
                full ? info.editor(c, student) : null);
    }

    private List<GradeDto> studentGrades(Connection c, long student, int year) throws SQLException {
        return grades.grades(c, student, year).stream().map(GradeDto::forStudent).toList();
    }

    private static LocalDate lastEnrolledDay(LocalDate yearEnd, LocalDate exitOn) {
        return exitOn != null && !exitOn.isAfter(yearEnd) ? exitOn.minusDays(1) : yearEnd;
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
            LocalDate until, StudentInfoFilter f, boolean includeActivity, boolean staff, boolean dashboard) throws SQLException {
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
        List<AttendanceDto.Lesson> history = staff && f.tab().equals("attendance")
                ? attendance.history(c, student, year, today, f) : List.of();
        boolean more = history.size() > StudentInfoFilter.PAGE_SIZE;
        if (more) history = List.copyOf(history.subList(0, StudentInfoFilter.PAGE_SIZE));
        List<AttendanceDto.Subject> subjects = List.of();
        if (f.tab().equals("subjects") || (!staff && f.tab().equals("attendance"))) {
            LocalDate nextMonday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY));
            subjects = AttendanceReport.subjects(attendance.plans(c, student, year, nextMonday, until),
                    counts, nextMonday, until);
        }
        return new AttendanceDto(total, credited, byStatus, history, more, subjects,
                includeActivity && f.tab().equals("attendance") ? attendance.activity(c, student, year, today) : List.of());
    }
}
