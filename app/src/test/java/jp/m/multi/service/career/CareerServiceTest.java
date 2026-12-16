package jp.m.multi.service.career;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import jp.m.multi.dto.auth.*;
import jp.m.multi.dto.career.Career.*;
import jp.m.multi.dto.career.CareerForm;

class CareerServiceTest {
    private final Counts me = new Counts(1,"本人",1,1,1,1,0,0,0,30);
    private final Counts a = new Counts(2,"A",1,1,1,1,1,1,1,30);
    private final Counts b = new Counts(3,"B",2,1,1,1,2,0,1,30);

    @Test void includesZerosAndOnlyWarnsBelowBothWithAtLeastThree() {
        var rows = List.of(me,a,b);
        var group=CareerService.statistics(rows,1,"class");
        assertEquals(1, group.applications().average());
        assertEquals(1, group.applications().median());
        assertTrue(group.applications().attention());
        assertFalse(group.currentOffers().attention());
        assertTrue(group.totalOffers().attention());
        var pair=CareerService.statistics(rows,1,"course");
        assertEquals(0.5, pair.applications().median());
        assertFalse(pair.applications().attention());
        assertNull(CareerService.statistics(rows,4,"level"));
    }

    @Test void supportFiltersDoNotShrinkTheComparisonGroup() {
        var service=new CareerService(null);
        var rows=List.of(me,a,b);
        var filtered=service.support(rows,"class",0,0,true);
        assertEquals(1,filtered.size());
        assertEquals(1,filtered.getFirst().counts().studentId());
        assertTrue(filtered.getFirst().applicationsLow());
        assertFalse(filtered.getFirst().offersLow());
        assertTrue(service.support(rows,"course",0,0,true).isEmpty());
    }

    @Test void rejectsOtherStudentsAndStaffProxyWrites() {
        var service=new CareerService(null);
        var student=new LoginUserDto(1,1,AccountType.STUDENT,"","",1,"");
        var staff=new LoginUserDto(2,2,AccountType.STAFF,"","",1,"");
        var filter=new Filter("","","","","course","number",2,0,1,false);
        assertThrows(SecurityException.class,()->service.load(student,filter));
        var mine=new Filter("","","","","course","number",0,0,1,true);
        assertThrows(SecurityException.class,()->service.load(student,mine));
        assertTrue(mine.includes(me,30));
        assertFalse(mine.includes(me,31));
        assertTrue(filter.includes(me,31));
        for (String action : List.of("step","question","offer","withdraw","cancel","apply","result","memo","create","remove")) {
            var form=new CareerForm(Map.of("operation",new String[]{action}));
            assertThrows(SecurityException.class,()->service.save(staff,form));
        }
    }

    @Test void orderAndUnknownDatesAreIndependent() {
        var f=new CareerForm(Map.of("order",new String[]{"2"},"name",new String[]{"one","two"}));
        assertNull(f.date("starts"));
        assertEquals(2,f.order());
        assertThrows(IllegalArgumentException.class,()->f.text("name",180,true));
    }

    @Test void invalidFiltersAreRejectedBeforeOpeningAConnection() {
        var service=new CareerService(null);
        var teacher=new LoginUserDto(2,2,AccountType.STAFF,"","",1,"");
        for (var invalid : List.of(
                new Filter("","架空","","","course","number",0,0,1,false),
                new Filter("","","OTHER","MISSING","course","number",0,0,1,false),
                new Filter("","","","NA","school","number",0,0,1,false),
                new Filter("","","","","class","unknown",0,0,1,false))) {
            assertThrows(IllegalArgumentException.class,()->service.load(teacher,invalid));
        }
    }

    @Test void validatesSharedWebsiteAndApplicationTokenWithoutEchoingBadInput() {
        String token=java.util.UUID.randomUUID().toString();
        String site="https://example.jp/募集?q=東京";
        var form=new CareerForm(Map.of("token",new String[]{token},"website",new String[]{site}));
        assertEquals(token,form.requestToken());
        assertEquals(site,form.website());
        for (String bad : List.of("javascript:void(0)","https://a:b@example.jp","https://","file:///tmp/")) {
            var rejected=new CareerForm(Map.of("website",new String[]{bad},"token",new String[]{bad}));
            assertThrows(IllegalArgumentException.class,rejected::website);
            assertFalse(assertThrows(IllegalArgumentException.class,rejected::requestToken).getMessage().contains(bad));
        }
    }
}
