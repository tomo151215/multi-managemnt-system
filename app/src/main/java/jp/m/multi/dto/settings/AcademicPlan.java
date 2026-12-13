package jp.m.multi.dto.settings;

import java.time.LocalDate;
import java.util.List;
import jp.m.multi.dto.settings.SchoolSettings.Option;

public record AcademicPlan(int year, LocalDate today, List<Integer> years, List<Term> terms, List<Course> courses,
        List<Option> choices, List<Option> classes, Course selected, List<Offering> offerings, List<Period> periods) {
    public record Term(long id, int number, LocalDate start, LocalDate end, long version) {}
    public record Course(long id, long courseId, int grade, long classId, String label, long version) {}
    public record Offering(long subject, String name, boolean hr, String first, String second, long version) {}
    public record Period(long id, int number, LocalDate start, String name, String from, String until, long version) {}
}
