package jp.m.multi.dto.timetable;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.Set;

/** 表示条件に生徒ID・教職員IDを持たせず、閲覧者は必ずセッションから決める。 */
public record TimetableFilter(String tab, LocalDate date, String scope) {
    public static final LocalDate FIRST_DAY = LocalDate.of(1000, 4, 1);
    public static final LocalDate LAST_DAY = LocalDate.of(9999, 3, 31);
    public static final TimetableFilter TODAY = new TimetableFilter("day", null, "mine");

    public TimetableFilter {
        if (!Set.of("day", "week", "month", "year").contains(tab) || !Set.of("mine", "all").contains(scope)) {
            throw new IllegalArgumentException("時間割の表示期間と対象を確認してください。");
        }
        if (date != null && (date.isBefore(FIRST_DAY) || date.isAfter(LAST_DAY))) {
            throw new IllegalArgumentException("学校年度の範囲内で日付を指定してください。");
        }
    }

    public static TimetableFilter parse(Map<String, String[]> parameters) {
        if (!Set.of("tab", "date", "scope").containsAll(parameters.keySet())
                || parameters.values().stream().anyMatch(values -> values.length != 1)) {
            throw new IllegalArgumentException("時間割の表示条件が正しくありません。");
        }
        try {
            return new TimetableFilter(parameters.getOrDefault("tab", new String[]{"day"})[0],
                    parameters.containsKey("date") ? LocalDate.parse(parameters.get("date")[0]) : null,
                    parameters.getOrDefault("scope", new String[]{"mine"})[0]);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("日付は年・月・日を確認して指定してください。");
        }
    }
}
