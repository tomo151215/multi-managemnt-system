package jp.m.multi.action.academic;

import static jp.m.multi.action.academic.StudentRecordPage.value;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Set;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.academic.StudentDirectoryFilter;
import jp.m.multi.service.academic.StudentInfoService;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public final class OutlookGetAction extends Action {
    private static final Set<String> FIELDS = Set.of("year", "scope", "q", "page", "state", "subject", "rate");

    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        try {
            if (!FIELDS.containsAll(request.getParameterMap().keySet())) throw new IllegalArgumentException("指定できない表示条件です。");
            String year = value(request, "year", null);
            String rate = value(request, "rate", null);
            String state = value(request, "state", "");
            String subject = value(request, "subject", "").strip();
            var filter = new StudentDirectoryFilter(year == null ? null : Integer.valueOf(year), 0,
                    value(request,"scope","all"), value(request,"q",""), "number", Integer.parseInt(value(request,"page","1")));
            var result = AppContext.from(request.getServletContext()).getStudentInfoService().outlook(
                    Web.getLoginUser(request), filter, state, subject, rate == null ? null : Integer.valueOf(rate));
            request.setAttribute("report", result);
            request.setAttribute("search", filter);
            request.setAttribute("states", StudentInfoService.OUTLOOK_STATES);
            request.setAttribute("state", state);
            request.setAttribute("subject", subject);
            request.setAttribute("rate", rate);
            request.setAttribute("pageSize", StudentDirectoryFilter.PAGE_SIZE);
            response.setHeader("Cache-Control", "private, no-store");
            request.setAttribute("activeTab", "outlook");
            PageView.render(request, response, "出席の年度末予測", "attendance", "academic/outlook");
        } catch (NumberFormatException e) {
            Web.error(request, response, 400, "年度・必要出席率・ページは整数で指定してください。");
        } catch (IllegalArgumentException e) {
            Web.error(request, response, 400, e.getMessage());
        } catch (SecurityException e) {
            Web.error(request, response, 403, "教職員のみ閲覧できます。");
        }
    }
}
