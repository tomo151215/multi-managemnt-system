package jp.m.multi.service.settings;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.settings.AcademicPlan.Term;
import jp.m.multi.dto.settings.AcademicPlan.Offering;
import org.junit.jupiter.api.Test;

class AcademicPlanServiceTest {
    private final LocalDate first = LocalDate.of(2027, 4, 1);
    private final LocalDate last = LocalDate.of(2028, 3, 31);
    private final Term term = new Term(1, 1, first, first.plusMonths(5), 0);
    private final List<Term> terms = List.of(term, new Term(2, 2, first.plusMonths(6), last, 0));

    @Test void canCorrectSecondTermWithoutChangingUnfinishedFirstTerm() {
        var subject = new Offering(1, "英語", false, "MISSING", "REQUIRED", 1);
        AcademicPlanService.validateOffering(terms, subject, "MISSING", "ELECTIVE", false, first);
        assertThrows(IllegalArgumentException.class,
                () -> AcademicPlanService.validateOffering(terms, subject, "OFF", "REQUIRED", false, first));
        assertThrows(IllegalArgumentException.class,
                () -> AcademicPlanService.validateOffering(terms, subject, "MISSING", "ELECTIVE", false, last));
    }

    @Test void cannotInventAnUnfinishedOfferingOrElectiveHomeroom() {
        var hr = new Offering(1, "朝HR", true, "REQUIRED", "REQUIRED", 1);
        for (String value : List.of("ELECTIVE", "MISSING", "OTHER", "REQUIRED")) {
            assertThrows(IllegalArgumentException.class,
                    () -> AcademicPlanService.validateOffering(terms, hr, value, "REQUIRED", true, first.minusDays(1)));
        }
    }

    @Test void removingBothTermsRequiresConfirmation() {
        var subject = new Offering(1, "英語", false, "REQUIRED", "OFF", 1);
        assertThrows(IllegalArgumentException.class,
                () -> AcademicPlanService.validateOffering(terms, subject, "OFF", "OFF", false, first.minusDays(1)));
        AcademicPlanService.validateOffering(terms, subject, "OFF", "OFF", true, first.minusDays(1));
    }

    @Test void staffOnly() {
        var service = new AcademicPlanService(null, Clock.systemUTC());
        var actor = new LoginUserDto(1, 2, AccountType.STUDENT, "例", null, 1, null);
        assertThrows(SecurityException.class, () -> service.read(actor, 2027, 0));
        assertThrows(SecurityException.class, () -> service.term(actor, 2027, 1, 0, first, last));
        assertThrows(SecurityException.class, () -> service.period(actor, 1, 0, first, "例", "09:00", "09:50"));
        assertThrows(SecurityException.class, () -> service.rebuild(actor, 2027, 1, 0, 1, 2, 3));
        assertThrows(SecurityException.class, () -> service.offering(actor, 2027, 1, 0, 1, "OFF", "OFF", true));
    }

    @Test void allowsInclusiveFiscalBoundaries() {
        AcademicPlanService.validateDates(2027, term, first, last, first.minusDays(1));
    }

    @Test void rejectsMovingAnActiveTermBackIntoTheFuture() {
        assertThrows(IllegalArgumentException.class,
                () -> AcademicPlanService.validateDates(2027, term, first.plusDays(1), last, first));
    }

    @Test void rejectsMovingFutureStartToToday() {
        var later = new Term(2, 2, first.plusMonths(6), last, 0);
        assertThrows(IllegalArgumentException.class,
                () -> AcademicPlanService.validateDates(2027, later, first, last, first));
    }

    @Test void rejectsReversedUnchangedAndOutOfYearDates() {
        LocalDate today = first.minusWeeks(1);
        assertThrows(IllegalArgumentException.class,
                () -> AcademicPlanService.validateDates(2027, term, first.minusDays(1), last, today));
        assertThrows(IllegalArgumentException.class,
                () -> AcademicPlanService.validateDates(2027, term, first, last.plusDays(1), today));
        assertThrows(IllegalArgumentException.class,
                () -> AcademicPlanService.validateDates(2027, term, last, first, today));
        assertThrows(IllegalArgumentException.class,
                () -> AcademicPlanService.validateDates(2027, term, term.start(), term.end(), today));
    }
}
