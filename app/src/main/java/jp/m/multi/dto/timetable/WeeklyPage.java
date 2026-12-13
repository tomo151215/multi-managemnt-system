package jp.m.multi.dto.timetable;

import java.time.LocalDate;
import java.util.List;
import jp.m.multi.dto.settings.SchoolSettings.Option;

public record WeeklyPage(LocalDate tomorrow, List<Term> terms, Term term, List<Template> templates,
        Template selected, List<Slot> slots, List<Option> periods, List<Option> subjects,
        List<Option> staff, List<Option> rooms, List<Option> layouts, List<Week> weeks) {
    public record Term(long id, String name, LocalDate start, LocalDate end, long version, boolean ready) {}
    public record Template(long id, LocalDate start, LocalDate end) {}
    public record Slot(long id, String day, String period, String subject, String teacher, String room, String layout,
                       int dayNo, long periodId, long offeringId, long staffId, long roomId, long layoutId) {}
    public record Week(LocalDate monday, Boolean teaching) {}
    public record Edit(long term, long template, long version, String operation, LocalDate start,
                       LocalDate end, int day, long period, long offering, long staff, long room,
                       Long layout, long remove, List<LocalDate> holidays) {}
    public record Review(Edit edit, LocalDate start, LocalDate end, String description, int oldLessons,
                         int oldPeople, int newLessons, int newPeople, String revision) {}
}
