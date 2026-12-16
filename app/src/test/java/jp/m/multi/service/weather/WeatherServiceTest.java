package jp.m.multi.service.weather;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import jp.m.multi.dao.weather.WeatherCacheDao;
import jp.m.multi.dao.weather.WeatherCacheDao.Entry;
import jp.m.multi.dto.weather.WeatherForecast.Day;
import org.junit.jupiter.api.Test;

class WeatherServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-11T15:00:00Z"), ZoneId.of("Asia/Tokyo"));
    private static final LocalDateTime NOW = LocalDateTime.now(CLOCK);
    private static final List<Day> DAYS = List.of(
            new Day("2026-12-12", "晴", 16, 5),
            new Day("2026-12-13", "曇", 15, 3),
            new Day("2026-12-14", "晴", 17, 0));
    private static final List<Day> MISSING = List.of(
            new Day("2026-12-12", "雨", null, null), DAYS.get(1), DAYS.get(2));
    private static final List<Day> OLD = List.of(
            new Day("2026-12-11", "雪", 5, -1), DAYS.get(0), DAYS.get(1));
    private final Cache cache = new Cache();
    private int calls;

    @Test
    void midnightPrunesYesterdayAndFillsByDateBeforeCheckingCompleteness() throws SQLException {
        cache.entry = new Entry(OLD, NOW.minusHours(6), NOW.minusHours(5), NOW.minusHours(4));
        var service = new WeatherService(cache, () -> {
            calls++;
            assertEquals(DAYS.subList(0, 2), cache.entry.days());
            return MISSING;
        }, CLOCK);
        var result = service.forecast();
        assertEquals(new Day("2026-12-12", "雨", 16, 5), result.days().getFirst());
        assertEquals(0, result.days().getLast().low());
        assertEquals(21600, result.refreshInSeconds());
        assertEquals(result, service.forecast());
        assertEquals(1, calls);
    }

    @Test
    void incompleteCacheRetriesEvenWithinSlot() throws SQLException {
        cache.entry = new Entry(DAYS.subList(0, 2), NOW, null, NOW);
        var service = new WeatherService(cache, () -> { calls++; return DAYS; }, CLOCK);
        assertEquals(DAYS, service.forecast().days());
        assertEquals(DAYS, service.forecast().days());
        assertEquals(1, calls);
        assertNotNull(cache.entry.retry());
    }

    @Test
    void permanentMissingTemperatureIsRetriedOnlyOnceAcrossUsersAndRestarts() throws SQLException {
        WeatherService.ForecastSource source = () -> { calls++; return MISSING; };
        for (int i = 0; i < 3; i++) {
            assertEquals(MISSING, new WeatherService(cache, source, CLOCK).forecast().days());
        }
        assertEquals(2, calls);
    }

    @Test
    void unavailableApiStillClearsObsoleteDays() throws SQLException {
        cache.entry = new Entry(OLD, NOW.minusHours(6), null, NOW.minusHours(6));
        var service = new WeatherService(cache, () -> { calls++; throw new IOException("offline"); }, CLOCK);
        assertTrue(service.forecast().stale());
        assertEquals(DAYS.subList(0, 2), service.forecast().days());
        assertEquals(DAYS.subList(0, 2), cache.entry.days());
        assertEquals(2, calls);
    }

    @Test
    void expiredCacheEmptiedAndOutdatedResponseRejected() throws SQLException {
        cache.entry = new Entry(OLD, NOW.minusDays(4), null, NOW.minusDays(4));
        var later = Clock.offset(CLOCK, java.time.Duration.ofDays(4));
        var service = new WeatherService(cache, () -> OLD, later);
        assertTrue(service.forecast().days().isEmpty());
        assertTrue(cache.entry.days().isEmpty());
        assertNull(cache.entry.fetched());
    }

    @Test
    void completeForecastWaitsUntilNextFixedSlot() throws SQLException {
        var service = new WeatherService(cache, () -> { calls++; return DAYS; }, CLOCK);
        service.forecast();
        for (int hour : new int[]{6, 12, 18}) {
            var boundary = Clock.offset(CLOCK, java.time.Duration.ofHours(hour));
            var before = Clock.offset(boundary, java.time.Duration.ofSeconds(-1));
            assertEquals(1, new WeatherService(cache, () -> fail("too early"), before).forecast().refreshInSeconds());
            new WeatherService(cache, () -> { calls++; return DAYS; }, boundary).forecast();
        }
        assertEquals(4, calls);
    }

    @Test
    void concurrentReadersGetCachedDaysWhileTheScheduledCallIsWaiting() throws Exception {
        cache.entry = new Entry(OLD, NOW.minusHours(6), null, NOW.minusHours(6));
        var fetching = new CountDownLatch(1);
        var resume = new CountDownLatch(1);
        var service = new WeatherService(cache, () -> {
            fetching.countDown();
            resume.await();
            return DAYS;
        }, CLOCK);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var refresh = executor.submit(service::forecast);
            try {
                assertTrue(fetching.await(5,TimeUnit.SECONDS));
                var pending = executor.submit(service::forecast).get(5,TimeUnit.SECONDS);
                assertEquals(DAYS.subList(0,2),pending.days());
                assertTrue(pending.stale());
                assertEquals(5,pending.refreshInSeconds());
            } finally {
                resume.countDown();
            }
            assertEquals(DAYS,refresh.get(5,TimeUnit.SECONDS).days());
        }
    }

    @Test
    void concurrentClaimDoesNotCallExternalApi() throws SQLException {
        cache.otherServer = true;
        var result = new WeatherService(cache, () -> fail("already claimed"), CLOCK).forecast();
        assertEquals(5, result.refreshInSeconds());
    }

    private static final class Cache implements WeatherCacheDao {
        Entry entry = new Entry(List.of(), null, null, null);
        boolean otherServer;

        public Entry read() { return entry; }

        public boolean claim(Entry previous, List<Day> retained, LocalDateTime now, boolean retry) {
            entry = new Entry(retained, retry ? previous.attempt() : now, retry ? now : null,
                    retained.isEmpty() ? null : previous.fetched());
            return !otherServer;
        }

        public void save(List<Day> days, LocalDateTime attempt) {
            entry = new Entry(days, entry.attempt(), entry.retry(), attempt);
        }
    }
}
