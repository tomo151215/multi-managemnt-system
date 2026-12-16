package jp.m.multi.service.weather;

import java.io.IOException;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import jp.m.multi.dao.weather.WeatherCacheDao;
import jp.m.multi.dao.weather.WeatherCacheDao.Entry;
import jp.m.multi.dto.weather.WeatherForecast;
import jp.m.multi.dto.weather.WeatherForecast.Day;
import jp.m.multi.util.FailureLog;

public final class WeatherService {
    private static final System.Logger LOG = System.getLogger(WeatherService.class.getName());
    private final WeatherCacheDao cache;
    private final ForecastSource client;
    private final Clock clock;

    @FunctionalInterface
    public interface ForecastSource {
        List<Day> fetch() throws IOException, InterruptedException;
    }

    public WeatherService(WeatherCacheDao cache, ForecastSource client, Clock clock) {
        this.cache = cache;
        this.client = client;
        this.clock = clock;
    }

    static LocalDateTime slot(LocalDateTime now) {
        return now.truncatedTo(ChronoUnit.HOURS).minusHours(now.getHour() % 6);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.MICROS);
    }

    private static List<Day> visible(Entry entry, LocalDate today) {
        return entry.days().stream().filter(day -> {
            LocalDate date = LocalDate.parse(day.date());
            return !date.isBefore(today) && date.isBefore(today.plusDays(3));
        }).toList();
    }

    private static boolean complete(List<Day> days, LocalDate today) {
        if (days.size() != 3) return false;
        for (int i = 0; i < 3; i++) {
            Day day = days.get(i);
            if (!today.plusDays(i).toString().equals(day.date())
                    || day.high() == null || day.low() == null) return false;
        }
        return true;
    }

    // DBの比較更新で排他し、別の要求が通信中でも前回の予報と再読込時刻を返す。
    public WeatherForecast forecast() throws SQLException {
        LocalDateTime start = now();
        LocalDate today = start.toLocalDate();
        Entry entry = cache.read();
        boolean regular = entry.attempt() == null || entry.attempt().isBefore(slot(start));
        boolean owner = false;
        if (regular) {
            owner = update(entry, start, false);
            entry = cache.read();
        }

        // 別サーバーが通信中なら完了を待ち、異常終了時は猶予後に追加取得を許可する。
        boolean pending = entry.stale() && entry.latestAttempt() != null
                && entry.latestAttempt().plusSeconds(15).isAfter(now()) && !owner;
        if (!pending && entry.retry() == null && !complete(visible(entry, today), today)
                && slot(start).equals(slot(now())) && !Thread.currentThread().isInterrupted()) {
            owner = update(entry, now(), true);
            entry = cache.read();
            pending = !owner;
        }
        LocalDateTime end = now();
        long seconds = Math.max(1, Duration.between(end, slot(start).plusHours(6)).toSeconds());
        if (pending) seconds = Math.min(seconds, 5);
        return new WeatherForecast(visible(entry, end.toLocalDate()), entry.stale(), seconds);
    }

    private boolean update(Entry entry, LocalDateTime attempt, boolean retry) throws SQLException {
        LocalDate today = attempt.toLocalDate();
        List<Day> previous = visible(entry, today);
        if (!cache.claim(entry, previous, attempt, retry)) return false;
        try {
            List<Day> days = client.fetch();
            if (days.size() != 3 || !days.getFirst().date().equals(today.toString())) {
                throw new IOException("Unexpected weather forecast dates");
            }
            var byDate = previous.stream().collect(Collectors.toMap(Day::date, Function.identity()));
            var merged = days.stream().map(day -> day.fillMissingFrom(byDate.get(day.date()))).toList();
            if (slot(now()).equals(slot(attempt))) cache.save(merged, attempt);
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "宮崎市の前回予報を使用します。{0}", FailureLog.summary(e));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return true;
    }
}
