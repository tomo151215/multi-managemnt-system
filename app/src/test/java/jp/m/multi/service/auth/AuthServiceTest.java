package jp.m.multi.service.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import jp.m.multi.dao.auth.AccountDao;
import jp.m.multi.dto.auth.AccountAuthDto;
import jp.m.multi.dto.auth.AccountStatusDto;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.security.PasswordHasher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class AuthServiceTest {
    private static final String EMAIL = "user@example.ac.jp";
    private final DataSource source = mock(DataSource.class);
    private final Connection connection = mock(Connection.class);
    private final AccountDao accounts = mock(AccountDao.class);
    private final PasswordHasher hasher = mock(PasswordHasher.class);
    private final char[] current = "initial".toCharArray();
    private final char[] replacement = "Abcdefghij1!".toCharArray();
    private AuthService service;

    @BeforeEach
    void setUp() throws SQLException {
        when(source.getConnection()).thenReturn(connection);
        when(hasher.hash(any())).thenReturn("dummy");
        service = new AuthService(source, accounts, hasher);
        when(hasher.verify(current, "old-hash")).thenReturn(true);
        when(hasher.hash(replacement)).thenReturn("new-hash");
    }

    private static AccountStatusDto status(AccountType type, boolean enabled, boolean profileEnabled) {
        return new AccountStatusDto(7, type.name(), enabled, 31L, profileEnabled, "田中 太郎",
                EMAIL, 11, "/example.png");
    }

    @ParameterizedTest
    @EnumSource(AccountType.class)
    void allowsExistingPasswordsWithoutApplyingNewPasswordRules(AccountType type) throws SQLException {
        var account = new AccountAuthDto(status(type, true, true), "old-hash");
        when(accounts.findBySchoolEmail(connection, EMAIL)).thenReturn(account);
        when(accounts.findAuthById(connection, 7)).thenReturn(account);
        LoginUserDto user = service.authenticate(" USER@example.ac.jp ", current);
        assertEquals(type, user.getAccountType());
        assertEquals(31, user.getProfileId());
    }

    @Test
    void unknownAddressAndWrongPasswordBothFailAfterVerification() throws SQLException {
        assertNull(service.authenticate(EMAIL, current));
        verify(hasher).verify(current, "dummy");
        var account = new AccountAuthDto(status(AccountType.STAFF, true, true), "old-hash");
        when(accounts.findBySchoolEmail(connection, EMAIL)).thenReturn(account);
        char[] wrong = "wrong".toCharArray();
        assertNull(service.authenticate(EMAIL, wrong));
        verify(hasher).verify(wrong, "old-hash");
        verify(accounts, never()).findAuthById(any(), anyLong());
    }

    @Test
    void rejectsNonAsciiSchoolAddressesAndOversizePasswordsBeforeDatabaseLookup() throws SQLException {
        assertNull(service.authenticate("学生@example.ac.jp", current));
        assertNull(service.authenticate("a".repeat(255), current));
        assertNull(service.authenticate(EMAIL, "あ".repeat(25).toCharArray()));
        verifyNoInteractions(source);
    }

    @Test
    void stoppedAccountsAndInactiveProfilesLoseBothNewAndExistingAccess() throws SQLException {
        for (AccountType type : AccountType.values()) {
            for (AccountStatusDto disabled : new AccountStatusDto[] {
                    status(type, false, true), status(type, true, false) }) {
                when(accounts.findBySchoolEmail(connection, EMAIL)).thenReturn(new AccountAuthDto(disabled, "old-hash"));
                when(accounts.findStatusById(connection, 7)).thenReturn(disabled);
                assertNull(service.authenticate(EMAIL, current));
                assertNull(service.currentUser(7));
            }
        }
    }

    @Test
    void rejectsResetOrSuspensionDuringVerification() throws SQLException {
        var active = status(AccountType.STUDENT, true, true);
        when(accounts.findBySchoolEmail(connection, EMAIL)).thenReturn(new AccountAuthDto(active, "old-hash"));
        when(accounts.findAuthById(connection, 7)).thenReturn(new AccountAuthDto(active, "reset-hash"),
                new AccountAuthDto(status(AccountType.STUDENT, false, true), "old-hash"));
        assertNull(service.authenticate(EMAIL, current));
        assertNull(service.authenticate(EMAIL, current));
    }

    @ParameterizedTest
    @EnumSource(AccountType.class)
    void changesOnlyOwnPasswordUsingVerifiedHashAndDetectsConcurrentUpdate(AccountType type) throws SQLException {
        var active = status(type, true, true);
        var user = active.toActiveUser();
        when(accounts.findAuthById(connection, 7)).thenReturn(new AccountAuthDto(active, "old-hash"));
        when(accounts.updatePassword(connection, user, "old-hash", "new-hash")).thenReturn(true, false);
        assertNull(service.changePassword(user, current, replacement, replacement));
        assertNotNull(service.changePassword(user, current, replacement, replacement));
        verify(accounts, times(2)).updatePassword(connection, user, "old-hash", "new-hash");
    }

    @Test
    void refusesWrongCurrentPasswordMismatchAndInactiveProfileWithoutWriting() throws SQLException {
        var active = status(AccountType.STUDENT, true, true);
        var user = active.toActiveUser();
        when(accounts.findAuthById(connection, 7)).thenReturn(new AccountAuthDto(active, "old-hash"),
                new AccountAuthDto(status(AccountType.STUDENT, true, false), "old-hash"));
        assertNotNull(service.changePassword(user, current, replacement, current));
        assertNotNull(service.changePassword(user, "wrong".toCharArray(), replacement, replacement));
        assertNotNull(service.changePassword(user, current, replacement, replacement));
        verify(accounts, never()).updatePassword(any(), any(), any(), any());
    }
}
