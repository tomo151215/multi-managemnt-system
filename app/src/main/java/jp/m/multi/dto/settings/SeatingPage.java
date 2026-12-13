package jp.m.multi.dto.settings;

import java.time.LocalDate;
import java.util.List;

public record SeatingPage(int year, List<Integer> years, List<Option> rooms, List<Scope> scopes,
        List<Plan> plans, Plan plan, List<Layout> layouts, Layout layout, LocalDate date,
        LocalDate tomorrow, LocalDate until, List<Option> students, List<Seat> seats, List<History> history) {
    public record Option(long id, String label) { }
    public record Scope(String key, String label, long classId, Long curriculum, Long offering,
            LocalDate start, LocalDate end) { }
    public record Plan(long id, String label, long room, long version, LocalDate start, LocalDate end) { }
    public record Layout(long id, LocalDate start, int rows, int cols) { }
    public record Seat(int row, int col, boolean usable, Long student, String name) { }
    public record History(long id, int row, int col, long student, String name,
            LocalDate start, LocalDate end, long version) { }
}
