package jp.m.multi.dao.weather;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import javax.sql.DataSource;
import jp.m.multi.dto.weather.WeatherForecast.Day;
import jp.m.multi.util.FailureLog;

public final class JdbcWeatherCacheDao implements WeatherCacheDao {
    private static final Gson JSON = new GsonBuilder().serializeNulls().create();
    private final DataSource dataSource;

    public JdbcWeatherCacheDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public Entry read() throws SQLException {
        String sql = """
                SELECT forecasts, last_attempt_at, retry_at, fetched_at
                FROM miyazaki_weather_cache WHERE city_id = '450010'
                """;
        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement(sql);
             var result = statement.executeQuery()) {
            if (!result.next()) throw new SQLException("Missing Miyazaki weather cache row");
            String data = result.getString("forecasts");
            List<Day> days = readDays(data);
            return new Entry(days, result.getObject("last_attempt_at", LocalDateTime.class),
                    result.getObject("retry_at", LocalDateTime.class),
                    result.getObject("fetched_at", LocalDateTime.class));
        }
    }

    // DBのJSON型は配列内の必須値や日付の重複までは検査しない。
    // 壊れた予報だけを無視し、取得時刻は比較更新と同一枠の再試行制限に使う。
    static List<Day> readDays(String data) {
        if (data == null) return List.of();
        try {
            List<Day> days = List.of(JSON.fromJson(data, Day[].class));
            if (days.size() > 3 || days.stream().map(Day::date).distinct().count() != days.size()) {
                throw new IllegalArgumentException("Invalid forecast days");
            }
            return days;
        } catch (RuntimeException invalid) {
            System.getLogger(JdbcWeatherCacheDao.class.getName()).log(System.Logger.Level.WARNING,
                    "天気キャッシュの予報を読み取れません。{0}", FailureLog.summary(invalid));
            return List.of();
        }
    }

    @Override
    public boolean claim(Entry previous, List<Day> retained, LocalDateTime now, boolean retry) throws SQLException {
        // 読み込み後に他プロセスが更新していない場合だけ、通信前に試行と期限切れ削除を確定する。
        String sql = """
                UPDATE miyazaki_weather_cache
                SET last_attempt_at = ?, retry_at = ?, forecasts = ?, fetched_at = ?
                WHERE city_id = '450010' AND last_attempt_at <=> ? AND retry_at <=> ? AND fetched_at <=> ?
                """;
        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setObject(1, retry ? previous.attempt() : now);
            statement.setObject(2, retry ? now : null);
            statement.setString(3, retained.isEmpty() ? null : JSON.toJson(retained));
            statement.setObject(4, retained.isEmpty() ? null : previous.fetched());
            statement.setObject(5, previous.attempt());
            statement.setObject(6, previous.retry());
            statement.setObject(7, previous.fetched());
            return statement.executeUpdate() == 1;
        }
    }

    @Override
    public void save(List<Day> days, LocalDateTime attempt) throws SQLException {
        String sql = """
                UPDATE miyazaki_weather_cache SET forecasts = ?, fetched_at = CURRENT_TIMESTAMP(6)
                WHERE city_id = '450010' AND COALESCE(retry_at, last_attempt_at) = ?
                """;
        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setString(1, JSON.toJson(days));
            statement.setObject(2, attempt);
            statement.executeUpdate();
        }
    }
}
