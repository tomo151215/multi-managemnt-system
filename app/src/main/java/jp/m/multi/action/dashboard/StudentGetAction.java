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

public class StudentGetAction extends Action {
    @Override
    public AccessLevel getAccessLevel() {
        return AccessLevel.STUDENT_ONLY;
    }

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        var context = AppContext.from(request.getServletContext());
        var actor = Web.getLoginUser(request);
        var dashboard = context.getStudentInfoService().dashboard(actor);
        var schedule = context.getTimetableService().load(actor, TimetableFilter.TODAY);
        request.setAttribute("record", dashboard.record());
        request.setAttribute("career", dashboard.career());
        request.setAttribute("jobs", context.getCareerService().dashboard(actor));
        request.setAttribute("schedule", schedule);
        request.setAttribute("agenda", schedule.days().getFirst().agenda());
        request.setAttribute("customPageHeading", true);
        PageView.render(request, response, "生徒ホーム", "home", "dashboard/student");
    }
}
