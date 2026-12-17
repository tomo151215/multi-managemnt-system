package jp.m.multi.service.settings;

import static jp.m.multi.service.settings.StudentCsvReaderTest.csv;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import jp.m.multi.dao.settings.AccountAdminDao;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.settings.AccountRow;
import jp.m.multi.dto.settings.StudentCsv;
import jp.m.multi.security.PasswordHasher;
import jp.m.multi.security.PasswordPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class StudentCsvImportTest {
    private static final LoginUserDto STAFF = new LoginUserDto(1, 11, AccountType.STAFF, "", "", 1, "");
    private final DataSource source = mock(DataSource.class);
    private final Connection check = mock(Connection.class);
    private final Connection tx = mock(Connection.class);
    private final PasswordHasher hasher = mock(PasswordHasher.class);
    private final AccountAdminDao dao = mock(AccountAdminDao.class);
    private final AccountAdminService service = new AccountAdminService(source, hasher, dao);
    private final List<char[]> buffers = new ArrayList<>();

    @BeforeEach
    void setUp() throws SQLException {
        when(source.getConnection()).thenReturn(check, tx);
        when(hasher.hash(any())).thenAnswer(invocation -> {
            char[] password = invocation.getArgument(0);
            assertNull(PasswordPolicy.validate(password, password));
            buffers.add(password);
            return "hash" + buffers.size();
        });
        var today = LocalDate.now();
        var operator = new AccountRow(1, AccountType.STAFF, 11, null, "", "", true, "rev",
                null, null, today.minusYears(1), null, today);
        when(dao.lock(tx, 1, 1)).thenReturn(List.of(operator));
    }

    @Test
    void studentCannotPreviewOrRegister() {
        var student = new LoginUserDto(2, 22, AccountType.STUDENT, "", "", 1, "");
        assertThrows(SecurityException.class, () -> service.studentCsv(student, csv(2), false));
        assertThrows(SecurityException.class, () -> service.studentCsv(student, csv(2), true));
        verifyNoInteractions(source, dao, hasher);
    }

    @Test
    void previewChecksAllRowsTogetherAndDoesNotIssuePasswords() throws SQLException {
        try (var result = service.studentCsv(STAFF, csv(2), false)) {
            assertEquals(2, result.csv().rows().size());
            verify(dao).csvConflicts(check, result.csv().rows());
            verify(check).close();
            verifyNoInteractions(hasher, tx);
            verifyNoMoreInteractions(dao);
        }
    }

    @Test
    void conflictAtConfirmationBlocksEntireBatchBeforeHashing() throws SQLException {
        var issue = new StudentCsv.Issue(3, "school_email", "登録済みです。");
        when(dao.csvConflicts(eq(check), anyList())).thenReturn(List.of(issue));
        try (var result = service.studentCsv(STAFF, csv(2), true)) {
            assertEquals(List.of(issue), result.csv().issues());
            assertTrue(result.csv().rows().isEmpty());
            verifyNoInteractions(hasher, tx);
        }
    }

    @Test
    void commitsAllRowsAfterHashingOutsideTheTransactionAndWipesPasswordsOnClose() throws SQLException {
        try (var result = service.studentCsv(STAFF, csv(2), true)) {
            var order = inOrder(check, hasher, tx, dao);
            order.verify(check).close();
            order.verify(hasher, times(2)).hash(any());
            order.verify(tx).setAutoCommit(false);
            order.verify(dao).lock(tx, 1, 1);
            order.verify(dao).createStudent(tx, result.csv().rows().getFirst(), "hash1");
            order.verify(dao).createStudent(tx, result.csv().rows().getLast(), "hash2");
            order.verify(tx).commit();
            assertEquals(20, result.passwordAt(0).length());
            assertEquals(20, result.passwordAt(1).length());
            assertNotSame(buffers.getFirst(), buffers.getLast());
        }
        assertErased();
    }

    @Test
    void duplicateDuringSecondInsertRollsBackReportsLineAndErasesAllSecrets() throws SQLException {
        doNothing().doThrow(new SQLException("duplicate", "23000", 1062))
                .when(dao).createStudent(eq(tx), any(), anyString());
        try (var result = service.studentCsv(STAFF, csv(2), true)) {
            assertEquals(3, result.csv().issues().getFirst().line());
            assertTrue(result.csv().rows().isEmpty());
        }
        verify(tx).rollback();
        verify(tx, never()).commit();
        assertErased();
    }

    @Test
    void otherSqlErrorsPropagateAfterRollback() throws SQLException {
        doNothing().doThrow(new SQLException("unavailable"))
                .when(dao).createStudent(eq(tx), any(), anyString());
        assertThrows(SQLException.class, () -> service.studentCsv(STAFF, csv(2), true));
        verify(tx).rollback();
        verify(tx, never()).commit();
        assertErased();
    }

    @Test
    void operatorRevokedAfterPreviewBlocksWrites() throws SQLException {
        when(dao.lock(tx, 1, 1)).thenReturn(List.of());
        assertThrows(SecurityException.class, () -> service.studentCsv(STAFF, csv(2), true));
        verify(tx).rollback();
        verify(dao, never()).createStudent(any(), any(), any());
        assertErased();
    }

    private void assertErased() {
        assertEquals(2, buffers.size());
        for (char[] buffer : buffers) assertArrayEquals(new char[20], buffer);
    }
}
