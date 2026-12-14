package jp.m.multi.service.timetable;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.timetable.CalendarPlan;
import jp.m.multi.dto.timetable.CalendarPlan.Change;
import jp.m.multi.dto.timetable.CalendarPlan.DayState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 要件 2.1、2.3、4.1、10.4。変更系のトランザクションは実データを書き換えずに検査する。 */
class CalendarServiceTest {
    private final LocalDate first = LocalDate.of(2026,3,31);
    private final LocalDate last = first.plusDays(1);
    private final DataSource source = mock(DataSource.class);
    private final Connection c = mock(Connection.class);
    private final LoginUserDto staff = new LoginUserDto(1,2,AccountType.STAFF,"","",1,"");
    private final TimetableService service = new TimetableService(source,Clock.systemUTC());

    @BeforeEach
    void prepare() throws SQLException {
        when(source.getConnection()).thenReturn(c);
    }

    private ResultSet select(String prefix) throws SQLException {
        var statement = mock(PreparedStatement.class);
        var rows = mock(ResultSet.class);
        when(c.prepareStatement(startsWith(prefix))).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(rows);
        return rows;
    }

    @Test
    void onlyStaffCanPreviewOrWrite() {
        var student = new LoginUserDto(1,2,AccountType.STUDENT,"","",1,"");
        assertThrows(SecurityException.class, () -> service.review(student,null));
        assertThrows(SecurityException.class, () -> service.saveCalendar(student,null));
        assertThrows(SecurityException.class, () -> service.editItem(student,1,0,first,"行事","式典"));
        verifyNoInteractions(c);
    }

    @Test
    void invalidRangesAndItemLengthsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Change(last,first,"OPEN","",""));
        assertThrows(IllegalArgumentException.class, () -> new Change(first,last,"OTHER","",""));
        assertThrows(IllegalArgumentException.class, () -> new Change(first,last,"","",""));
        assertThrows(IllegalArgumentException.class, () -> new Change(first,last,"OPEN","連絡",""));
        assertThrows(IllegalArgumentException.class, () -> new Change(first,last,"OPEN","日".repeat(81),"連絡"));
        assertThrows(IllegalArgumentException.class, () -> new Change(first,last,"OPEN","連絡","日".repeat(181)));
    }

    @Test
    void crossesSchoolYearsWithoutShiftingTheMarchDate() throws SQLException {
        var years = select("SELECT year_no");
        when(years.next()).thenReturn(true,true,false);
        var days = select("SELECT day_date");
        when(days.next()).thenReturn(true,true,false);
        when(days.getObject(1,LocalDate.class)).thenReturn(first,last);
        when(days.getString(2)).thenReturn("OPEN");
        var insert = mock(PreparedStatement.class);
        when(c.prepareStatement(startsWith("INSERT INTO calendar_item"))).thenReturn(insert);
        var state=new DayState("OPEN",0);
        service.saveCalendar(staff,new CalendarPlan(new Change(first,last,"","行事","交流会"),
                Map.of(first,state,last,state),List.of(),List.of()));
        verify(insert).setObject(1,first);
        verify(insert).setObject(1,last);
        verify(insert,times(2)).executeUpdate();
        verify(c).commit();
    }

    @Test
    void incompleteCalendarBlocksWritesInsteadOfCreatingIsolatedDates() throws SQLException {
        when(select("SELECT year_no").next()).thenReturn(true,true,false);
        when(select("SELECT day_date").next()).thenReturn(false);
        var plan=new CalendarPlan(new Change(first,last,"OPEN","",""),Map.of(),List.of(),List.of());
        assertThrows(IllegalArgumentException.class,()->service.saveCalendar(staff,plan));
        verify(c,never()).prepareStatement(startsWith("INSERT"));
        verify(c).rollback();
    }

    @Test
    void existingAttendancePreventsClosureBeforeAnyUpdate() throws SQLException {
        var years = select("SELECT year_no");
        when(years.next()).thenReturn(true,false);
        var days = select("SELECT day_date");
        when(days.next()).thenReturn(true,false);
        when(days.getObject(1,LocalDate.class)).thenReturn(first);
        when(days.getString(2)).thenReturn("OPEN");
        var lessons = select("SELECT l.lesson_id");
        when(lessons.next()).thenReturn(true,false);
        when(lessons.getBoolean(3)).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.review(staff,new Change(first,first,"CLOSED","","")));
        verify(c,never()).prepareStatement(startsWith("UPDATE"));
    }

    @Test
    void changedDayVersionRollsBackEntireRange() throws SQLException {
        var years = select("SELECT year_no");
        when(years.next()).thenReturn(true,true,false);
        var days = select("SELECT day_date");
        when(days.next()).thenReturn(true,true,false);
        when(days.getObject(1,LocalDate.class)).thenReturn(first,last);
        when(days.getString(2)).thenReturn("OPEN");
        when(days.getLong(3)).thenReturn(3L);
        var expected = new CalendarPlan(new Change(first,last,"OPEN","行事","交流会"),
                Map.of(first,new DayState("OPEN",2),last,new DayState("OPEN",3)),List.of(),List.of());
        assertThrows(IllegalArgumentException.class, () -> service.saveCalendar(staff,expected));
        verify(c).rollback();
        verify(c,never()).commit();
        verify(c,never()).prepareStatement(startsWith("INSERT"));
    }

    @Test
    void staleCalendarItemDoesNotUpdateDayOrTimetable() throws SQLException {
        var update = mock(PreparedStatement.class);
        when(c.prepareStatement(startsWith("UPDATE calendar_item"))).thenReturn(update);
        when(update.executeUpdate()).thenReturn(0);
        assertThrows(IllegalArgumentException.class, () -> service.editItem(staff,1,2,first,"行事","交流会"));
        verify(c).rollback();
        verify(c,never()).prepareStatement(startsWith("UPDATE school_day"));
        verify(c,never()).prepareStatement(startsWith("UPDATE lesson"));
    }
}
