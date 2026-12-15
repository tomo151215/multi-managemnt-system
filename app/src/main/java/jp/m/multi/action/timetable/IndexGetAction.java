package jp.m.multi.action.timetable;

import java.io.IOException;
import java.sql.SQLException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.timetable.TimetableDto;
import jp.m.multi.dto.timetable.TimetableFilter;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public class IndexGetAction extends Action {
    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        TimetableDto schedule;
        try {
            TimetableFilter filter = TimetableFilter.parse(request.getParameterMap());
            var service = AppContext.from(request.getServletContext()).getTimetableService();
            schedule = service.load(Web.getLoginUser(request), filter);
        } catch (IllegalArgumentException e) {
            Web.error(request, response, 400, e.getMessage());
            return;
        } catch (SecurityException e) {
            Web.error(request, response, 403, e.getMessage());
            return;
        }
        request.setAttribute("schedule", schedule);
        request.setAttribute("activeTab", schedule.tab());
        response.addHeader("Vary", "HX-Target");
        String view = schedule.staff() ? "timetable/index" : "timetable/student";
        if (PageView.isPartialRequest(request)) {
            String target = request.getHeader("HX-Target");
            boolean dayDetail = "schedule-detail".equals(target) && "day".equals(schedule.tab());
            if (dayDetail || (!schedule.staff() && "student-schedule".equals(target))) {
                response.setHeader("Cache-Control", "private, no-store");
                response.addHeader("Vary", "HX-Request, HX-History-Restore-Request");
                Web.view(request, response, dayDetail ? "timetable/day" : view);
                return;
            }
        }
        if (schedule.staff() && "month".equals(schedule.tab())) {
            var session = request.getSession();
            request.setAttribute("calendarNotice", session.getAttribute("calendarNotice"));
            request.setAttribute("calendarError", session.getAttribute("calendarError"));
            session.removeAttribute("calendarNotice");
            session.removeAttribute("calendarError");
        }
        request.setAttribute("customPageHeading", true);
        PageView.render(request, response, "時間割・年間日程", "timetable", view);
    }
}
