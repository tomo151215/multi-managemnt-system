package jp.m.multi.service.career;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import javax.sql.DataSource;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 要件 2.1、10.4。実DBの予約は更新しない。 */
class BookingServiceTest {
    private final DataSource source = mock(DataSource.class);
    private final Connection c = mock(Connection.class);
    private final PreparedStatement check = mock(PreparedStatement.class);
    private final PreparedStatement call = mock(PreparedStatement.class);
    private final ResultSet rows = mock(ResultSet.class);
    private final BookingService service = new BookingService(source,
            Clock.fixed(Instant.parse("2026-12-09T00:00:00Z"), ZoneId.of("Asia/Tokyo")));
    private final LoginUserDto student = new LoginUserDto(11, 23, AccountType.STUDENT, "", "", 1, "");
    private final LoginUserDto staff = new LoginUserDto(12, 34, AccountType.STAFF, "", "", 1, "");
    private final LocalDate day = LocalDate.of(2026,12,9);
    private final LocalTime start = LocalTime.of(10,0);
    private final LocalTime end = LocalTime.of(11,0);

    @BeforeEach
    void prepare() throws SQLException {
        when(source.getConnection()).thenReturn(c);
        when(c.prepareStatement(startsWith("SELECT"))).thenReturn(check);
        when(c.prepareStatement(startsWith("CALL replace_school_booking"))).thenReturn(call);
        when(check.executeQuery()).thenReturn(rows);
        when(rows.next()).thenReturn(true,false);
        when(rows.getLong(1)).thenReturn(7L);
    }

    @Test
    void invalidAvailabilityRequestsDoNotReadBookings() {
        var from=day.atTime(start);
        var to=day.atTime(end);
        assertThrows(SecurityException.class, () -> service.available(staff,0,from,to));
        assertThrows(IllegalArgumentException.class, () -> service.available(student,-1,from,to));
        assertThrows(IllegalArgumentException.class, () -> service.available(student,0,null,to));
        assertThrows(IllegalArgumentException.class, () -> service.available(student,0,from.minusHours(1),to));
        assertThrows(IllegalArgumentException.class, () -> service.available(student,0,from,to.plusDays(1)));
        assertThrows(IllegalArgumentException.class, () -> service.available(student,0,from.plusDays(3),to.plusDays(3)));
        assertThrows(IllegalArgumentException.class, () -> service.available(student,0,from,from));
        assertThrows(IllegalArgumentException.class, () -> service.available(student,0,from.plusNanos(1000),to));
        verifyNoInteractions(source);
    }

    @Test
    void cannotExcludeAnotherStudentsBookingFromAvailability() throws SQLException {
        when(rows.next()).thenReturn(false);
        assertThrows(SecurityException.class, () -> service.available(student,45,day.atTime(start),day.atTime(end)));
        verify(check).setObject(1,45L);
        verify(check).setObject(2,23L);
        verify(c,times(1)).prepareStatement(anyString());
    }

    @Test
    void rejectsWeekendCurrentMinuteSecondsAndOutsideSelection() {
        assertThrows(IllegalArgumentException.class, () -> service.replace(student,1,7,3L,
                day.plusDays(3),start,end,null,null));
        assertThrows(IllegalArgumentException.class, () -> service.replace(student,1,7,3L,
                day,start.minusHours(1),end,null,null));
        assertThrows(IllegalArgumentException.class, () -> service.replace(student,1,7,3L,
                day,start.plusSeconds(1),end,null,null));
        assertThrows(IllegalArgumentException.class, () -> service.replace(student,1,7,3L,
                day,start,end,day.atTime(start.minusMinutes(1)),null));
        assertThrows(IllegalArgumentException.class, () -> service.replace(student,1,7,3L,
                day,start,end,null,day.atTime(end.plusMinutes(1))));
        verifyNoInteractions(call);
    }

    @Test
    void ownerAndBookingOperatorAreDifferentKeys() throws SQLException {
        service.replace(student,1,7,3L,day,start,end,day.atTime(start),day.atTime(end));
        verify(check).setObject(2,23L);
        verify(check).setObject(3,23L);
        verify(call).setObject(3,11L);
        verify(call).execute();
    }

    @Test
    void completedSelectionRetainsItsActualDateAndVenueButItsBookingCanBeCancelled() throws SQLException {
        when(rows.getBoolean(2)).thenReturn(true);
        when(rows.next()).thenReturn(true,false,true,false,true,false);
        for (var actor : java.util.List.of(student,staff)) {
            assertThrows(IllegalArgumentException.class,
                    () -> service.replace(actor,1,7,3L,day,start,end,null,null));
        }
        verifyNoInteractions(call);
        service.replace(student,1,7,null,null,null,null,null,null);
        verify(call).setObject(5,null);
        verify(call).execute();
    }

    @Test
    void proxyCanCancelAnExistingReservationWithoutRequiringAFutureDate() throws SQLException {
        service.replace(staff,1,7,null,null,null,null,null,null);
        verify(check).setObject(2,0L);
        verify(call).setObject(3,12L);
        verify(call).setObject(5,null);
        verify(call).execute();
    }

    @Test
    void missingOwnershipOrStaleVersionNeverCallsProcedure() {
        assertThrows(IllegalArgumentException.class, () -> service.replace(student,1,6,3L,day,start,end,null,null));
        assertThrows(SecurityException.class, () -> service.replace(student,2,7,null,null,null,null,null,null));
        verifyNoInteractions(call);
    }

    @Test
    void conflictIsReportedWithoutAnIndependentDelete() throws SQLException {
        when(call.execute()).thenThrow(new SQLException("競合","45000"));
        assertThrows(IllegalArgumentException.class, () -> service.replace(student,1,7,3L,day,start,end,null,null));
        verify(c,never()).prepareStatement(startsWith("DELETE"));
    }

    @Test
    void lockTimeoutDoesNotExposeDatabaseDetails() throws SQLException {
        when(call.execute()).thenThrow(new SQLException("private detail","HY000",1205));
        var error=assertThrows(IllegalArgumentException.class,
                () -> service.replace(staff,1,7,3L,day,start,end,null,null));
        assertFalse(error.getMessage().contains("private detail"));
        verify(c,never()).prepareStatement(startsWith("DELETE"));
    }
}
