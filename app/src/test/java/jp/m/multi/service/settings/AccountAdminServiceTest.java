package jp.m.multi.service.settings;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import javax.sql.DataSource;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.settings.AccountPostAction;
import jp.m.multi.dao.settings.AccountAdminDao;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.settings.AccountRegistration;
import jp.m.multi.dto.settings.AccountRow;
import jp.m.multi.dto.settings.StaffProfile;
import jp.m.multi.security.PasswordHasher;
import jp.m.multi.security.PasswordPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AccountAdminServiceTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 13);
    private static final LoginUserDto STAFF = new LoginUserDto(1, 11, AccountType.STAFF, "", "", 1, "");
    private static final LoginUserDto STUDENT = new LoginUserDto(2, 22, AccountType.STUDENT, "", "", 1, "");
    private static final AccountRow OPERATOR = staff(1);
    private static final AccountRegistration PERSON = new AccountRegistration(AccountType.STUDENT, "new@example.ac.jp",
            "田中", "太郎", "たなか", "たろう", "123", null, null, null, null, null);
    private final DataSource source = mock(DataSource.class);
    private final Connection connection = mock(Connection.class);
    private final PasswordHasher hasher = mock(PasswordHasher.class);
    private final AccountAdminDao dao = mock(AccountAdminDao.class);
    private final AccountAdminService service = new AccountAdminService(source, hasher, dao);

    private static AccountRow staff(long id) {
        return new AccountRow(id, AccountType.STAFF, id * 11, null, "", "teacher@example.ac.jp", true, "rev",
                null, null, TODAY.minusYears(1), TODAY.plusDays(10), TODAY);
    }

    private static AccountRow student(LocalDate date) {
        return new AccountRow(2, AccountType.STUDENT, 22, "123", "", "", true, "rev",
                date, "GRADUATED", null, null, TODAY);
    }

    @BeforeEach
    void setUp() throws SQLException {
        when(source.getConnection()).thenReturn(connection);
        when(hasher.hash(any())).thenReturn("hash");
        when(dao.lock(connection, 1, 1)).thenReturn(List.of(OPERATOR));
        when(dao.lock(connection, 1, 2)).thenReturn(List.of(OPERATOR, student(TODAY)));
        when(dao.lock(connection, 1, 3)).thenReturn(List.of(OPERATOR, staff(3)));
    }

    @Test
    void studentCannotReadOrChangeAccounts() {
        assertEquals(AccessLevel.STAFF_ONLY, new AccountPostAction().getAccessLevel());
        assertThrows(SecurityException.class, () -> service.list(STUDENT, null, null, null, null));
        assertThrows(SecurityException.class, () -> service.issue(STUDENT, PERSON));
        assertThrows(SecurityException.class, () -> service.staffProfile(STUDENT, 1));
        assertThrows(SecurityException.class, () -> service.saveStaff(STUDENT, null));
        assertThrows(SecurityException.class, () -> service.resetPassword(STUDENT, 2, "rev", true, null, null));
        assertThrows(SecurityException.class, () -> service.stop(STUDENT, 2, "rev", true, AccountType.STUDENT, null));
        verifyNoInteractions(source);
    }

    @Test
    void issueCreatesPersonAndAccountTogetherAndOnlyPersistsHash() throws SQLException {
        char[] password = service.issue(STAFF, PERSON);
        assertNull(PasswordPolicy.validate(password, password));
        verify(hasher).hash(password);
        verify(dao).create(connection, PERSON, "hash");
        verify(connection).commit();
    }

    @Test
    void invalidRecipientCannotBeIssuedButAnExistingIdStillAllowsProfileCorrections() throws SQLException {
        var legacy = new AccountRegistration(AccountType.STAFF, "staff@local", "山田", "太郎",
                "やまだ", "たろう", null, "PART_TIME", "EMPLOYED", TODAY, TODAY, null);
        assertThrows(IllegalArgumentException.class, () -> service.issue(STAFF, legacy));
        verifyNoInteractions(source);
        var existing = new AccountRow(3, AccountType.STAFF, 33, null, "", legacy.email(), true, "rev",
                null,null,TODAY,null,TODAY);
        when(dao.lock(connection,1,3)).thenReturn(List.of(OPERATOR,existing));
        var profile = new StaffProfile(3,"rev",legacy,null,null,null,null);
        service.saveStaff(STAFF,profile);
        verify(dao).saveStaff(connection,profile);
    }

    @Test
    void duplicateStudentNumberRollsBackAccount() throws SQLException {
        doThrow(new SQLException("duplicate", "23000", 1062)).when(dao).create(connection, PERSON, "hash");
        assertThrows(IllegalArgumentException.class, () -> service.issue(STAFF, PERSON));
        verify(connection).rollback();
        verify(connection, never()).commit();
    }

    @Test
    void futureEmploymentEndOnRegistrationDoesNotRetireStaff() throws SQLException {
        var colleague = new AccountRegistration(AccountType.STAFF, "new@example.ac.jp", "山田", "太郎",
                "やまだ", "たろう", null, "PART_TIME", "EMPLOYED", TODAY, TODAY, TODAY.plusDays(60));
        service.issue(STAFF, colleague);
        verify(dao).create(connection, colleague, "hash");
        verify(dao, never()).stop(any(), any(), any());
    }

    @Test
    void resetRequiresIdentityConfirmationAndValidNewPassword() throws SQLException {
        char[] password = "Abcdefghij1!".toCharArray();
        assertThrows(IllegalArgumentException.class, () -> service.resetPassword(STAFF, 2, "rev", false, password, password));
        assertThrows(IllegalArgumentException.class, () -> service.resetPassword(STAFF, 2, "rev", true, password, new char[0]));
        verifyNoInteractions(source);
        service.resetPassword(STAFF, 2, "rev", true, password, password);
        verify(dao).resetPassword(connection, 2, "hash");
        verify(connection).commit();
    }

    @Test
    void staleRevisionOrLostOperatorAccessRollsBack() throws SQLException {
        char[] password = "Abcdefghij1!".toCharArray();
        assertThrows(IllegalArgumentException.class, () -> service.resetPassword(STAFF, 2, "stale", true, password, password));
        when(dao.lock(connection, 1, 2)).thenReturn(List.of(student(TODAY)));
        assertThrows(SecurityException.class, () -> service.resetPassword(STAFF, 2, "rev", true, password, password));
        verify(connection, times(2)).rollback();
        verify(dao, never()).resetPassword(any(), anyLong(), any());
    }

    @ParameterizedTest
    @CsvSource({"GRADUATED,-1", "GRADUATED,0", "GRADUATED,1", "WITHDRAWN,-365", "WITHDRAWN,0", "WITHDRAWN,1",
            "WITHDRAWN,", "UNKNOWN,-1"})
    void manualStudentStopOnOrAfterRecordedExit(String kind, Integer days) throws SQLException {
        var target = new AccountRow(2, AccountType.STUDENT, 22, "123", "", "", true, "rev",
                days == null ? null : TODAY.plusDays(days), kind, null, null, TODAY);
        when(dao.lock(connection, 1, 2)).thenReturn(List.of(OPERATOR, target));
        if (days != null && days <= 0 && !"UNKNOWN".equals(kind)) {
            service.stop(STAFF, 2, "rev", true, AccountType.STUDENT, null);
            verify(dao).stop(connection, target, null);
            verify(dao, never()).homeroomAfter(any(), anyLong(), any());
            verify(dao, never()).firstLessonAfter(any(), anyLong(), any());
            verify(connection).commit();
        } else {
            assertThrows(IllegalArgumentException.class, () -> service.stop(STAFF, 2, "rev", true, AccountType.STUDENT, null));
            verify(dao, never()).stop(any(), any(), any());
            verify(connection).rollback();
        }
    }

    @Test
    void staffProfileSaveAllowsOptionalFieldsAndDoesNotRetire() throws SQLException {
        var basic = new AccountRegistration(AccountType.STAFF, staff(3).email(), "姓", "名", "せい", "めい", null,
                "FULL_TIME", "ON_LEAVE", TODAY.minusYears(1), TODAY, TODAY.plusDays(12));
        var profile = new StaffProfile(3, "rev", basic, null, null, null, null);
        service.saveStaff(STAFF, profile);
        verify(dao).saveStaff(connection, profile);
        verify(dao, never()).stop(any(), any(), any());
        verify(connection).commit();
        assertThrows(IllegalArgumentException.class, () -> service.saveStaff(STAFF,
                new StaffProfile(3, "stale", basic, null, null, null, null)));
        assertThrows(IllegalArgumentException.class, () -> service.saveStaff(STAFF,
                new StaffProfile(2, "rev", basic, null, null, null, null)));
        verify(connection, times(2)).rollback();
    }

    @Test
    void invalidStaffDetailsAndIndirectRetirementAreRejected() {
        var basic = new AccountRegistration(AccountType.STAFF, staff(3).email(), "姓", "名", "せい", "めい", null,
                "FULL_TIME", "EMPLOYED", TODAY, TODAY, null);
        var retired = new AccountRegistration(AccountType.STAFF, staff(3).email(), "姓", "名", "せい", "めい", null,
                "FULL_TIME", "RETIRED", TODAY, TODAY, TODAY);
        for (var invalid : List.of(new StaffProfile(3, "rev", retired, null, null, null, null),
                new StaffProfile(3, "rev", basic, null, null, null, "no-address"),
                new StaffProfile(3, "rev", basic, null, "x".repeat(21), null, null),
                new StaffProfile(3, "rev", basic, null, null, "0".repeat(31), null),
                new StaffProfile(3, "rev", basic, LocalDate.MIN, null, null, null))) {
            assertThrows(IllegalArgumentException.class, () -> service.saveStaff(STAFF, invalid));
        }
        verifyNoInteractions(source);
    }

    @Test
    void pastAssignmentsPreventShorteningRecordedEmployment() throws SQLException {
        var basic = new AccountRegistration(AccountType.STAFF, staff(3).email(), "姓", "名", "せい", "めい", null,
                "FULL_TIME", "EMPLOYED", TODAY, TODAY, null);
        when(dao.assignedBefore(connection, 33, TODAY)).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.saveStaff(STAFF,
                new StaffProfile(3, "rev", basic, null, null, null, null)));
        verify(dao, never()).saveStaff(any(), any());
        verify(connection).rollback();
    }

    @Test
    void shorteningEmploymentChecksFutureAssignmentsEvenWithoutRetirement() throws SQLException {
        var basic = new AccountRegistration(AccountType.STAFF, staff(3).email(), "姓", "名", "せい", "めい", null,
                "FULL_TIME", "EMPLOYED", TODAY.minusYears(1), TODAY, TODAY);
        when(dao.homeroomAfter(connection, 33, TODAY)).thenReturn("2026年度 1組");
        assertThrows(IllegalArgumentException.class, () -> service.saveStaff(STAFF,
                new StaffProfile(3, "rev", basic, null, null, null, null)));
        verify(dao, never()).saveStaff(any(), any());
        verify(connection).rollback();
    }

    @Test
    void retirementMustBeConfirmedAndRespectEmploymentStart() throws SQLException {
        assertThrows(IllegalArgumentException.class, () -> service.stop(STAFF, 3, "rev", false, AccountType.STAFF, TODAY));
        assertThrows(IllegalArgumentException.class, () -> service.stop(STAFF, 3, "rev", true, AccountType.STAFF, TODAY.minusYears(2)));
        assertThrows(IllegalArgumentException.class, () -> service.stop(STAFF, 2, "rev", true, AccountType.STAFF, TODAY));
        service.stop(STAFF, 3, "rev", true, AccountType.STAFF, TODAY);
        verify(dao).homeroomAfter(connection, 33, TODAY);
        verify(dao).firstLessonAfter(connection, 33, TODAY);
        verify(dao).stop(connection, staff(3), TODAY);
        verify(connection).commit();
    }

    @ParameterizedTest
    @CsvSource({"true,false", "false,true", "true,true"})
    void retirementRequiresReassignmentBeforeDeactivation(boolean homeroom, boolean lesson) throws SQLException {
        LocalDate end = TODAY.plusDays(7);
        if (homeroom) when(dao.homeroomAfter(connection, 33, end)).thenReturn("2026年度 1組");
        if (lesson) when(dao.firstLessonAfter(connection, 33, end)).thenReturn(end.plusDays(1));
        var error = assertThrows(IllegalArgumentException.class,
                () -> service.stop(STAFF, 3, "rev", true, AccountType.STAFF, end));
        assertEquals(homeroom, error.getMessage().contains("担任交代（2026年度 1組）"));
        assertEquals(lesson, error.getMessage().contains("時間割の調整（" + end.plusDays(1)));
        verify(dao, never()).stop(any(), any(), any());
        verify(connection).rollback();
        verify(connection, never()).commit();
    }
}
