package jp.m.multi.action.academic;

import static jp.m.multi.action.academic.StudentRecordPage.value;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ConcurrentModificationException;
import java.util.HashSet;
import java.util.NoSuchElementException;
import java.util.Set;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.util.Web;

public final class EnrollmentPostAction extends Action {
    static final String NOTICE = "savedEnrollment";
    private static final Set<String> FIELDS = Set.of("student", "term", "course", "status", "revision",
            "elective", "csrfToken", "confirmed");

    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        try {
            if (!FIELDS.containsAll(request.getParameterMap().keySet()) || !"yes".equals(value(request,"confirmed",""))) {
                throw new IllegalArgumentException("所属と履修内容を確認してください。");
            }
            long student = StudentRecordPage.studentId(request);
            long term = Long.parseLong(value(request, "term", ""));
            var electives = new HashSet<Long>();
            String[] ids = request.getParameterValues("elective");
            if (ids != null) for (String id : ids) {
                if (!electives.add(Long.valueOf(id))) throw new IllegalArgumentException("選択科目が重複しています。");
            }
            AppContext.from(request.getServletContext()).getEnrollmentService().save(Web.getLoginUser(request),
                    student, term, Long.parseLong(value(request, "course", "")), value(request, "status", ""),
                    value(request, "revision", ""), electives);
            request.getSession().setAttribute(NOTICE, student + "/" + term);
            Web.redirect(request, response, "/app/academic/enrollment?student=" + student + "&term=" + term);
        } catch (NumberFormatException e) {
            Web.error(request, response, 400, "生徒、学期、教育課程、科目を確認してください。");
        } catch (IllegalArgumentException e) {
            Web.error(request, response, 400, e.getMessage());
        } catch (ConcurrentModificationException e) {
            Web.error(request, response, 409, e.getMessage());
        } catch (NoSuchElementException e) {
            Web.error(request, response, 404, "指定された生徒は見つかりません。");
        } catch (SecurityException e) {
            Web.error(request, response, 403, "教職員のみ登録できます。");
        }
    }
}
