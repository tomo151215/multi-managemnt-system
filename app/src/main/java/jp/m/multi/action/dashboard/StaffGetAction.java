package jp.m.multi.action.dashboard;

import java.io.IOException;
import java.sql.SQLException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.Action;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.timetable.TimetableFilter;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public class StaffGetAction extends Action {
    @Override
    public AccessLevel getAccessLevel() {
        return AccessLevel.STAFF_ONLY;
    }

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        var service = AppContext.from(request.getServletContext()).getTimetableService();
        request.setAttribute("schedule", service.load(Web.getLoginUser(request), TimetableFilter.TODAY));
        request.setAttribute("customPageHeading", true);
        PageView.render(request, response, "教職員ホーム", "home", "dashboard/staff");
    }
}
