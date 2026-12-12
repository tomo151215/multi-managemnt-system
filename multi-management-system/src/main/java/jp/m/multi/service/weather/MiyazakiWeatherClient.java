package jp.m.multi.service.weather;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import jp.m.multi.dto.weather.WeatherForecast.Day;

/** 固定地点の予報から、ヘッダーに必要な日付・天気・気温だけを取り出す。 */
public final class MiyazakiWeatherClient implements WeatherService.ForecastSource {
    private static final URI ENDPOINT = URI.create("https://weather.tsukumijima.net/api/forecast/city/450010");
    private static final Gson JSON = new Gson();

    private record Payload(List<Forecast> forecasts) {}
    private record Forecast(String date, String telop, Temperature temperature) {}
    private record Temperature(Value max, Value min) {}
    private record Value(Integer celsius) {}

    @Override
    public List<Day> fetch() throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(ENDPOINT)
                .timeout(Duration.ofSeconds(6))
                .header("User-Agent", "Panopticon-Miyazaki/1.0")
                .header("Accept", "application/json")
                .build();
        try (var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build()) {
            var response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IOException("Weather API status " + response.statusCode());
            }
            return parse(response.body());
        }
    }

    static List<Day> parse(String body) throws IOException {
        try {
            Payload payload = JSON.fromJson(body, Payload.class);
            if (payload == null || payload.forecasts == null || payload.forecasts.size() != 3) {
                throw new IOException("Expected three forecast days");
            }
            List<Day> days = new ArrayList<>(3);
            for (Forecast item : payload.forecasts) {
                if (item == null || item.date == null) throw new IOException("Missing forecast date");
                Temperature t = item.temperature;
                Day day = new Day(item.date, item.telop,
                        t == null || t.max == null ? null : t.max.celsius,
                        t == null || t.min == null ? null : t.min.celsius);
                if (!days.isEmpty() && !LocalDate.parse(days.getLast().date()).plusDays(1).toString().equals(day.date())) {
                    throw new IOException("Unexpected forecast dates");
                }
                days.add(day);
            }
            return days;
        } catch (JsonParseException | DateTimeParseException | IllegalArgumentException e) {
            throw new IOException("Invalid weather response", e);
        }
    }
}
