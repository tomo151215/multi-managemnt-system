package jp.m.multi.service.academic;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import jp.m.multi.dao.academic.StudentAttendanceDao.Count;
import jp.m.multi.dao.academic.StudentAttendanceDao.Plan;
import jp.m.multi.dto.academic.AttendanceDto.Subject;
import org.junit.jupiter.api.Test;

class AttendanceReportTest {
    private static final LocalDate START = LocalDate.of(2026, 4, 1);
    private static final LocalDate NEXT_MONDAY = LocalDate.of(2026, 4, 13);
    private static final LocalDate END = LocalDate.of(2026, 5, 10);

    private Plan version(LocalDate from, LocalDate to, int placements, int teaching, int registered) {
        return new Plan(1, "簿記", 1, START, END, true, true, true, from, to, placements, teaching, registered);
    }

    @Test void countsCompletedLessonsAndCompleteTeachingWeeksAcrossTemplateVersions() {
        var plans = List.of(version(START, LocalDate.of(2026, 4, 22), 3, 1, 1),
                version(LocalDate.of(2026, 4, 23), END, 2, 1, 2));
        var counts = List.of(new Count(1, 1, "PRESENT", true, 1), new Count(1, 1, "EXCUSED", true, 1),
                new Count(1, 1, "LATE", true, 1), new Count(1, 1, null, true, 8),
                new Count(1, 1, "PRESENT", false, 5));
        Subject s = AttendanceReport.subjects(plans, counts, NEXT_MONDAY, END).getFirst();
        assertAll(() -> assertTrue(s.ready()), () -> assertEquals(3, s.total()), () -> assertEquals(2, s.credited()),
                () -> assertEquals(5, s.remaining()), () -> assertEquals(8, s.getEstimatedTotal()),
                () -> assertEquals(6, s.getRequired()), () -> assertEquals(4, s.getStillRequired()),
                () -> assertEquals(new BigDecimal("80.00"), s.getRequiredRate()),
                () -> assertEquals(new BigDecimal("5.33"), s.getProjectedCredit()),
                () -> assertEquals(1, s.getAbsenceAllowance()), () -> assertEquals("基準以上", s.getPaceLabel()));
    }

    @Test void distinguishesUnregisteredWeeksFromRegisteredVacationWeeksAndNoActuals() {
        Subject missing = AttendanceReport.subjects(List.of(version(START, END, 2, 0, 3)),
                List.of(), NEXT_MONDAY, END).getFirst();
        Subject vacation = AttendanceReport.subjects(List.of(version(START, END, 2, 0, 4)),
                List.of(), NEXT_MONDAY, END).getFirst();
        assertAll(() -> assertFalse(missing.ready()), () -> assertEquals("設定未完了", missing.getOutlook()),
                () -> assertTrue(vacation.ready()), () -> assertEquals(0, vacation.remaining()),
                () -> assertNull(vacation.getRequiredRate()), () -> assertNull(vacation.getPace()),
                () -> assertNull(vacation.getProjectedCredit()), () -> assertEquals("実績なし", vacation.getOutlook()));
    }

    @Test void gapInTemplateCoverageAndUnconfirmedLessonsPreventFinalAssessment() {
        var plans = List.of(version(START.plusDays(1), END, 1, 0, 0));
        var counts = List.of(new Count(1, 1, "PRESENT", true, 2), new Count(1, 1, null, true, 1));
        Subject s = AttendanceReport.subjects(plans, counts, END.plusDays(1), END).getFirst();
        assertFalse(s.ready());
        assertFalse(s.yearClosed());
        assertEquals(2, s.total());
    }

    @Test void templatesStartingOnOrAfterExitCannotCloseTheYear() {
        var plans = List.of(version(NEXT_MONDAY, END, 1, 0, 0));
        Subject missing = AttendanceReport.subjects(plans, List.of(), NEXT_MONDAY, NEXT_MONDAY.minusDays(1)).getFirst();
        assertFalse(missing.ready());
        assertFalse(missing.yearClosed());
        assertEquals("設定未完了", missing.getOutlook());
    }

    @Test void confirmedEventIsCountedButTheYearDoesNotCloseWhileTheLastPeriodIsInProgress() {
        var plans = List.of(version(START, END, 1, 0, 0));
        var ongoing = new Count(1, 1, "PRESENT", true, 3, true);
        var report = AttendanceReport.subjects(plans, List.of(ongoing), END.plusDays(1), END).getFirst();
        assertEquals(3, report.total());
        assertEquals(3, report.credited());
        assertFalse(report.yearClosed());
        assertEquals("見込み必要数達成", report.getOutlook());
    }

    @Test void zeroForecastInLastWeekBecomesFinalOnlyAfterEveryCountableLessonIsConfirmed() {
        var plans = List.of(version(START, END, 1, 0, 0));
        var done = new Count(1, 1, "PRESENT", true, 2);
        var pending = new Count(1, 1, null, true, 1);
        LocalDate afterLastWeek = END.plusDays(1);
        Subject open = AttendanceReport.subjects(plans, List.of(done, pending), afterLastWeek, END).getFirst();
        Subject closed = AttendanceReport.subjects(plans, List.of(done), afterLastWeek, END).getFirst();
        assertFalse(open.yearClosed());
        assertEquals("年度確定・基準以上", closed.getOutlook());
    }
}
