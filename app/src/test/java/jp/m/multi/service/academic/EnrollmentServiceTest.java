package jp.m.multi.service.academic;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import javax.sql.DataSource;
import jp.m.multi.dto.academic.EnrollmentPage;
import jp.m.multi.dto.academic.EnrollmentPage.Course;
import jp.m.multi.dto.academic.EnrollmentPage.Student;
import jp.m.multi.dto.academic.EnrollmentPage.Subject;
import jp.m.multi.dto.academic.EnrollmentPage.Term;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import org.junit.jupiter.api.Test;

class EnrollmentServiceTest {
    private final Subject hr = new Subject(1, "朝HR", "REQUIRED", true, 0, 0, 0);
    private final Subject required = new Subject(2, "必修", "REQUIRED", false, 0, 0, 0);
    private final Subject previous = new Subject(3, "選択A", "ELECTIVE", true, 0, 7, 0);
    private final Subject next = new Subject(4, "選択B", "ELECTIVE", false, 0, 0, 0);
    private final Subject missing = new Subject(0, "未設定", null, false, 0, 0, 0);
    private final List<Subject> subjects = List.of(hr,required,previous,next,missing);
    private final LocalDate start = LocalDate.of(2027,4,1);
    private final Student student = new Student(1, "1", "生徒", null, 0);
    private final Term first = new Term(1, 2027, 1, start, start.plusMonths(6).minusDays(1),
            0, 0, null, null, 0);

    @Test void onlyStaffCanSeeOrWriteMemberships() {
        var source = mock(DataSource.class);
        var service = new EnrollmentService(source, Clock.systemUTC());
        var actor = new LoginUserDto(1, 1, AccountType.STUDENT, "", "", 1, "");
        assertThrows(SecurityException.class, () -> service.load(actor, 1, 1, 0, ""));
        assertThrows(SecurityException.class, () -> service.save(actor, 1, 1, 1, "ENROLLED", "", Set.of()));
        verifyNoInteractions(source);
    }

    @Test void electiveReplacementKeepsRequiredAndIgnoresUnplanned() {
        assertEquals(List.of(required,previous,next), EnrollmentService.changes(subjects, "ENROLLED", Set.of(4L)));
        assertEquals(List.of(required,previous), EnrollmentService.changes(subjects, "ENROLLED", Set.of()));
        assertEquals(List.of(required), EnrollmentService.changes(subjects, "ENROLLED", Set.of(3L)));
    }

    @Test void messagesExplainConflictsWithoutRenderingDatabaseDetails() {
        var conflict = EnrollmentService.constraintMessage("週時間割で同じ生徒の時間帯が重複しています");
        assertTrue(conflict.contains("同じ時間帯"));
        var deadline = EnrollmentService.constraintMessage("選択履修の登録・変更・取消は学期開始前に限ります");
        assertTrue(deadline.contains("学期が始まった"));
        assertFalse(EnrollmentService.constraintMessage("SQL error student_id=123").contains("123"));
    }

    @Test void rejectsUnknownRequiredAndLeaveRequests() {
        for (long id : List.of(0L,1L,2L,5L)) {
            assertThrows(IllegalArgumentException.class, () -> EnrollmentService.changes(subjects,"ENROLLED",Set.of(id)));
        }
        assertTrue(EnrollmentService.changes(subjects,"LEAVE",Set.of()).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> EnrollmentService.changes(subjects,"LEAVE",Set.of(4L)));
    }

    @Test void termStartAndExitDateAreInclusive() {
        assertEquals("", EnrollmentService.readOnlyReason(student,List.of(first),first,start.minusDays(1)));
        assertFalse(EnrollmentService.readOnlyReason(student,List.of(first),first,start).isEmpty());
        var exited = new Student(1, "1", "生徒", start, 1);
        assertFalse(EnrollmentService.readOnlyReason(exited,List.of(first),first,start.minusDays(1)).isEmpty());
    }

    @Test void leaveCanBeCorrectedUntilTermStartsAndReturnCanBeScheduled() {
        var leave = new Term(1,2027,1,start,first.end(),0,1,"課程","LEAVE",0);
        var second = new Term(2,2027,2,start.plusMonths(6),start.plusYears(1).minusDays(1),0,0,null,null,0);
        assertEquals("", EnrollmentService.readOnlyReason(student,List.of(leave),leave,start.minusDays(1)));
        assertFalse(EnrollmentService.readOnlyReason(student,List.of(leave),leave,start).isEmpty());
        assertFalse(EnrollmentService.readOnlyReason(student,List.of(first),second,start).isEmpty());
        assertEquals("", EnrollmentService.readOnlyReason(student,List.of(leave,second),second,start));
    }

    @Test void correctionDropsOldElectivesEvenWhenNewCourseHasSameSubjectName() {
        var term = new Term(1,2027,1,start,first.end(),0,1,"旧課程","ENROLLED",2);
        var course = new Course(2,"新課程",0,0,true,true,true);
        var newChoice = new Subject(7,"選択A","ELECTIVE",false,0,0,0);
        var page = new EnrollmentPage(student,List.of(term),term,List.of(course),course,"ENROLLED",
                List.of(required,newChoice),List.of(hr,previous),"","");
        assertTrue(page.isCorrection());
        assertEquals(List.of(hr,previous,required), EnrollmentService.changes(page, Set.of()));
        assertEquals(List.of(hr,previous,required,newChoice), EnrollmentService.changes(page, Set.of(7L)));
        assertThrows(IllegalArgumentException.class, () -> EnrollmentService.changes(page, Set.of(3L)));
        var leave = new EnrollmentPage(student,List.of(term),term,List.of(course),course,"LEAVE",
                List.of(required,newChoice),List.of(hr,previous),"","");
        assertEquals(List.of(hr,previous), EnrollmentService.changes(leave, Set.of()));
    }
}
