package jp.m.multi.service.weather;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import jp.m.multi.util.FailureLog;

public final class WeatherScheduler implements AutoCloseable {
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().daemon().name("miyazaki-weather").factory());

    public WeatherScheduler(WeatherService service, Clock clock) {
        Runnable task = () -> {
            try {
                service.forecast();
            } catch (SQLException | RuntimeException e) {
                System.getLogger(getClass().getName()).log(System.Logger.Level.WARNING,
                        "天気キャッシュ更新失敗 {0}", FailureLog.summary(e));
            }
        };
        LocalDateTime now = LocalDateTime.now(clock);
        Duration delay = Duration.between(now, WeatherService.slot(now).plusHours(6));
        worker.execute(task);
        worker.scheduleAtFixedRate(task, delay.toMillis() + 1, Duration.ofHours(6).toMillis(), TimeUnit.MILLISECONDS);
    }

    @Override
    public void close() {
        worker.shutdownNow();
        worker.close();
    }
}
