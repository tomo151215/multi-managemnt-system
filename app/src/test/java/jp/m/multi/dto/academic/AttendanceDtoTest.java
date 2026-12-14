package jp.m.multi.dto.academic;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import jp.m.multi.dto.academic.AttendanceDto.Lesson;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AttendanceDtoTest {
    @Test void schoolYearIncludesLeapDayAndKeepsAllLessonsIndependentOfHistoryPage() {
        var leap = LocalDate.of(2028,2,29);
        var first = new Lesson(leap,"1限","英語",null,"NORMAL","PRESENT",1,"09:00","10:00");
        var second = new Lesson(leap,"2限","簿記",null,"NORMAL",null,null,"09:00","10:00");
        var report = new AttendanceDto(1,1, Map.of(), List.of(first), false, List.of(), List.of(first,second));
        var days = report.days(2027);
        assertEquals(366,days.size());
        assertEquals(LocalDate.of(2027,4,1),days.getFirst().date());
        assertEquals(LocalDate.of(2028,3,31),days.getLast().date());
        assertEquals(List.of(first,second),days.stream().filter(d -> leap.equals(d.date())).findFirst().orElseThrow().lessons());
        assertTrue(report.days(2028).stream().allMatch(d -> d.lessons().isEmpty()));
    }
}
