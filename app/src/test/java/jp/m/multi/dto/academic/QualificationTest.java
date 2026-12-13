package jp.m.multi.dto.academic;

import static org.junit.jupiter.api.Assertions.*;
import java.time.LocalDate;
import jp.m.multi.dto.academic.StudentInfoDto.Qualification;
import org.junit.jupiter.api.Test;

class QualificationTest {
    @Test void groupsByExamSchoolYearAndIncludesLastDayOfValidity() {
        LocalDate exam = LocalDate.of(2025, 3, 31);
        LocalDate acquired = exam.plusDays(1);
        LocalDate expiry = acquired.plusYears(3);
        var passed = new Qualification("CompTIA Network+", 2, exam, "PASSED", acquired, "LIMITED", expiry,
                null, 1, 1, 0, true);
        var pending = new Qualification("簿記", 1, acquired, "PENDING", null, null, null, null, 2, 2, 0, false);
        assertEquals(2024, passed.getYear());
        assertEquals(2025, pending.getYear());
        assertFalse(passed.isExpiredOn(expiry));
        assertTrue(passed.isExpiredOn(expiry.plusDays(1)));
        assertFalse(pending.isPassed());
    }
}
