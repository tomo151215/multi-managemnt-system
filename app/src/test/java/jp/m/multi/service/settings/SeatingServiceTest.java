package jp.m.multi.service.settings;

import static org.junit.jupiter.api.Assertions.*;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.settings.SeatingGetAction;
import jp.m.multi.action.settings.SeatingPostAction;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.settings.SeatingPage.*;
import org.junit.jupiter.api.Test;

class SeatingServiceTest {
    @Test
    void invalidFiscalPeriodRejectedBeforeLookingUpDateOrStudents() {
        var service = new SeatingService(null,Clock.fixed(Instant.parse("2027-03-31T15:00:00Z"), ZoneId.of("Asia/Tokyo")));
        var actor = new LoginUserDto(1,1,AccountType.STAFF,"","",1,"");
        var start = LocalDate.of(2027,4,2);
        for (var invalid : List.of(start.minusDays(1),LocalDate.of(2028,4,1),LocalDate.MAX)) {
            assertThrows(IllegalArgumentException.class, () ->
                    service.change(actor,2027,1,1,1,invalid,invalid,Map.of()));
            assertThrows(IllegalArgumentException.class, () ->
                    service.addLayout(actor,2027,1,1,null,0,null,invalid,1,1,""));
        }
        assertThrows(IllegalArgumentException.class, () ->
                service.change(actor,2027,1,1,1,start,LocalDate.of(2028,4,1),Map.of()));
    }

    @Test
    void maximumIncludesUnavailableSeatsAndAvoidsOverflow() {
        assertEquals(Set.of("1-1","20-20"), SeatingService.disabled(20,20,"1-1、20-20"));
        assertEquals(Set.of("1-400"), SeatingService.disabled(1,400,"1-400"));
        assertThrows(IllegalArgumentException.class,()->SeatingService.disabled(1,401,"1-401"));
        assertThrows(IllegalArgumentException.class,()->SeatingService.disabled(65535,65535,""));
        assertThrows(IllegalArgumentException.class,()->SeatingService.disabled(0,5,""));
        assertThrows(IllegalArgumentException.class,()->SeatingService.disabled(2,3,"2-2 2-2"));
        assertThrows(IllegalArgumentException.class,()->SeatingService.disabled(2,3,"2-4"));
    }

    @Test
    void effectiveDateUsesNewestLayoutAndStopsAtDayBeforeNextVersion() {
        var today=LocalDate.of(2026,12,13);
        var layouts=List.of(new Layout(1,today,1,2),new Layout(2,today.plusDays(7),2,1));
        assertNull(SeatingService.active(layouts,today.minusDays(1)));
        assertEquals(1,SeatingService.active(layouts,today).id());
        assertEquals(2,SeatingService.active(layouts,today.plusDays(7)).id());
        assertEquals(today.plusDays(6),SeatingService.beforeNext(layouts,today,today.plusDays(20)));
    }

    @Test
    void swapsAreAllowedButDuplicateForeignAndUnusableAssignmentsAreNot() {
        var seats=List.of(new Seat(1,1,true,1L,"甲"),new Seat(1,2,true,2L,"乙"),new Seat(1,3,false,null,null));
        var roster=List.of(new Option(1,"甲"),new Option(2,"乙"));
        assertEquals(2,SeatingService.changes(seats,Map.of("1-1",2L,"1-2",1L),roster).size());
        for (var desired:List.of(Map.of("1-1",1L,"1-2",1L),Map.of("1-1",3L,"1-2",2L),Map.of("1-1",2L,"1-3",1L))) {
            assertThrows(IllegalArgumentException.class,()->SeatingService.changes(seats,desired,roster));
        }
        var emptySeat=new HashMap<String,Long>();
        emptySeat.put("1-1",null);
        emptySeat.put("1-2",2L);
        assertNull(SeatingService.changes(seats,emptySeat,roster).get("1-1").student());
    }

    @Test
    void bothRoutesRequireStaff() {
        assertEquals(AccessLevel.STAFF_ONLY,new SeatingGetAction().getAccessLevel());
        assertEquals(AccessLevel.STAFF_ONLY,new SeatingPostAction().getAccessLevel());
    }
}
