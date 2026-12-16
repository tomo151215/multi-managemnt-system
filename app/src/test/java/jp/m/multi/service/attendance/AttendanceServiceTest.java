package jp.m.multi.service.attendance;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.Map;
import jp.m.multi.dto.attendance.AttendancePage.*;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import org.junit.jupiter.api.Test;

/** 要件 2.1、2.3、4.4、6.2–6.3、12.3 */
class AttendanceServiceTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 9);
    private static final Student A = new Student(1, "a", "甲");
    private static final Student B = new Student(2, "b", "乙");
    private static final List<Period> PERIODS = List.of(new Period(1, "1限"), new Period(2, "2限"));

    @Test void noticeSearchMatchesNameAndNumberAndChecksRequestBounds() {
        var student = new Student(1, "2026-001", "田中 太郎");
        assertTrue(AttendanceService.matchesStudent(student, "田中　太郎"));
        assertTrue(AttendanceService.matchesStudent(student, "2026-00"));
        assertFalse(AttendanceService.matchesStudent(student, "2026-002"));
        assertThrows(IllegalArgumentException.class,
                () -> new NoticeChange(LocalDate.MAX, 1, -1, "ABSENT", Map.of(), false));
        assertThrows(IllegalArgumentException.class, () -> new NoticeChange(DAY, 0, -1, "ABSENT", Map.of(), false));
        assertThrows(IllegalArgumentException.class, () -> new NoticeChange(DAY, 1, -1, "", Map.of(), true));
    }

    @Test
    void savedThenNoticeThenLastCompletedThenBlank() {
        assertEquals("EARLY", new Pupil(A,1,1,"EARLY","LATE","ABSENT").getCode());
        assertEquals("LATE", new Pupil(A,1,1,null,"LATE","ABSENT").getCode());
        assertEquals("PRESENT", new Pupil(A,1,1,null,null,"LATE").getCode());
        assertEquals("ABSENT", new Pupil(A,1,1,null,null,"EARLY").getCode());
        assertEquals("EXCUSED", new Pupil(A,1,1,null,null,"EXCUSED").getCode());
        assertEquals("", new Pupil(B,0,0,null,null,null).getCode());
    }

    @Test
    void studentCannotOpenOrSaveStaffAttendance() {
        var student = new LoginUserDto(1, 2, AccountType.STUDENT, "", "", 1, "");
        var service = new AttendanceService(null, Clock.systemUTC());
        assertThrows(SecurityException.class, () -> service.load(student, null));
        assertThrows(SecurityException.class, () -> service.confirm(student, null));
        assertThrows(SecurityException.class, () -> service.replaceNotice(student, null));
    }

    @Test
    void noticeScopeIsExclusiveAndPeriodsMustExist() {
        var both = new NoticeChange(DAY, 1, -1, "ABSENT", Map.of(1L, "LATE"), false);
        var empty = new NoticeChange(DAY, 1, -1, "", Map.of(), false);
        var invalid = new NoticeChange(DAY, 1, -1, "", Map.of(3L, "EARLY"), false);
        var present = new NoticeChange(DAY, 1, -1, "PRESENT", Map.of(), false);
        for (var bad : List.of(both, empty, invalid, present)) {
            assertThrows(IllegalArgumentException.class, () -> AttendanceService.validateNotice(bad, PERIODS));
        }
        AttendanceService.validateNotice(new NoticeChange(DAY,1,-1,"EXCUSED",Map.of(),false), PERIODS);
        AttendanceService.validateNotice(new NoticeChange(DAY,1,-1,"",Map.of(1L,"LATE",2L,"EARLY"),false), PERIODS);
    }

    @Test
    void laterEventPeriodRequiresAdditionalUnseatedStudentsAndCopiesFirstMarksOnly() {
        var entries = List.of(entry(11, true, false, A), entry(12, false, false, A, B));
        var first = Map.of(1L, "EXCUSED");
        var versions = Map.of(11L, 0L, 12L, 0L);
        var missing = new Submission(DAY, 11, true, false, versions, Map.of(11L, first));
        assertThrows(IllegalArgumentException.class, () -> AttendanceService.confirmations(entries, missing));
        var form = new Submission(DAY, 11, true, false, versions, Map.of(11L, first, 12L, Map.of(2L, "EARLY")));
        var saved = AttendanceService.confirmations(entries, form);
        assertEquals(List.of(new Mark(1, "EXCUSED"), new Mark(2, "EARLY")), saved.getLast().marks());
    }

    @Test
    void parallelFirstPeriodClassesContributeToLaterMarksWithoutAllowingOverrides() {
        var entries = List.of(entry(11, true, false, A), entry(13, true, false, B),
                entry(12, false, false, A, B));
        var versions = Map.of(11L, 0L, 13L, 0L, 12L, 0L);
        var a = Map.of(1L, "LATE");
        var b = Map.of(2L, "EXCUSED");
        var submitted = new Submission(DAY, 13, true, false, versions, Map.of(11L, a, 13L, b));
        assertEquals(List.of(new Mark(1, "LATE"), new Mark(2, "EXCUSED")),
                AttendanceService.confirmations(entries, submitted).getLast().marks());
        var invalid = new Submission(DAY, 13, true, false, versions, Map.of(11L, a, 13L, b, 12L, a));
        assertThrows(IllegalArgumentException.class, () -> AttendanceService.confirmations(entries, invalid));
    }

    @Test
    void eventRequiresConfirmationOfEverySavedPeriodAndAnExactVersionMatch() {
        var entries = List.of(entry(11, true, false, A), entry(12, false, true, A));
        var versions = Map.of(11L, 0L, 12L, 0L);
        var marks = Map.of(11L, Map.of(1L, "PRESENT"));
        for (var invalid : List.of(
                new Submission(DAY, 11, true, false, versions, marks),
                new Submission(DAY, 11, true, true, Map.of(11L, 0L), marks),
                new Submission(DAY, 11, true, true, Map.of(11L, 0L, 13L, 0L), marks))) {
            assertThrows(IllegalArgumentException.class, () -> AttendanceService.confirmations(entries, invalid));
        }
        var stale = new Submission(DAY, 11, true, true, Map.of(11L, 0L, 12L, 1L), marks);
        assertThrows(ConcurrentModificationException.class, () -> AttendanceService.confirmations(entries, stale));
        var valid = new Submission(DAY, 11, true, true, versions, marks);
        assertEquals(2, AttendanceService.confirmations(entries, valid).size());
    }

    @Test
    void noSilentOverwriteOrPartialSave() {
        var entries = List.of(entry(11, true, true, A));
        var versions = Map.of(11L, 0L);
        var marks = Map.of(11L, Map.of(1L, "PRESENT"));
        for (var invalid : List.of(
                new Submission(DAY, 11, false, false, versions, marks),
                new Submission(DAY, 11, false, true, Map.of(11L, -1L), marks),
                new Submission(DAY, 11, false, true, versions, Map.of(11L, Map.of(1L, ""))),
                new Submission(DAY, 11, false, true, versions, Map.of(11L, Map.of(1L, "PRESENT", 2L, "EARLY"))))) {
            assertThrows(IllegalArgumentException.class, () -> AttendanceService.confirmations(entries, invalid));
        }
        var stale = new Submission(DAY, 11, false, false, Map.of(11L, 1L), marks);
        assertThrows(ConcurrentModificationException.class, () -> AttendanceService.confirmations(entries, stale));
        var valid = new Submission(DAY, 11, false, true, versions, marks);
        assertEquals(1, AttendanceService.confirmations(entries, valid).size());
        assertThrows(IllegalArgumentException.class,
                () -> AttendanceService.confirmations(List.of(entry(11, false, false, A)), valid));
    }

    private Entry entry(long id, boolean started, boolean saved, Student... students) {
        var lesson = new Lesson(id, 0, 2, "", id == 12 ? "10:00:00" : "09:00:00", "", "", "", 1, "", "", "", 1, 99,
                students.length, saved ? students.length : 0, saved, saved);
        var people = List.of(students).stream().map(s -> new Pupil(s,0,0,null,null,null)).toList();
        return new Entry(lesson, people, List.of(), people, started);
    }
}
