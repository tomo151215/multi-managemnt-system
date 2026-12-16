package jp.m.multi.service.timetable;

import static org.junit.jupiter.api.Assertions.*;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.timetable.TimetableFilter;
import jp.m.multi.dto.timetable.WeeklyPage.Edit;
import jp.m.multi.dto.timetable.WeeklyPage.Template;
import org.junit.jupiter.api.Test;

class WeeklyServiceTest {
    private static final LocalDate TODAY=LocalDate.of(2026,12,13);
    private static final Template NEXT=new Template(1,TODAY.plusDays(1),TODAY.plusDays(30));

    private static Edit request(String operation,long placement,LocalDate start) {
        return new Edit(1,1,0,operation,start,NEXT.end(),1,1,1,1,1,null,placement,List.of());
    }

    @Test void onlyFullMondayToSundayWeeksBelongToAVersion() {
        LocalDate monday=LocalDate.of(2026,12,7);
        assertEquals(List.of(), WeeklyService.mondays(new Template(1,monday,monday.plusDays(5))));
        assertEquals(List.of(monday), WeeklyService.mondays(new Template(1,monday,monday.plusDays(6))));
        assertEquals(List.of(monday,monday.plusWeeks(1)),
                WeeklyService.mondays(new Template(2,monday.minusDays(6),monday.plusDays(19))));
    }

    @Test void canSplitOnlyInsideTheVersionAndAfterToday() {
        var started=new Template(1,TODAY.minusDays(20),NEXT.end());
        for(var day:List.of(TODAY,TODAY.minusDays(1),NEXT.end().plusDays(1))) {
            assertThrows(IllegalArgumentException.class,
                    ()->WeeklyService.validate(request("split",0,day),started,TODAY));
        }
        assertThrows(IllegalArgumentException.class,
                ()->WeeklyService.validate(request("split",0,NEXT.start()),NEXT,TODAY));
        WeeklyService.validate(request("split",0,NEXT.start()),started,TODAY);
        WeeklyService.validate(request("split",0,NEXT.end()),NEXT,TODAY);
    }

    @Test void placementScopeAndReviewAreRequired() {
        var started=new Template(1,TODAY,NEXT.end());
        var service=new WeeklyService(null,Clock.systemUTC());
        var teacher=new LoginUserDto(1,1,AccountType.STAFF,"","",1,"");
        var student=new LoginUserDto(2,2,AccountType.STUDENT,"","",1,"");
        for(var op:List.of("place","edit","remove")){
            var valid=request(op,"place".equals(op)?0:1,null);
            var invalid=request(op,"place".equals(op)?1:0,null);
            WeeklyService.validate(valid,NEXT,TODAY);
            assertThrows(IllegalArgumentException.class,()->WeeklyService.validate(valid,started,TODAY));
            assertThrows(IllegalArgumentException.class,()->WeeklyService.validate(invalid,NEXT,TODAY));
            assertThrows(IllegalArgumentException.class,()->service.save(teacher,valid));
            assertThrows(SecurityException.class,()->service.preview(student,valid));
        }
    }

    @Test void hidesTriggerAndForeignKeyDetailsForRestrictedAccountsToo() {
        for(int code:List.of(1216,1217,1451,1452,1644)) {
            var error=new SQLException("private detail","23000",code);
            var shown=assertThrows(IllegalArgumentException.class,()->WeeklyService.failure(error));
            assertFalse(shown.getMessage().contains("private detail"));
        }
    }

    @Test void rejectsDatesBeyondSchoolYearBeforeOpeningAConnection() {
        var service=new WeeklyService(null,Clock.systemUTC());
        var teacher=new LoginUserDto(1,1,AccountType.STAFF,"","",1,"");
        var beyond=TimetableFilter.LAST_DAY.plusDays(1);
        var edit=new Edit(1,0,0,"new",beyond,beyond,0,0,0,0,0,null,0,List.of());
        assertThrows(IllegalArgumentException.class,()->service.save(teacher,edit));
        assertThrows(IllegalArgumentException.class,()->service.period(teacher,1,"1限","09:00","10:00",beyond));
    }
}
