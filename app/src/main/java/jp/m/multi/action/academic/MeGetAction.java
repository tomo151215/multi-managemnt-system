package jp.m.multi.action.academic;

import java.io.IOException;
import java.sql.SQLException;
import java.time.format.DateTimeParseException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.Action;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.academic.StudentInfoFilter;
import jp.m.multi.util.Web;

public class MeGetAction extends Action {
    @Override
    public AccessLevel getAccessLevel() {
        return AccessLevel.STUDENT_ONLY;
    }

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        try {
            if (!StudentRecordPage.PARAMETERS.containsAll(request.getParameterMap().keySet())) {
                throw new IllegalArgumentException("指定できない表示条件です。");
            }
            StudentInfoFilter filter = StudentRecordPage.filters(request);
            var service = AppContext.from(request.getServletContext()).getStudentInfoService();
            request.setAttribute("record", service.load(Web.getLoginUser(request), filter, StudentRecordPage.includeActivity(request)));
            request.setAttribute("filters", filter);
        } catch (NumberFormatException | DateTimeParseException e) {
            Web.error(request, response, 400, "年度・学期・日付・ページの指定を確認してください。");
            return;
        } catch (IllegalArgumentException e) {
            Web.error(request, response, 400, e.getMessage());
            return;
        } catch (SecurityException e) {
            Web.error(request, response, 403, "本人の生徒情報だけを閲覧できます。");
            return;
        }
        StudentRecordPage.render(request, response, "生徒情報");
    }
}
