package jp.m.multi.service.settings;

import static org.junit.jupiter.api.Assertions.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.settings.SchoolSettings.Option;
import jp.m.multi.dto.settings.Setup.*;

class SetupServiceTest {
    private static Page prepare(int latest) {
        var group=new Group(1,2026,"A",3,1,List.of(new Program(2,10,"B",1,1,List.of())));
        var ref=new Reference(null,null,latest,List.of(new Option(3,"")),List.of(),List.of(),
                List.of(),List.of(group),List.of(),List.of());
        return SetupService.prepare(ref,LocalDate.of(2026,12,1));
    }

    private static Request form(Page page,Set<Long> programs,List<NewPeriod> periods) {
        return new Request(page.revision(),"A","08:00","24:00",page.dates(),
                List.of(new Selection(1,"A",3,programs)),null,periods,"");
    }

    @Test void firstYearAndLeapDayUseAprilBoundary() {
        assertEquals(2027,prepare(0).dates().year());
        assertEquals(2030,prepare(2029).dates().year());
        assertThrows(IllegalArgumentException.class,()->prepare(9998));
        var source=new Dates(2027,LocalDate.of(2027,4,5),LocalDate.of(2027,9,12),
                LocalDate.of(2027,10,3),LocalDate.of(2028,2,29));
        var dates=SetupService.dates(source,2028);
        assertEquals(LocalDate.of(2028,4,5),dates.first());
        assertEquals(LocalDate.of(2029,2,28),dates.last());
    }

    @Test void onlyCurrentRevisionAndMatchingProgramCanBeCopied() {
        var page=prepare(2026);
        var request=form(page,Set.of(2L),List.of());
        assertDoesNotThrow(()->SetupService.validate(page,request));
        assertThrows(IllegalArgumentException.class,()->SetupService.validate(prepare(2027),request));
        assertThrows(IllegalArgumentException.class,()->SetupService.validate(page,form(page,Set.of(10L),List.of())));
    }

    @Test void adjacentPeriodsAllowedButOverlappingPeriodsRejected() {
        var page=prepare(2026);
        var first=new NewPeriod(1,"A","08:30","09:00");
        var second=new NewPeriod(2,"B","09:00","09:50");
        assertDoesNotThrow(()->SetupService.validate(page,form(page,Set.of(),List.of(first,second))));
        var overlapping=new NewPeriod(2,"B","08:59","09:50");
        assertThrows(IllegalArgumentException.class,()->SetupService.validate(page,
                form(page,Set.of(),List.of(first,overlapping))));
    }

    @Test void staffAccessIsCheckedBeforeOpeningAConnection() {
        var service=new SettingsService(null).setup();
        var student=new LoginUserDto(1,1,AccountType.STUDENT,"","",1,"");
        assertThrows(SecurityException.class,()->service.load(student));
        assertThrows(SecurityException.class,()->service.progress(student,2027));
        assertThrows(SecurityException.class,()->service.save(student,null));
    }
}
