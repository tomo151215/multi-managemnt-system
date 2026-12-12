package jp.m.multi.action.weather;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;

/** GET /app/weather/forecast。生徒・教職員共通、Action の既定のログイン必須を使用。 */
public final class ForecastGetAction extends Action {
    private static final Gson JSON = new GsonBuilder().serializeNulls().create();

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws IOException, SQLException {
        var service = AppContext.from(request.getServletContext()).getWeatherService();
        var forecast = service.forecast();
        response.setContentType("application/json;charset=UTF-8");
        JSON.toJson(forecast, response.getWriter());
    }
}
