package jp.m.multi.action.weather;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.util.Web;

/** GET /app/weather/forecast。生徒・教職員共通、Action の既定のログイン必須を使用。 */
public final class ForecastGetAction extends Action {
    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws IOException, SQLException, ServletException {
        var service = AppContext.from(request.getServletContext()).getWeatherService();
        request.setAttribute("forecast", service.forecast());
        response.setHeader("Cache-Control", "private, no-store");
        Web.view(request, response, "shared/forecast");
    }
}
