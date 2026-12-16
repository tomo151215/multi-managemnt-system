package jp.m.multi.dao.weather;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import jp.m.multi.dto.weather.WeatherForecast.Day;
import org.junit.jupiter.api.Test;

class JdbcWeatherCacheDaoTest {
    @Test void malformedAndDuplicateCachedDaysDoNotPreventRefetching() {
        String day = "{\"date\":\"2026-12-31\",\"telop\":\"晴\"}";
        assertEquals(List.of(new Day("2026-12-31","晴",null,null)),
                JdbcWeatherCacheDao.readDays("[" + day + "]"));
        for (String data : List.of("[{}]", "[null]", "[]", "[1]", "[" + day + "," + day + "]")) {
            assertTrue(JdbcWeatherCacheDao.readDays(data).isEmpty());
        }
    }
}
