package jp.m.multi.action.grades;

import java.io.IOException;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.Action;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.grades.GradeEdit;
import jp.m.multi.dto.grades.GradeSearch;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public class IndexGetAction extends Action {
    static final String NOTICE = "gradeSaved";
    private static final Set<String> FILTERS = Set.of("tab", "year", "term", "scope", "q", "subject",
            "min", "max", "state", "band", "sort", "page");
    private static final Set<String> EDIT = Set.of("csrfToken", "student", "offering", "period", "version",
            "score", "visibility");

    @Override
    public AccessLevel getAccessLevel() {
        return AccessLevel.STAFF_ONLY;
    }

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        try {
            var service = AppContext.from(request.getServletContext()).getGradeService();
            GradeSearch filter = filter(request, service.currentYear(), false);
            request.setAttribute("results", service.load(Web.getLoginUser(request), filter));
            request.setAttribute("filters", filter);
            request.setAttribute("gradeContext", context(request, filter));
            if (Boolean.TRUE.equals(request.getSession().getAttribute(NOTICE))) {
                request.getSession().removeAttribute(NOTICE);
                request.setAttribute("saved", true);
            }
            PageView.render(request, response, "成績・評価", "grades", "grades/index");
        } catch (NumberFormatException e) {
            Web.error(request, response, 400, "年度・学期・ページの指定を確認してください。");
        } catch (IllegalArgumentException e) {
            Web.error(request, response, 400, e.getMessage());
        } catch (SecurityException e) {
            Web.error(request, response, 403, e.getMessage());
        }
    }

    static GradeSearch filter(HttpServletRequest request, int defaultYear, boolean editing) {
        for (var param : request.getParameterMap().entrySet()) {
            String key = param.getKey();
            if (param.getValue().length != 1 || !(FILTERS.contains(key) || editing && EDIT.contains(key))) {
                throw new IllegalArgumentException("成績の表示条件と入力欄を確認してください。");
            }
        }
        String min = value(request, "min", "");
        String max = value(request, "max", "");
        return new GradeSearch(value(request, "tab", "index"),
                Integer.parseInt(value(request, "year", Integer.toString(defaultYear))),
                Integer.parseInt(value(request, "term", "0")), value(request, "scope", "all"),
                value(request, "q", ""), value(request, "subject", ""),
                min.isEmpty() ? null : GradeEdit.parseScore(min), max.isEmpty() ? null : GradeEdit.parseScore(max),
                value(request, "state", "all"), value(request, "band", "all"),
                value(request, "sort", "number"), Integer.parseInt(value(request, "page", "1")));
    }

    static Map<String,String> context(HttpServletRequest request, GradeSearch filter) {
        var output = new LinkedHashMap<String,String>();
        output.put("tab", filter.tab());
        output.put("year", Integer.toString(filter.year()));
        for (String key : FILTERS) {
            String value = value(request, key, "");
            if (!value.isEmpty()) output.putIfAbsent(key, value);
        }
        return output;
    }

    static String value(HttpServletRequest request, String key, String fallback) {
        String value = Web.singleParameter(request, key);
        return value == null || value.isBlank() ? fallback : value.strip();
    }
}
