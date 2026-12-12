package jp.m.multi.action.academic;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.Action;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.academic.StudentInfoFilter;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public class MeGetAction extends Action {
    private static final Set<String> PARAMETERS = Set.of("year", "tab", "term", "status", "date", "publication", "page");

    @Override
    public AccessLevel getAccessLevel() {
        return AccessLevel.STUDENT_ONLY;
    }

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        try {
            if (!PARAMETERS.containsAll(request.getParameterMap().keySet())) {
                throw new IllegalArgumentException("指定できない表示条件です。");
            }
            String year = value(request, "year", null);
            String date = value(request, "date", null);
            StudentInfoFilter filter = new StudentInfoFilter(year == null ? null : Integer.valueOf(year),
                    value(request, "tab", "attendance"), Integer.parseInt(value(request, "term", "0")),
                    value(request, "status", "all"), date == null ? null : LocalDate.parse(date),
                    value(request, "publication", "all"), Integer.parseInt(value(request, "page", "1")));
            var service = AppContext.from(request.getServletContext()).getStudentInfoService();
            request.setAttribute("record", service.load(Web.getLoginUser(request), filter));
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
        response.addHeader("Vary", "HX-Target");
        String target = request.getHeader("HX-Target");
        if (PageView.isPartialRequest(request) && target != null
                && Set.of("student-results", "student-tabs", "student-year").contains(target)) {
            response.addHeader("Vary", "HX-Request, HX-History-Restore-Request");
            request.setAttribute("partial", target);
            Web.view(request, response, "academic/me");
            return;
        }
        request.setAttribute("customPageHeading", true);
        PageView.render(request, response, "生徒情報", "academic", "academic/me");
    }

    private static String value(HttpServletRequest request, String name, String fallback) {
        String[] values = request.getParameterValues(name);
        if (values == null) return fallback;
        if (values.length != 1) throw new IllegalArgumentException("同じ表示条件を複数指定できません。");
        return values[0].isEmpty() ? fallback : values[0];
    }
}
