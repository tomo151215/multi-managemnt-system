package jp.m.multi.service.academic;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;
import javax.sql.DataSource;
import jp.m.multi.dao.academic.StudentAttendanceDao;
import jp.m.multi.dao.academic.StudentGradeDao;
import jp.m.multi.dao.academic.StudentInfoDao;
import jp.m.multi.dto.academic.AttendanceOutlook.Target;
import jp.m.multi.dto.academic.GradeDto;
import jp.m.multi.dto.academic.QualificationEdit;
import jp.m.multi.dto.academic.StudentEdit;
import jp.m.multi.dto.academic.StudentDirectoryFilter;
import jp.m.multi.dto.academic.StudentInfoDto.Membership;
import jp.m.multi.dto.academic.StudentInfoDto.Profile;
import jp.m.multi.dto.academic.StudentInfoFilter;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import org.junit.jupiter.api.Test;

/** 要件 2.1, 3.1, 6.3, 8.1。 */
class StudentInfoServiceTest {
    private final DataSource db = mock(DataSource.class);
    private final Connection c = mock(Connection.class);
    private final StudentInfoDao info = mock(StudentInfoDao.class);
    private final StudentGradeDao grades = mock(StudentGradeDao.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-03-31T15:00:00Z"), ZoneId.of("Asia/Tokyo"));
    private final StudentInfoService service = new StudentInfoService(db, info, mock(StudentAttendanceDao.class), grades, clock);
    private final LoginUserDto student = new LoginUserDto(5, 1, AccountType.STUDENT, "", "", 1, "");
    private final LoginUserDto staff = new LoginUserDto(6, 2, AccountType.STAFF, "", "", 1, "");
    private final StudentInfoFilter marks = new StudentInfoFilter(null, "grades", 0, "all", null, "all", 1);
    private final Profile profile = new Profile("1", "", "", null, null, null, "", null, null, null, null, null, null, null, true);

    @Test void reportNoteCountsNormalizedLineBreaksAndRejectsExcessBeforeRead() {
        LocalDate today = LocalDate.now(clock);
        String note = "連絡\r\n".repeat(38) + "\r" + "𠮷".repeat(942) + "末";
        String normalized = StudentInfoService.attendanceNote(note);
        assertEquals(2000, normalized.length());
        assertEquals("連絡\n".repeat(38) + "\n" + "𠮷".repeat(942) + "末", normalized);
        assertEquals("", StudentInfoService.attendanceNote(null));
        for (String invalid : List.of(note + "字", "\r\n".repeat(40), "\r".repeat(40), "𠮷".repeat(1001))) {
            assertThrows(IllegalArgumentException.class, () -> service.attendancePdf(staff, 1, today, today, invalid));
        }
        verifyNoInteractions(db);
    }

    @Test void unpublishedRowsKeepTheirStatusWithoutStatisticsInEveryStudentView() throws SQLException {
        when(db.getConnection()).thenReturn(c);
        when(info.profile(c, 1, 5)).thenReturn(profile);
        var hidden = new GradeDto(1, 1, "英語", "REQUIRED", "PRIVATE", BigDecimal.ZERO,
                null, 2, 10, BigDecimal.TEN, BigDecimal.ONE);
        var annual = new GradeDto(3, 1, "英語", null, "UNAVAILABLE", null, null, null, 10, null, null);
        var publicZero = new GradeDto(2, 1, "英語", "REQUIRED", "PUBLIC", BigDecimal.ZERO,
                null, 1, 1, BigDecimal.ZERO, null);
        when(grades.grades(c, 1, 2026)).thenReturn(List.of(hidden, annual, publicZero));
        var record = service.load(student, marks);
        for (var rows : List.of(record.grades(), record.gradeYears().get(2026), service.dashboard(student).record().grades())) {
            assertEquals(List.of("PRIVATE", "UNAVAILABLE", "PUBLIC"), rows.stream().map(GradeDto::state).toList());
            for (var row : rows.subList(0, 2)) {
                assertNull(row.score());
                assertNull(row.standing());
                assertNull(row.band());
                assertNull(row.mean());
                assertNull(row.deviation());
                assertEquals(0, row.population());
            }
            assertEquals(publicZero, rows.getLast());
        }
        verify(grades, never()).gradesForStaff(any(), anyLong(), anyInt());
    }

    @Test void datesOutsideTheSchoolYearAreValidationErrorsEvenAtDateLimits() throws SQLException {
        when(db.getConnection()).thenReturn(c);
        when(info.profile(c, 1, 5)).thenReturn(profile);
        for (LocalDate date : List.of(LocalDate.MIN, LocalDate.MAX)) {
            var filter = new StudentInfoFilter(2026, "attendance", 0, "all", date, "all", 1);
            assertThrows(IllegalArgumentException.class, () -> service.load(student, filter));
            assertThrows(IllegalArgumentException.class, () ->
                    new QualificationEdit(1, 1, 1, null, null, date, "PENDING", false, null, null, null, null));
        }
    }

    @Test void homeLoadsOwnSubjectForecastsAndPublicGradesWithoutAttendanceHistory() throws SQLException {
        var attendance = mock(StudentAttendanceDao.class);
        var service = new StudentInfoService(db,info,attendance,grades,clock);
        when(db.getConnection()).thenReturn(c);
        when(info.profile(c,1,5)).thenReturn(profile);
        assertThrows(SecurityException.class, () -> service.dashboard(staff));
        assertEquals(2026,service.dashboard(student).record().year());
        verify(info).careerDigest(c,1);
        verify(attendance).counts(c,1,2026,LocalDate.now(clock));
        verify(attendance).plans(c,1,2026,LocalDate.of(2026,4,6),LocalDate.of(2027,3,31));
        verify(grades).grades(c,1,2026);
        verify(grades).summary(c,1,2026);
        verify(info).qualifications(c,1);
        verifyNoMoreInteractions(attendance,grades);
    }

    @Test void studentGradesSkipAttendanceAndHistoryUpdatesSkipChartData() throws SQLException {
        var attendance = mock(StudentAttendanceDao.class);
        var service = new StudentInfoService(db,info,attendance,grades,clock);
        when(db.getConnection()).thenReturn(c);
        when(info.profile(c,1,5)).thenReturn(profile);
        service.load(student,marks);
        verifyNoInteractions(attendance);
        var filter = new StudentInfoFilter(null, "attendance", 1, "LATE", null, "all", 1);
        service.load(student,filter,false);
        verify(attendance,never()).activity(any(),anyLong(),anyInt(),any());
        service.load(student,filter);
        verify(attendance).activity(c,1,2026,LocalDate.now(clock));
    }

    @Test void studentCannotChooseAnotherStudentEvenViaDirectServiceCalls() {
        assertThrows(SecurityException.class, () -> service.directory(student, null));
        assertThrows(SecurityException.class, () -> service.outlook(student, null, "", "", null));
        assertThrows(SecurityException.class, () -> service.loadForStaff(student, 3, marks));
        assertThrows(SecurityException.class, () -> service.photoKeyForStaff(student, 3));
        assertThrows(SecurityException.class, () -> service.gradesPdf(student, 3, 2026, 0));
        assertThrows(SecurityException.class, () -> service.attendancePdf(student, 3, null, null, ""));
        assertThrows(SecurityException.class, () -> service.saveQualification(student, null));
        assertThrows(SecurityException.class, () -> service.updateProfile(student, null));
        assertThrows(SecurityException.class, () -> service.registerExit(student, 1, 0, "GRADUATED", LocalDate.now(clock)));
        assertThrows(SecurityException.class, () -> service.load(staff, marks));
        assertThrows(SecurityException.class, () -> service.photoKey(staff));
        verifyNoInteractions(db);
    }

    @Test void filtersOutlookBeforePagingAndUsesOneQueryPerBatchForFactsAndPlans() throws SQLException {
        var attendance = mock(StudentAttendanceDao.class);
        var service = new StudentInfoService(db, info, attendance, grades, clock);
        var filter = new StudentDirectoryFilter(null, 0, "mine", "", "number", 1);
        var targets = LongStream.rangeClosed(1, 31).mapToObj(id -> new Target(id, "" + id, "氏名", "組", null)).toList();
        var today = LocalDate.now(clock);
        var end = LocalDate.of(2026, 4, 12);
        var plan = new StudentAttendanceDao.Plan(1, "英語", 1, today, end, true, true, true, today, end, 2, 1, 1);
        var counts = new StudentAttendanceDao.Count(1, 1, "ABSENT", true, 9);
        when(db.getConnection()).thenReturn(c);
        when(info.outlookTargets(c, 2, 2026, today, filter)).thenReturn(targets);
        when(attendance.batchPlans(eq(c),anyList(),eq(2026),any(),any())).thenReturn(Map.of(31L,List.of(plan)));
        when(attendance.batchCounts(eq(c),anyList(),eq(2026),eq(today))).thenReturn(Map.of(31L,List.of(counts)));
        var result = service.outlook(staff, filter, "達成困難", "英", 400);
        assertEquals(1, result.total());
        assertEquals(31, result.rows().getFirst().student().id());
        assertEquals(new BigDecimal("400.00"), result.rows().getFirst().subject().getRequiredRate());
        verify(attendance).batchPlans(eq(c),anyList(),eq(2026),any(),any());
        verify(attendance).batchCounts(eq(c),anyList(),eq(2026),eq(today));
        verifyNoMoreInteractions(attendance);
        assertEquals(0, service.outlook(staff, filter, "設定未完了", "", 0).total());
        assertEquals(30, service.outlook(staff, filter, "設定未完了", "", null).total());
    }

    @Test void optionalFieldsCanRemainNullAndStaleUpdatesCannotOverwrite() throws SQLException {
        var input = new StudentEdit(1, 8, "姓", "名", "せい", "めい", null, null, "", " ", null, "", null);
        assertNull(input.address());
        assertNull(input.phone());
        assertNull(input.contactEmail());
        assertThrows(IllegalArgumentException.class, () ->
                new StudentEdit(1, 8, "", "名", "せい", "めい", null, null, null, null, null, null, null));
        when(db.getConnection()).thenReturn(c);
        assertThrows(ConcurrentModificationException.class, () -> service.updateProfile(staff, input));
        when(info.updateProfile(c, input)).thenReturn(1);
        assertDoesNotThrow(() -> service.updateProfile(staff, input));
    }

    @Test void preservesAddressLineBreaksAndValidatesSingleLineContacts() {
        String street = "あ".repeat(498) + "\r\n室";
        var input = new StudentEdit(1, 0, "姓", "名", "せい", "めい", null, null, null,
                "mail@example.test", null, street, "まち\r\nへや");
        assertEquals("あ".repeat(498) + "\n室", input.address());
        assertEquals("まち\nへや", input.addressKana());
        assertThrows(IllegalArgumentException.class, () -> new StudentEdit(1, 0, "姓", "名", "せい", "めい",
                null, null, null, "mail　name@example.test", null, null, null));
        assertThrows(IllegalArgumentException.class, () -> new StudentEdit(1, 0, "姓", "名", "せい", "めい",
                null, null, null, null, null, street + "番", null));
    }

    @Test void exitIsSeparateFromAccountStopAndDoesNotRemoveFutureRecords() throws SQLException {
        var today = LocalDate.now(clock);
        when(db.getConnection()).thenReturn(c);
        when(info.lockForExit(c, 1, 2)).thenReturn(1);
        when(info.hasLaterRecords(c, 1, today)).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.registerExit(staff, 1, 2, "WITHDRAWN", today));
        verify(c).rollback();
        verify(info, never()).insertExit(any(), anyLong(), any(), any());
        assertThrows(ConcurrentModificationException.class, () -> service.registerExit(staff, 1, 1, "GRADUATED", today));
        service.registerExit(staff, 1, 2, "GRADUATED", today.plusDays(1));
        verify(info).insertExit(c, 1, today.plusDays(1), "GRADUATED");
        verify(c).commit();
        verify(c, times(2)).rollback();
    }

    @Test void retroactiveExitAndCorrectionRequireAnActiveAccountAndCurrentExitVersion() throws SQLException {
        var date = LocalDate.now(clock).minusDays(2);
        when(db.getConnection()).thenReturn(c);
        when(info.lockForExit(c, 1, 3)).thenReturn(1);
        service.registerExit(staff, 1, 3, "GRADUATED", date);
        verify(info).insertExit(c, 1, date, "GRADUATED");
        when(info.lockForExit(c, 1, 4)).thenReturn(1);
        when(info.updateExit(c, 1, date.plusDays(1), "WITHDRAWN", 0L)).thenReturn(1);
        service.registerExit(staff, 1, 4, "WITHDRAWN", date.plusDays(1), 0L);
        assertThrows(ConcurrentModificationException.class,
                () -> service.registerExit(staff, 1, 4, "WITHDRAWN", date, 1L));
        assertThrows(ConcurrentModificationException.class,
                () -> service.registerExit(staff, 1, 5, "WITHDRAWN", date, 1L));
        verify(info,times(2)).updateExit(eq(c), eq(1L), any(), any(), anyLong());
        verify(c,times(2)).rollback();
        verify(c,times(2)).commit();
    }

    @Test void missingQualificationReferenceIsExplainedWithBothMysqlErrorCodes() throws SQLException {
        when(db.getConnection()).thenReturn(c);
        var edit = new QualificationEdit(1, 1, 1, null, null, LocalDate.now(clock),
                "PENDING", false, null, null, null, null);
        when(info.saveQualification(c, edit)).thenThrow(new SQLException("FK", "23000", 1216))
                .thenThrow(new SQLException("FK", "23000", 1452));
        for (int i = 0; i < 2; i++) {
            var failure = assertThrows(IllegalArgumentException.class, () -> service.saveQualification(staff, edit));
            assertEquals("生徒または資格が登録されていません。", failure.getMessage());
        }
    }

    @Test void preventsFutureExamAndDistinguishesUnconfirmedFromConfirmedPass() {
        LocalDate date = LocalDate.now(clock);
        var pending = new QualificationEdit(1, 1, 1, null, null, date, "PASSED", false, date, null, null, null);
        assertEquals("PENDING", pending.result());
        assertNull(pending.acquired());
        var future = new QualificationEdit(1, 1, 2, null, null, date.plusDays(1), "PENDING", false, null, null, null, null);
        assertThrows(IllegalArgumentException.class, () -> service.saveQualification(staff, future));
        var futureAcquisition = new QualificationEdit(1, 1, 2, null, null, date, "PASSED", true,
                date.plusDays(1), "UNLIMITED", null, null);
        assertThrows(IllegalArgumentException.class, () -> service.saveQualification(staff, futureAcquisition));
        assertThrows(IllegalArgumentException.class, () ->
                new QualificationEdit(1, 1, 1, 1L, 0L, date, "PASSED", true, date, "LIMITED", null, null));
        assertDoesNotThrow(() ->
                new QualificationEdit(1, 1, 1, 1L, 0L, date, "PASSED", true, date, "UNLIMITED", null, null));
        verifyNoInteractions(db);
    }

    @Test void qualificationChangesCommitTogetherAndRejectConcurrentUpdates() throws SQLException {
        when(db.getConnection()).thenReturn(c);
        var edit = new QualificationEdit(1, 1, 1, 1L, 0L, LocalDate.now(clock),
                "PENDING", false, null, null, null, null);
        when(info.saveQualification(c, edit)).thenReturn(1, 0).thenThrow(new SQLException("conflict", "40001", 1213));
        service.saveQualification(staff, edit);
        for (int i = 0; i < 2; i++) {
            assertThrows(ConcurrentModificationException.class, () -> service.saveQualification(staff, edit));
        }
        verify(c).commit();
        verify(c, times(2)).rollback();
    }

    @Test void forecastWeekEndingOnTheExitDateIsPartial() throws SQLException {
        var attendance = mock(StudentAttendanceDao.class);
        var service = new StudentInfoService(db, info, attendance, grades, clock);
        LocalDate sunday = LocalDate.of(2026, 4, 12);
        var exiting = new Profile("1", "", "", null, null, null, "", null, null, null, null, null,
                sunday, "WITHDRAWN", true);
        when(db.getConnection()).thenReturn(c);
        when(info.profile(c, 1, 5)).thenReturn(exiting);
        service.dashboard(student);
        verify(attendance).plans(c, 1, 2026, LocalDate.of(2026, 4, 6), sunday.minusDays(1));
    }

    @Test void aprilFirstInJapanDefaultsToCurrentYearEvenWithAdvanceMembership() throws SQLException {
        when(db.getConnection()).thenReturn(c);
        when(info.profile(c, 1, 5)).thenReturn(profile);
        when(info.memberships(c, 1, LocalDate.now(clock))).thenReturn(List.of(term(2027), term(2026), term(2025)));
        var record = service.load(student, marks);
        assertEquals(2026, record.year());
        assertEquals(List.of(2026, 2025), record.years());
        assertEquals("在籍", record.status());
        verify(grades).grades(c, 1, 2026);
        verify(grades, never()).gradesForStaff(any(), anyLong(), anyInt());
        verify(c).commit();
    }

    @Test void privateZeroAndMissingScoresRemainDistinctForStaff() throws SQLException {
        when(db.getConnection()).thenReturn(c);
        when(info.profileForStaff(c, 1)).thenReturn(profile);
        when(grades.gradesForStaff(c, 1, 2026)).thenReturn(List.of(
                new GradeDto(1, 1, "英語", "REQUIRED", "PRIVATE", BigDecimal.ZERO, null, 1, 1, BigDecimal.ZERO, null),
                new GradeDto(2, 1, "英語", "REQUIRED", "MISSING", null, null, null, 0, null, null)));
        var filter = new StudentInfoFilter(null, "grades", 0, "all", null, "unpublished", 1);
        var rows = service.loadForStaff(staff, 1, filter).grades();
        assertEquals(2, rows.size());
        assertEquals(BigDecimal.ZERO, rows.getFirst().score());
        assertNull(rows.getLast().score());
        verify(grades, never()).grades(any(), anyLong(), anyInt());
    }

    @Test void homeroomScopeUsesSessionProfileAndAllowsSwitchToAll() throws SQLException {
        when(db.getConnection()).thenReturn(c);
        for (String scope : List.of("mine", "all")) {
            var filter = new StudentDirectoryFilter(null, 0, scope, "山田", "kana", 1);
            service.directory(staff, filter);
            verify(info).students(c, 2, 2026, LocalDate.now(clock), filter);
        }
        assertThrows(IllegalArgumentException.class, () -> new StudentDirectoryFilter(null, 3, "all", "", "kana", 1));
        assertThrows(IllegalArgumentException.class, () -> new StudentDirectoryFilter(null, 1, "all", "", "unknown", 1));
    }

    private Membership term(int year) {
        return new Membership(year, 1, LocalDate.of(year, 4, 1), LocalDate.of(year, 9, 30),
                "ENROLLED", "", "", 1, "", "", true, true);
    }
}
