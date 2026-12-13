package jp.m.multi.action.academic;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Set;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.util.Web;

public final class StudentPhotoGetAction extends Action {
    @Override
    public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response) throws IOException, SQLException {
        if (!request.getParameterMap().keySet().equals(Set.of("student"))) {
            response.sendError(400);
            return;
        }
        try {
            long id = StudentRecordPage.studentId(request);
            var context = request.getServletContext();
            String key = AppContext.from(context).getStudentInfoService().photoKeyForStaff(Web.getLoginUser(request), id);
            MePhotoGetAction.writePhoto(context, response, id, key);
        } catch (IllegalArgumentException e) {
            response.sendError(400);
        } catch (SecurityException e) {
            response.sendError(403);
        }
    }
}
