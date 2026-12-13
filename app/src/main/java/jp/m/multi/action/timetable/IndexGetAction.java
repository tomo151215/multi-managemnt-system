package jp.m.multi.action.timetable;

import java.io.IOException;
import java.sql.SQLException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.timetable.TimetableFilter;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public class IndexGetAction extends Action {
    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        try {
            TimetableFilter filter = TimetableFilter.parse(request.getParameterMap());
            var service = AppContext.from(request.getServletContext()).getTimetableService();
            request.setAttribute("schedule", service.load(Web.getLoginUser(request), filter));
            request.setAttribute("activeTab",filter.tab());
            if ("day".equals(filter.tab()) && PageView.isPartialRequest(request)
                    && "schedule-detail".equals(request.getHeader("HX-Target"))) {
                response.setHeader("Cache-Control","private, no-store");
                response.addHeader("Vary","HX-Target");
                Web.view(request,response,"timetable/day");
                return;
            }
            if (filter.tab().equals("month")) {
                request.setAttribute("calendarNotice",request.getSession().getAttribute("calendarNotice"));
                request.setAttribute("calendarError",request.getSession().getAttribute("calendarError"));
                request.getSession().removeAttribute("calendarNotice");
                request.getSession().removeAttribute("calendarError");
            }
        } catch (IllegalArgumentException e) {
            Web.error(request, response, 400, e.getMessage());
            return;
        } catch (SecurityException e) {
            Web.error(request, response, 403, e.getMessage());
            return;
        }
        request.setAttribute("customPageHeading", true);
        PageView.render(request, response, "時間割・年間日程", "timetable", "timetable/index");
    }
}
