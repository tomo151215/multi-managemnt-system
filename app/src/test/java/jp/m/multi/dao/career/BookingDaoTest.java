package jp.m.multi.dao.career;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import jp.m.multi.dto.career.Career.Slot;
import org.junit.jupiter.api.Test;

/** 要件 10.4。1分単位で予約できる空き枠だけを提示する。 */
class BookingDaoTest {
    @Test
    void eachSideNeedsExactlyFiveMinutesAndRoomsAreIndependent() {
        var slots = List.of(slot(1, "09:00", "09:30"), slot(1, "09:41", "10:00"), slot(2, null, null));
        assertEquals(List.of(slot(1,"08:00","08:55"), slot(1,"09:35","09:36"),
                        slot(1,"10:05","12:00"), slot(2,"08:00","12:00")),
                BookingDao.freeSlots(slots, 480, 720));
    }

    @Test
    void noFalseFreeTimeAtOpeningClosingOrBetweenAdjacentBookings() {
        var slots = List.of(slot(1,"08:05","10:00"), slot(1,"10:05","11:55"));
        assertEquals(List.of(),BookingDao.freeSlots(slots,480,720));
    }

    private static Slot slot(long room,String start,String end) {
        return new Slot(room,"会場",start,end,null,null);
    }
}
