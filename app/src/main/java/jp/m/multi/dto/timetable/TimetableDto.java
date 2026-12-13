package jp.m.multi.dto.timetable;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public record TimetableDto(String tab, String scope, boolean staff, String viewer, LocalDate today,
        LocalDate date, LocalDate previous, LocalDate next, List<Day> days) {
    private static final DateTimeFormatter FULL_DATE = DateTimeFormatter.ofPattern("uuuu年M月d日（E）", Locale.JAPAN);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("uuuu年M月", Locale.JAPAN);

    public String getPeriodLabel() {
        return switch (tab) {
            case "year" -> date.minusMonths(3).getYear() + "年度";
            case "month" -> MONTH.format(date);
            case "week" -> days.getFirst().getDateLabel() + " 〜 " + days.getLast().getDateLabel();
            default -> FULL_DATE.format(date);
        };
    }

    public record Appointment(LocalDate date,String time,String student,String company,String kind,String place,long application) { }
    public record Day(LocalDate date, String kind, int term, List<Item> items, List<Lesson> lessons, String notice, List<Appointment> appointments) {
        public String getDateLabel() { return FULL_DATE.format(date); }
        public int getSchoolYear() { return date.minusMonths(3).getYear(); }
        public String getWeekday() { return date.getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, Locale.JAPAN); }
        public String getTermLabel() { return term == 1 ? "前期" : term == 2 ? "後期" : "学期外・未設定"; }
        public String getKindLabel() {
            return switch (kind) {
                case "OPEN" -> "開校";
                case "HOLIDAY" -> "休日";
                case "CLOSED" -> "休校";
                case "VACATION" -> "長期休暇";
                default -> "日程未設定";
            };
        }
    }

    public record Item(long id, long version, String kind, String name) { }
    public record Lesson(String period, String startsAt, String endsAt, String kind, String name,
            String teacher, String room, String course, String className, boolean planned) { }
}
