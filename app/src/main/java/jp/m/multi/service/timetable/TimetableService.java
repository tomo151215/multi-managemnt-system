package jp.m.multi.service.timetable;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import jp.m.multi.dao.Jdbc;
import jp.m.multi.dao.timetable.CalendarDao;
import jp.m.multi.dao.timetable.JdbcTimetableDao;
import jp.m.multi.dao.timetable.JdbcTimetableDao.CalendarDay;
import jp.m.multi.dao.timetable.JdbcTimetableDao.Setup;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.timetable.CalendarPlan;
import jp.m.multi.dto.timetable.CalendarPlan.Change;
import jp.m.multi.dto.timetable.TimetableDto;
import jp.m.multi.dto.timetable.TimetableDto.Day;
import jp.m.multi.dto.timetable.TimetableDto.Lesson;
import jp.m.multi.dto.timetable.TimetableFilter;

public final class TimetableService {
    private final DataSource source;
    private final Clock schoolClock;
    private final JdbcTimetableDao dao;
    private final CalendarDao calendarDao = new CalendarDao();

    public TimetableService(DataSource source, Clock schoolClock) {
        this(source, schoolClock, new JdbcTimetableDao());
    }

    TimetableService(DataSource source, Clock schoolClock, JdbcTimetableDao dao) {
        this.source = source;
        this.schoolClock = schoolClock;
        this.dao = dao;
    }

    private static void requireStaff(LoginUserDto actor) {
        if (actor == null || actor.getAccountType()!=AccountType.STAFF)
            throw new SecurityException("教職員のみ学校日程を変更できます。");
    }

    public CalendarPlan review(LoginUserDto actor, Change change) throws SQLException {
        requireStaff(actor);
        try (Connection c = source.getConnection()) {
            c.setReadOnly(true);
            return calendarDao.inspect(c,change,false);
        }
    }

    public void saveCalendar(LoginUserDto actor, CalendarPlan expected) throws SQLException {
        requireStaff(actor);
        Jdbc.transaction(source,c -> calendarDao.apply(c,expected));
    }

    public void editItem(LoginUserDto actor, long item, long version, LocalDate date, String kind, String name)
            throws SQLException {
        requireStaff(actor);
        Change change = new Change(date,date,"",kind,name);
        Jdbc.transaction(source,c -> calendarDao.editItem(c,item,version,change));
    }

    public TimetableDto load(LoginUserDto actor, TimetableFilter filter) throws SQLException {
        if (actor == null || actor.getAccountType() == null || actor.getProfileId() <= 0
                || (actor.getAccountType() != AccountType.STAFF && !filter.scope().equals("mine"))) {
            throw new SecurityException("本人の時間割のみ閲覧できます。");
        }
        // 年間日程と時間割の更新をまたいで、休校日に授業が見えることを防ぐ。
        try (Connection c = source.getConnection()) {
            c.setReadOnly(true);
            c.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            c.setAutoCommit(false);
            try {
                TimetableDto result = read(c, actor, filter, LocalDate.now(schoolClock));
                c.commit();
                return result;
            } catch (SQLException | RuntimeException error) {
                c.rollback();
                throw error;
            }
        }
    }

    private TimetableDto read(Connection c, LoginUserDto actor, TimetableFilter filter, LocalDate today)
            throws SQLException {
        LocalDate date = filter.date() == null ? today : filter.date();
        boolean year = filter.tab().equals("year");
        boolean month = filter.tab().equals("month");
        boolean week = filter.tab().equals("week");
        LocalDate first = year ? LocalDate.of(date.minusMonths(3).getYear(),4,1) : month ? date.withDayOfMonth(1)
                : week ? date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) : date;
        LocalDate last = year ? first.plusYears(1).minusDays(1) : month ? date.with(TemporalAdjusters.lastDayOfMonth()) : week ? first.plusDays(6) : date;
        LocalDate previous = year ? date.minusYears(1) : month ? date.minusMonths(1) : week ? date.minusWeeks(1) : date.minusDays(1);
        LocalDate next = year ? date.plusYears(1) : month ? date.plusMonths(1) : week ? date.plusWeeks(1) : date.plusDays(1);
        if (first.isBefore(TimetableFilter.FIRST_DAY)) first = TimetableFilter.FIRST_DAY;
        if (last.isAfter(TimetableFilter.LAST_DAY)) last = TimetableFilter.LAST_DAY;
        if (previous.isBefore(TimetableFilter.FIRST_DAY)) previous = null;
        if (next.isAfter(TimetableFilter.LAST_DAY)) next = null;

        boolean staff = actor.getAccountType() == AccountType.STAFF;
        Long student = staff ? null : actor.getProfileId();
        Long teacher = staff && filter.scope().equals("mine") ? actor.getProfileId() : null;
        var calendar = dao.calendar(c, first, last);
        Map<LocalDate, Setup> setup = Map.of();
        Map<LocalDate, List<Lesson>> lessons = new HashMap<>();
        if (!month && !year && calendar.values().stream().anyMatch(day -> day.kind().equals("OPEN"))) {
            setup = dao.setup(c, first, last, student);
            for (var slot : dao.lessons(c, first, last, student, teacher)) {
                lessons.computeIfAbsent(slot.date(), ignored -> new ArrayList<>()).add(slot.lesson());
            }
        }

        var appointments = year ? Map.<LocalDate, List<TimetableDto.Appointment>>of()
                : dao.appointments(c,first,last,student,actor.getProfileId()).stream()
                    .collect(java.util.stream.Collectors.groupingBy(TimetableDto.Appointment::date));
        List<Day> days = new ArrayList<>();
        for (LocalDate d = first; !d.isAfter(last); d = d.plusDays(1)) {
            CalendarDay day = calendar.getOrDefault(d, new CalendarDay("UNSET", 0, null, List.of()));
            boolean open = day.kind().equals("OPEN") && !month && !year;
            List<Lesson> rows = open ? List.copyOf(lessons.getOrDefault(d, List.of())) : List.of();
            days.add(new Day(d, day.kind(), day.term(), day.holiday(), List.copyOf(day.items()), rows,
                    open ? notice(setup.get(d), staff) : null, appointments.getOrDefault(d,List.of())));
        }
        return new TimetableDto(filter.tab(), filter.scope(), staff, actor.getDisplayName(), today,
                date, previous, next, List.copyOf(days));
    }

    private static String notice(Setup setup, boolean staff) {
        if (setup == null) return "この日は学期の対象期間に登録されていません。";
        if (setup.leave()) return "休学期間です。";
        if (setup.exited()) return "在籍期間外です。";
        if (setup.curriculumMissing()) return staff ? "設定未完了（学期課程）" : "設定未完了（学期所属）";
        List<String> missing = new ArrayList<>();
        if (setup.homeroomMissing()) missing.add("担任");
        if (setup.enrollmentMissing()) missing.add("履修");
        if (setup.timetableMissing()) missing.add("週時間割");
        return missing.isEmpty() ? null : (staff ? "学内の課程に" : "") +
                "設定未完了の項目があります（" + String.join("・", missing) + "）。";
    }
}
