package jp.m.multi.service.weather;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.util.List;
import jp.m.multi.dto.weather.WeatherForecast.Day;
import org.junit.jupiter.api.Test;

class MiyazakiWeatherClientTest {
    private static final String RESPONSE = """
            {"forecasts":[
                {"date":"2026-12-31","telop":"曇のち晴","temperature":{"max":{"celsius":"12"},"min":{"celsius":null}}},
                {"date":"2027-01-01","telop":"晴","temperature":{"max":{"celsius":"9"},"min":{"celsius":"-2"}}},
                {"date":"2027-01-02","telop":"曇","temperature":null}
            ]}
            """;

    @Test
    void readsOnlyDisplayFieldsAndPreservesNullTemperatures() throws IOException {
        assertEquals(List.of(
                new Day("2026-12-31", "曇のち晴", 12, null),
                new Day("2027-01-01", "晴", 9, -2),
                new Day("2027-01-02", "曇", null, null)), MiyazakiWeatherClient.parse(RESPONSE));
    }

    @Test
    void rejectsInvalidAndIncompleteResponsesBeforeSaving() {
        for (String malformed : List.of("not-json", "{}", RESPONSE.replace("2027-01-02", "2027-01-03"),
                RESPONSE.replace("2026-12-31", "2026-12-32"), RESPONSE.replace("曇のち晴", ""),
                RESPONSE.replace("-2", "invalid"))) {
            assertThrows(IOException.class, () -> MiyazakiWeatherClient.parse(malformed));
        }
    }
}
