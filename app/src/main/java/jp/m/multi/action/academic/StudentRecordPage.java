package jp.m.multi.action.academic;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Set;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.dto.academic.StudentInfoFilter;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

/** 生徒本人・教職員の個票で共通の検索条件と HTMX 部分表示。認可は個別の Action / Service で行う。 */
final class StudentRecordPage {
    static final Set<String> PARAMETERS = Set.of("year", "tab", "term", "status", "date", "publication", "page");

    private StudentRecordPage() { }

    static StudentInfoFilter filters(HttpServletRequest request) {
        String year = value(request, "year", null);
        String date = value(request, "date", null);
        return new StudentInfoFilter(year == null ? null : Integer.valueOf(year),
                value(request, "tab", "attendance"), Integer.parseInt(value(request, "term", "0")),
                value(request, "status", "all"), date == null ? null : LocalDate.parse(date),
                value(request, "publication", "all"), Integer.parseInt(value(request, "page", "1")));
    }

    static String value(HttpServletRequest request, String name, String fallback) {
        String[] values = request.getParameterValues(name);
        if (values == null) return fallback;
        if (values.length != 1) throw new IllegalArgumentException("同じ表示条件を複数指定できません。");
        return values[0].isEmpty() ? fallback : values[0];
    }

    static long studentId(HttpServletRequest request) {
        long id = Long.parseLong(value(request, "student", "0"));
        if (id <= 0) throw new IllegalArgumentException("生徒の指定を確認してください。");
        return id;
    }

    static boolean includeActivity(HttpServletRequest request) {
        return !PageView.isPartialRequest(request) || !"student-results".equals(request.getHeader("HX-Target"));
    }

    static void render(HttpServletRequest request, HttpServletResponse response, String title)
            throws ServletException, IOException {
        response.setHeader("Cache-Control", "private, no-store");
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
        String tab = ((StudentInfoFilter) request.getAttribute("filters")).tab();
        boolean staff = request.getAttribute("staffStudentId") != null;
        String menu = switch (tab) {
            case "grades", "qualifications" -> tab;
            case "profile" -> "home";
            default -> "attendance";
        };
        boolean fullRecord = staff && !Boolean.TRUE.equals(request.getAttribute("focusedRecord"));
        if (!fullRecord) {
            title = switch (menu) {
                case "grades" -> "履修・成績情報";
                case "qualifications" -> "資格情報";
                case "home" -> "プロフィール";
                default -> "出欠情報";
            };
        }
        request.setAttribute("activeTab", staff && !fullRecord ? menu : tab);
        PageView.render(request, response, title, fullRecord ? "academic" : menu, "academic/me");
    }
}
