package jp.m.multi.dto.career;

import java.time.LocalDate;
import java.util.List;
import jp.m.multi.dto.career.Career.BookingDay;
import jp.m.multi.dto.career.Career.Slot;
import jp.m.multi.dto.career.Career.Week;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BookingWeekTest {
    private final LocalDate monday = LocalDate.of(2026, 12, 14);
    private Slot slot(String start, String end) { return new Slot(1, "面接室", start, end, null, null); }

    @Test void hourlyGridPreservesContinuousWindowAndGaps() {
        var morning = slot("08:30", "10:05");
        var day = new BookingDay(monday, "08:30 〜 12:00", List.of(slot("10:10","10:40")),
                List.of(morning, slot("10:45","12:00")));
        var week = new Week(monday, List.of(day), List.of(), 1);
        assertEquals(List.of(8,9,10,11), week.getHours());
        var blocks = day.atHour(10);
        assertEquals(3, blocks.size());
        assertEquals("10:00", blocks.getFirst().start());
        assertEquals("10:05", blocks.getFirst().end());
        assertSame(morning, blocks.getFirst().slot());
        assertFalse(blocks.get(1).available());
        assertTrue(blocks.getLast().available());
        assertEquals("10:45", blocks.getLast().start());
        assertEquals("11:00", blocks.getLast().end());
        assertTrue(day.atHour(12).isEmpty());
    }

    @Test void closedDaysHaveNoActionsAndMultiHourBookingsRemainBusy() {
        var closed = new BookingDay(monday, null, List.of(), List.of());
        assertTrue(new Week(monday, List.of(closed), List.of(), 1).getHours().isEmpty());
        var day = new BookingDay(monday, "08:00 〜 12:00", List.of(slot("08:00","12:00")), List.of());
        assertFalse(day.atHour(11).getFirst().available());
        assertTrue(closed.atHour(11).isEmpty());
    }
}
