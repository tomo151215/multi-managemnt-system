package jp.m.multi.dto.settings;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import jp.m.multi.dto.settings.SchoolSettings.Option;
import jp.m.multi.dto.settings.SchoolSettings.School;

/** 年度を越えて再利用する設定のみ。生徒・実績・確定状態は引き継がない。 */
public final class Setup {
    private Setup() { }

    public record Dates(int year, LocalDate first, LocalDate mid, LocalDate next, LocalDate last) { }
    public record Offering(long subject, String name, Boolean firstPlanned, Boolean secondPlanned,
                           String first, String second, long version) { }
    public record Program(long id, long course, String name, int grade, long version, List<Offering> offerings) { }
    public record Group(long id, int year, String name, long teacher, long version, List<Program> programs) { }
    public record Period(int number, String name, String start, String end, LocalDate date) { }
    public record Reference(School school, Dates dates, int latestYear, List<Option> staff, List<Option> departments,
                            List<Option> courses, List<Option> subjects, List<Group> groups,
                            List<Period> periods, List<Option> rooms) { }
    public record Page(Reference reference, String revision, Dates dates, List<Integer> years) { }
    public record Selection(long id, String name, long teacher, Set<Long> programs) { }
    public record Extra(String name, long teacher, int grade, long course, String newCourse, long department,
                        String newDepartment, long subject, String newSubject, String terms, String requirement) { }
    public record NewPeriod(int number, String name, String start, String end) { }
    public record Request(String revision, String name, String opens, String closes, Dates dates,
                          List<Selection> groups, Extra extra, List<NewPeriod> periods, String room) { }
    public record Term(long id, int year, int number) { }
    public record WeeklyChoice(long id, int number, String name) { }
    public record Progress(int year, int groups, int programs, int offerings, int members, int enrollments,
                           int staff, int students, int periods, int rooms, int layouts, int schedules,
                           List<WeeklyChoice> weeklyChoices) { }
}
