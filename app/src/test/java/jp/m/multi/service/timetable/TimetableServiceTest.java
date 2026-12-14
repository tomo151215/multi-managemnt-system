package jp.m.multi.service.timetable;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import jp.m.multi.dao.timetable.JdbcTimetableDao;
import jp.m.multi.dao.timetable.JdbcTimetableDao.CalendarDay;
import jp.m.multi.dao.timetable.JdbcTimetableDao.Setup;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.timetable.TimetableFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 要件 2.1、2.3、3.2、4.1–4.2、12.2 */
class TimetableServiceTest {
    private final LocalDate day = LocalDate.of(2026, 4, 1);
    private final DataSource source = mock(DataSource.class);
    private final Connection c = mock(Connection.class);
    private final JdbcTimetableDao dao = mock(JdbcTimetableDao.class);
    private final TimetableService service = new TimetableService(source,
            Clock.fixed(Instant.parse("2026-03-31T15:00:00Z"), ZoneId.of("Asia/Tokyo")), dao);
    private final LoginUserDto student = new LoginUserDto(1, 2, AccountType.STUDENT, "生徒", "", 1, "");
    private final LoginUserDto staff = new LoginUserDto(3, 4, AccountType.STAFF, "教職員", "", 1, "");

    @BeforeEach
    void prepare() throws Exception {
        when(source.getConnection()).thenReturn(c);
    }

    @Test
    void rejectsOverridingStudentAndDuplicateParameters() {
        assertThrows(IllegalArgumentException.class, () -> TimetableFilter.parse(Map.of("student", new String[]{"7"})));
        assertThrows(IllegalArgumentException.class, () -> TimetableFilter.parse(Map.of("scope", new String[]{"mine", "all"})));
        assertThrows(IllegalArgumentException.class, () -> TimetableFilter.parse(Map.of("date", new String[]{"2026-02-29"})));
        assertThrows(SecurityException.class, () -> service.load(student, new TimetableFilter("day", day, "all")));
        verifyNoInteractions(dao);
    }

    @Test
    void todayInJapanUsesTheStudentProfileAndDistinguishesIncompleteSetup() throws Exception {
        when(dao.calendar(c, day, day)).thenReturn(Map.of(day, new CalendarDay("OPEN", 1, null, List.of())));
        when(dao.setup(c, day, day, 2L)).thenReturn(Map.of(day, new Setup(false,false,false,false,true,false)));
        var result = service.load(student, TimetableFilter.TODAY);
        assertEquals(day, result.today());
        assertEquals(2026, result.days().getFirst().getSchoolYear());
        assertTrue(result.days().getFirst().notice().contains("設定未完了"));
        verify(dao).lessons(c, day, day, 2L, null);
    }

    @Test
    void weekCrossesSchoolYearAndSupportsBothStaffScopes() throws Exception {
        LocalDate first = day.minusDays(2), last = day.plusDays(4);
        when(dao.calendar(c, first, last)).thenReturn(Map.of(day, new CalendarDay("OPEN", 1, null, List.of())));
        var result = service.load(staff, new TimetableFilter("week", day, "mine"));
        assertEquals(7, result.days().size());
        assertEquals(2025, result.days().getFirst().getSchoolYear());
        assertEquals("UNSET", result.days().getFirst().kind());
        verify(dao).lessons(c, first, last, null, 4L);
        service.load(staff, new TimetableFilter("week", day, "all"));
        verify(dao).lessons(c, first, last, null, null);
        verify(dao,times(2)).appointments(c,first,last,null,4L);
    }

    @Test
    void monthlyViewDoesNotQueryLessons() throws Exception {
        when(dao.calendar(c, day, day.plusDays(29))).thenReturn(Map.of(day, new CalendarDay("OPEN", 1, null, List.of())));
        assertEquals(30, service.load(student, new TimetableFilter("month", day, "mine")).days().size());
        verify(dao).calendar(c, day, day.plusDays(29));
        verify(dao).appointments(c,day,day.plusDays(29),2L,2L);
        verifyNoMoreInteractions(dao);
    }

    @Test void annualViewIsSchoolYearAndSkipsIndividualSchedules() throws Exception {
        var result = service.load(student,new TimetableFilter("year",LocalDate.of(2028,2,29),"mine"));
        assertEquals(366,result.days().size());
        assertEquals(LocalDate.of(2027,4,1),result.days().getFirst().date());
        assertEquals(LocalDate.of(2028,3,31),result.days().getLast().date());
        verify(dao).calendar(c,LocalDate.of(2027,4,1),LocalDate.of(2028,3,31));
        verifyNoMoreInteractions(dao);
    }
}
