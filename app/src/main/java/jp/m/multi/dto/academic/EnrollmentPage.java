package jp.m.multi.dto.academic;

import java.time.LocalDate;
import java.util.List;

public record EnrollmentPage(Student student, List<Term> terms, Term term, List<Course> courses,
        Course course, String status, List<Subject> subjects, List<Subject> previous,
        String revision, String readOnlyReason) {
    public boolean isCorrection() {
        return term != null && term.courseId() != 0 && course != null
                && (term.courseId() != course.id() || !term.status().equals(status));
    }
    public record Student(long id, String number, String name, LocalDate exitOn, long version) { }
    public record Term(long id, int year, int number, LocalDate start, LocalDate end, long version,
            long courseId, String label, String status, long membershipVersion) { }
    public record Course(long id, String label, long version, long annualVersion,
            boolean enrollmentReady, boolean timetableReady, boolean homeroomReady) { }
    public record Subject(long id, String name, String requirement, boolean enrolled,
            long version, long enrollmentVersion, long planVersion) { }
}
