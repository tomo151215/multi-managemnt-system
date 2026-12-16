package jp.m.multi.dto.academic;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import jp.m.multi.dto.academic.AttendanceDto.Lesson;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AttendanceDtoTest {
    @Test void warningsCompareTheUnroundedProjection() {
        var subject = new AttendanceDto.Subject("実習", 202, 135, 199, 67, true, false, List.of());
        assertEquals("268.00", subject.getProjectedCredit().toPlainString());
        assertEquals(268, subject.getRequired());
        assertTrue(subject.isProjectionBelowTarget()); // 135 × 401 = 54,135 < 268 × 202 = 54,136
        assertFalse(new AttendanceDto.Subject("実習", 3, 2, 3, 1, true, false, List.of()).isProjectionBelowTarget());
        assertFalse(new AttendanceDto.Subject("実習", 0, 0, 3, 0, true, false, List.of()).isProjectionBelowTarget());
    }

    @Test void forecastUsesWholePeriodsAndKeepsImpossibleTargetsVisible() {
        var subject = new AttendanceDto.Subject("数学", 60, 36, 40, 12, true, false, List.of());
        assertEquals(100, subject.getEstimatedTotal());
        assertEquals(67, subject.getRequired());
        assertEquals(31, subject.getStillRequired());
        assertEquals(9, subject.getAbsenceAllowance());
        assertEquals("77.50", subject.getRequiredRate().toPlainString());
        assertEquals("60.00", subject.getProjectedCredit().toPlainString());
        assertEquals("基準未満", subject.getPaceLabel());
        assertEquals("達成見込みあり", subject.getOutlook());

        var deficit = new AttendanceDto.Subject("数学", 60, 35, 10, 12, true, false, List.of());
        assertEquals("達成困難", deficit.getOutlook());
        assertEquals(0, deficit.getAbsenceAllowance());
        assertEquals("120.00", deficit.getRequiredRate().toPlainString());
    }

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
