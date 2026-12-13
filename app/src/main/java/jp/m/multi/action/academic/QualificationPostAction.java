package jp.m.multi.action.academic;

import static jp.m.multi.action.academic.StudentRecordPage.value;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ConcurrentModificationException;
import java.util.Set;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.academic.QualificationEdit;
import jp.m.multi.util.Web;

public final class QualificationPostAction extends Action {
    static final String NOTICE = "savedQualification";
    private static final Set<String> FIELDS = Set.of("csrfToken", "student", "qualification", "attempt", "id",
            "section", "version", "exam", "result", "checked", "acquired", "expiry", "expires", "remarks");

    @Override
    public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        try {
            if (!FIELDS.containsAll(request.getParameterMap().keySet())) {
                throw new IllegalArgumentException("受験記録の入力欄を確認してください。");
            }
            String section = value(request, "section", "");
            if (!section.isEmpty() && !"qualifications".equals(section)) {
                throw new IllegalArgumentException("一覧の種類を確認してください。");
            }
            String id = value(request, "id", null);
            String version = value(request, "version", null);
            String original = value(request, "checked", "0");
            if (!original.equals("0") && !original.equals("1")) {
                throw new IllegalArgumentException("現物確認の指定を確認してください。");
            }
            var edit = new QualificationEdit(StudentRecordPage.studentId(request),
                    Long.parseLong(value(request, "qualification", "0")), Long.parseLong(value(request, "attempt", "0")),
                    id == null ? null : Long.valueOf(id), version == null ? null : Long.valueOf(version),
                    date(request, "exam"), value(request, "result", ""), original.equals("1"),
                    date(request, "acquired"), value(request, "expiry", null), date(request, "expires"),
                    value(request, "remarks", null));
            var service = AppContext.from(request.getServletContext()).getStudentInfoService();
            service.saveQualification(Web.getLoginUser(request), edit);
            request.getSession().setAttribute(NOTICE, edit.student());
            Web.redirect(request, response, "/app/academic/students?student=" + edit.student()
                    + "&year=" + edit.exam().minusMonths(3).getYear() + "&tab=qualifications"
                    + (section.isEmpty() ? "" : "&section=qualifications") + "#qualification-history");
        } catch (NumberFormatException | DateTimeParseException e) {
            Web.error(request, response, 400, "受験回・日付の指定を確認してください。");
        } catch (IllegalArgumentException e) {
            Web.error(request, response, 400, e.getMessage());
        } catch (ConcurrentModificationException e) {
            Web.error(request, response, 409, e.getMessage());
        } catch (SecurityException e) {
            Web.error(request, response, 403, e.getMessage());
        }
    }

    private LocalDate date(HttpServletRequest request, String name) {
        String raw = value(request, name, null);
        return raw == null ? null : LocalDate.parse(raw);
    }
}
