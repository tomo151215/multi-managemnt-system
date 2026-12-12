package jp.m.multi.dto.weather;

import java.time.LocalDate;
import java.util.List;

/** DB では days だけを JSON 保存する。API の日付は日本時間の ISO 日付。 */
public record WeatherForecast(List<Day> days, boolean stale, long refreshInSeconds) {
    public WeatherForecast {
        days = List.copyOf(days);
    }

    public record Day(String date, String telop, Integer high, Integer low) {
        public Day {
            LocalDate.parse(date);
            if (telop == null || telop.isBlank() || telop.length() > 64) {
                throw new IllegalArgumentException("Invalid weather description");
            }
        }

        public Day fillMissingFrom(Day previous) {
            if (previous == null || !previous.date.equals(date)) return this;
            return new Day(date, telop, high != null ? high : previous.high,
                    low != null ? low : previous.low);
        }
    }
}
