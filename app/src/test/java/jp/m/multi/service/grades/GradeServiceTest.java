package jp.m.multi.service.grades;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ConcurrentModificationException;
import java.util.List;
import javax.sql.DataSource;
import jp.m.multi.dao.grades.GradeDao;
import jp.m.multi.dto.academic.GradeDto;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.grades.GradeEdit;
import org.junit.jupiter.api.Test;

/** 要件 2.1・2.3・8.1、DBML 09。 */
class GradeServiceTest {
    private final DataSource db = mock(DataSource.class);
    private final Connection c = mock(Connection.class);
    private final GradeDao dao = mock(GradeDao.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-03-31T15:00:00Z"), ZoneId.of("Asia/Tokyo"));
    private final GradeService grades = new GradeService(db, clock, dao);
    private final LoginUserDto staff = new LoginUserDto(10, 7, AccountType.STAFF, "", "", 1, "");
    private final GradeEdit edit = new GradeEdit(2026, 1, 10, 2, null, BigDecimal.ZERO, false);

    @Test void decimalsKeepPrecisionAndBlanksAreNotZero() {
        assertEquals(BigDecimal.ZERO, GradeEdit.parseScore("0"));
        assertEquals(new BigDecimal("100.0"), GradeEdit.parseScore("100.0"));
        String precise = "79." + "9".repeat(30);
        assertEquals(new BigDecimal(precise), GradeEdit.parseScore(precise));
        for (String raw : List.of("", "-1", "100.0001", "1e2", precise + "9")) {
            assertThrows(IllegalArgumentException.class, () -> GradeEdit.parseScore(raw));
        }
        assertThrows(IllegalArgumentException.class, () -> new GradeEdit(2026, 3, 10, 2, null, BigDecimal.TEN, false));
    }

    @Test void annualMeanRoundsOnlyForDisplayWithoutPromotingTheBandOrChangingTermPrecision() {
        var score = new BigDecimal("79.9951");
        var annual = new GradeDto(3, 1, "英語", null, "PUBLIC", score, "B", 1, 1, score, null);
        assertEquals("80.00", annual.getScoreLabel());
        assertEquals("80.00", annual.getSummaryScore().toPlainString());
        assertEquals(score, annual.score());
        assertEquals("B", annual.band());
        var term = new GradeDto(1, 1, "英語", "REQUIRED", "PUBLIC", score, null, 1, 1, score, null);
        assertEquals("79.9951", term.getScoreLabel());
        assertEquals("79.995", term.getSummaryScore().toPlainString());
    }

    @Test void rejectsStudentBeforeAccessingDb() {
        var student = new LoginUserDto(1, 2, AccountType.STUDENT, "", "", 1, "");
        assertThrows(SecurityException.class, () -> grades.save(student, edit));
        assertThrows(SecurityException.class, () -> grades.load(student, null));
        verifyNoInteractions(db);
    }

    @Test void firstZeroIsSavedAsPrivateOnEligibleEnrollment() throws SQLException {
        when(db.getConnection()).thenReturn(c);
        when(dao.lockEnrollment(c, edit)).thenReturn(true);
        when(dao.save(c, edit, LocalDateTime.now(clock))).thenReturn(true);
        grades.save(staff, edit);
        verify(c).commit();
        verify(c, never()).rollback();
    }

    @Test void missingEnrollmentOrHrAbortsBeforeSave() throws SQLException {
        when(db.getConnection()).thenReturn(c);
        assertThrows(IllegalArgumentException.class, () -> grades.save(staff, edit));
        verify(dao, never()).save(any(), any(), any());
        verify(c).rollback();
    }

    @Test void staleCorrectionAndDuplicateFirstEntryBothRollback() throws SQLException {
        when(db.getConnection()).thenReturn(c);
        when(dao.lockEnrollment(eq(c), any())).thenReturn(true);
        var correction = new GradeEdit(2026, 1, 10, 2, 1L, new BigDecimal("79.5"), true);
        assertThrows(ConcurrentModificationException.class, () -> grades.save(staff, correction));
        assertThrows(ConcurrentModificationException.class, () -> grades.save(staff, edit));
        verify(c, times(2)).rollback();
        verify(c, never()).commit();
    }

    @Test void lockTimeoutAndDeadlockAreConflictsButDatabaseOutageIsNot() throws SQLException {
        when(db.getConnection()).thenReturn(c);
        when(dao.lockEnrollment(c, edit)).thenThrow(new SQLException("timeout", "HY000", 1205))
                .thenReturn(true).thenThrow(new SQLException("offline", "08006"));
        when(dao.save(c, edit, LocalDateTime.now(clock))).thenThrow(new SQLException("deadlock", "40001", 1213));
        assertThrows(ConcurrentModificationException.class, () -> grades.save(staff, edit));
        assertThrows(ConcurrentModificationException.class, () -> grades.save(staff, edit));
        assertThrows(SQLException.class, () -> grades.save(staff, edit));
        verify(c, times(3)).rollback();
        verify(c, never()).commit();
    }
}
