package jp.m.multi.dto.timetable;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

public record TimetableDto(String tab, String scope, boolean staff, String viewer, LocalDate today,
        LocalDate date, LocalDate previous, LocalDate next, List<Day> days) {
    private static final DateTimeFormatter FULL_DATE = DateTimeFormatter.ofPattern("uuuu年M月d日（E）", Locale.JAPAN);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("uuuu年M月", Locale.JAPAN);

    public String getPeriodLabel() {
        return switch (tab) {
            case "year" -> date.minusMonths(3).getYear() + "年度";
            case "month" -> MONTH.format(date);
            case "week" -> days.getFirst().date().format(DateTimeFormatter.ofPattern("uuuu/M/d")) + " 〜 "
                    + days.getLast().date().format(DateTimeFormatter.ofPattern(
                            days.getFirst().date().getYear()==days.getLast().date().getYear() ? "M/d" : "uuuu/M/d"));
            default -> FULL_DATE.format(date);
        };
    }

    public record Appointment(LocalDate date,String time,String student,String company,String kind,String place,long application,
                              String startsAt,String endsAt) {
        public String getKindLabel() {
            return switch (kind) {
                case "CONSIDER" -> "受験検討";
                case "BRIEFING" -> "会社説明会";
                case "DOCUMENT" -> "書類選考";
                case "WEB_TEST" -> "WEBテスト";
                case "WRITTEN" -> "筆記試験";
                case "INTERVIEW_1","INTERVIEW_2","INTERVIEW_3","INTERVIEW_4" -> kind.substring(10)+"次面接";
                case "FINAL" -> "最終面接";
                default -> kind;
            };
        }
    }
    public record AgendaEntry(String startsAt, String endsAt, Lesson lesson, Appointment appointment) { }

    public record Day(LocalDate date, String kind, int term, String holiday, List<Item> items, List<Lesson> lessons, String notice, List<Appointment> appointments) {
        public List<AgendaEntry> agenda() {
            var classes = lessons.stream().map(l -> new AgendaEntry(l.startsAt(), l.endsAt(), l, null));
            var jobs = appointments.stream().map(a -> new AgendaEntry(a.startsAt(), a.endsAt(), null, a));
            return java.util.stream.Stream.concat(classes, jobs)
                    .sorted(java.util.Comparator.comparing(AgendaEntry::startsAt,
                            java.util.Comparator.nullsLast(String::compareTo))).toList();
        }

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
            String teacher, String room, String course, String className, boolean planned, String attendance) {
        public Period getAxis() { return new Period(period, startsAt, endsAt); }
    }

    public record Period(String name, String start, String end) { }
    public record Row(Period axis, List<List<Lesson>> cells) { }

    /** 同じ設定不足が複数日続く週も、該当日をまとめて日付順に示す。 */
    public Map<String, List<Day>> getDaysByNotice() {
        return days.stream().filter(day -> day.notice() != null && !day.notice().isBlank())
                .collect(Collectors.groupingBy(Day::notice, LinkedHashMap::new, Collectors.toList()));
    }

    /** 時限改定をまたぐ週は時間帯を分ける。同時限に複数の授業があっても捨てない。 */
    public List<Row> getRows() {
        return days.stream().flatMap(day -> day.lessons().stream()).map(Lesson::getAxis).distinct()
                .sorted(java.util.Comparator.comparing(Period::start, java.util.Comparator.nullsLast(String::compareTo)))
                .map(axis -> new Row(axis, days.stream().map(day -> day.lessons().stream()
                        .filter(lesson -> axis.equals(lesson.getAxis())).toList()).toList())).toList();
    }
}
