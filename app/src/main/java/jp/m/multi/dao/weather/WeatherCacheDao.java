package jp.m.multi.dao.weather;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import jp.m.multi.dto.weather.WeatherForecast.Day;

public interface WeatherCacheDao {
    record Entry(List<Day> days, LocalDateTime attempt, LocalDateTime retry, LocalDateTime fetched) {
        public LocalDateTime latestAttempt() {
            return retry == null ? attempt : retry;
        }

        public boolean stale() {
            return days.isEmpty() || fetched == null || latestAttempt() == null || fetched.isBefore(latestAttempt());
        }
    }

    Entry read() throws SQLException;
    boolean claim(Entry previous, List<Day> retained, LocalDateTime now, boolean retry) throws SQLException;
    void save(List<Day> days, LocalDateTime attempt) throws SQLException;
}
