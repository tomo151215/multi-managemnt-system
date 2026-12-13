package jp.m.multi.action.academic;

import static jp.m.multi.action.academic.StudentRecordPage.value;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ConcurrentModificationException;
import java.util.NoSuchElementException;
import java.util.Set;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public final class EnrollmentGetAction extends Action {
    private static final Set<String> FIELDS = Set.of("student", "term", "course", "status");

    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        try {
            if (!FIELDS.containsAll(request.getParameterMap().keySet())) throw new IllegalArgumentException("指定できない表示条件です。");
            long student = StudentRecordPage.studentId(request);
            long term = Long.parseLong(value(request, "term", "0"));
            var service = AppContext.from(request.getServletContext()).getEnrollmentService();
            var page = service.load(Web.getLoginUser(request), student, term,
                    Long.parseLong(value(request, "course", "0")), value(request, "status", ""));
            request.setAttribute("enrollment", page);
            if ((student + "/" + term).equals(request.getSession().getAttribute(EnrollmentPostAction.NOTICE))) {
                request.getSession().removeAttribute(EnrollmentPostAction.NOTICE);
                request.setAttribute("enrollmentSaved", true);
            }
            response.setHeader("Cache-Control", "private, no-store");
            PageView.render(request, response, "所属・履修管理", "academic", "academic/enrollment");
        } catch (NumberFormatException e) {
            Web.error(request, response, 400, "生徒、学期、教育課程を確認してください。");
        } catch (IllegalArgumentException e) {
            Web.error(request, response, 400, e.getMessage());
        } catch (ConcurrentModificationException e) {
            Web.error(request, response, 409, e.getMessage());
        } catch (NoSuchElementException e) {
            Web.error(request, response, 404, "指定された生徒は見つかりません。");
        } catch (SecurityException e) {
            Web.error(request, response, 403, "教職員のみ閲覧できます。");
        }
    }
}
