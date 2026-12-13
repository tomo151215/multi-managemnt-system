package jp.m.multi.action.academic;

import java.io.IOException;
import java.sql.SQLException;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.NoSuchElementException;
import java.util.Set;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.Action;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.academic.StudentDirectoryFilter;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

import static jp.m.multi.action.academic.StudentRecordPage.value;

public class StudentsGetAction extends Action {
    private static final Set<String> LIST = Set.of("listYear", "listTerm", "scope", "q", "sort", "listPage");

    @Override
    public AccessLevel getAccessLevel() {
        return AccessLevel.STAFF_ONLY;
    }

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        try {
            boolean detail = request.getParameterMap().containsKey("student");
            for (String name : request.getParameterMap().keySet()) {
                if (!LIST.contains(name) && !(detail && (name.equals("student")
                        || StudentRecordPage.PARAMETERS.contains(name)))) {
                    throw new IllegalArgumentException("指定できない表示条件です。");
                }
            }
            String year = value(request, "listYear", null);
            var search = new StudentDirectoryFilter(year == null ? null : Integer.valueOf(year),
                    Integer.parseInt(value(request, "listTerm", "0")), value(request, "scope", "all"),
                    value(request, "q", ""), value(request, "sort", "number"),
                    Integer.parseInt(value(request, "listPage", "1")));
            var service = AppContext.from(request.getServletContext()).getStudentInfoService();
            var actor = Web.getLoginUser(request);
            if (!detail) {
                request.setAttribute("search", search);
                request.setAttribute("directory", service.directory(actor, search));
                request.setAttribute("removalResult",request.getSession().getAttribute("removalResult"));
                request.getSession().removeAttribute("removalResult");
                PageView.render(request, response, "生徒要録", "academic", "academic/students");
                return;
            }
            long id = StudentRecordPage.studentId(request);
            var filter = StudentRecordPage.filters(request);
            request.setAttribute("record", service.loadForStaff(actor, id, filter));
            request.setAttribute("filters", filter);
            request.setAttribute("staffStudentId", id);
            if (Long.valueOf(id).equals(request.getSession().getAttribute(StudentPostAction.NOTICE))) {
                request.getSession().removeAttribute(StudentPostAction.NOTICE);
                request.setAttribute("studentSaved", true);
            }
            if (filter.tab().equals("qualifications")
                    && Long.valueOf(id).equals(request.getSession().getAttribute(QualificationPostAction.NOTICE))) {
                request.getSession().removeAttribute(QualificationPostAction.NOTICE);
                request.setAttribute("qualificationSaved", true);
            }
            // 元の検索条件だけを個票内の遷移に引き継ぐ。戻り先は一覧 URL に固定する。
            var context = new LinkedHashMap<String,String>();
            context.put("student", Long.toString(id));
            for (String name : LIST) {
                String input = value(request, name, null);
                if (input != null) context.put(name, input);
            }
            request.setAttribute("recordContext", context);
            StudentRecordPage.render(request, response, "生徒個票");
        } catch (NumberFormatException | DateTimeParseException e) {
            Web.error(request, response, 400, "生徒・年度・学期・日付・ページの指定を確認してください。");
        } catch (IllegalArgumentException e) {
            Web.error(request, response, 400, e.getMessage());
        } catch (NoSuchElementException e) {
            Web.error(request, response, 404, "指定された生徒は見つかりません。");
        } catch (SecurityException e) {
            Web.error(request, response, 403, "教職員のみ閲覧できます。");
        }
    }
}
