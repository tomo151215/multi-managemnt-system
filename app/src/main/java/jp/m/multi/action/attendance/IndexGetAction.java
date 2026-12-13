package jp.m.multi.action.attendance;

import java.io.IOException;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.util.HashMap;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.Action;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.attendance.AttendancePage.Pupil;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public class IndexGetAction extends Action {
    @Override
    public AccessLevel getAccessLevel() {
        return AccessLevel.STAFF_ONLY;
    }

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        try {
            var service = AppContext.from(request.getServletContext()).getAttendanceService();
            var filter = new AttendanceInput(request.getParameterMap()).filter(service.today());
            var page = service.load(Web.getLoginUser(request), filter);
            request.setAttribute("attendance", page);
            if (filter.batch()) {
                var initialPeople = new HashMap<Long, Pupil>();
                var starts = page.entries().getFirst().lesson().starts();
                for (var entry : page.entries()) {
                    if (!starts.equals(entry.lesson().starts())) break;
                    for (var person : entry.people()) {
                        initialPeople.put(person.student().id(), person);
                    }
                }
                request.setAttribute("initialPeople", initialPeople);
            }
            request.setAttribute("message", request.getSession().getAttribute("attendanceMessage"));
            request.getSession().removeAttribute("attendanceMessage");
        } catch (NumberFormatException | DateTimeException e) {
            Web.error(request, response, 400, "日付と対象を確認してください。");
            return;
        } catch (IllegalArgumentException e) {
            Web.error(request, response, 400, e.getMessage());
            return;
        }
        PageView.render(request, response, "出欠管理", "attendance", "attendance/index");
    }
}
