package jp.m.multi.action.timetable;

import java.io.IOException;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Set;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public class ChangeGetAction extends Action {
    @Override
    public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override
    public void execute(HttpServletRequest request,HttpServletResponse response)
            throws ServletException,IOException,SQLException {
        if (!Set.of("date","curriculum").containsAll(request.getParameterMap().keySet())
                || request.getParameterMap().values().stream().anyMatch(v -> v.length!=1)) {
            Web.error(request,response,400,"日付と学期課程を一つずつ指定してください。");
            return;
        }
        try {
            var service=AppContext.from(request.getServletContext()).getDayChangeService();
            String date=request.getParameter("date");
            String curriculum=request.getParameter("curriculum");
            var plan=service.load(Web.getLoginUser(request),date==null ? null : LocalDate.parse(date),
                    curriculum==null ? 0 : Long.parseLong(curriculum));
            request.setAttribute("activeTab","change");
            request.setAttribute("plan",plan);
            request.setAttribute("revision",plan.revision());
            var session=request.getSession();
            for (String key : Set.of("changeNotice","changeError")) {
                request.setAttribute(key,session.getAttribute(key));
                session.removeAttribute(key);
            }
            PageView.render(request,response,"時間割の日別変更","timetable","timetable/change");
        } catch (IllegalArgumentException | DateTimeException e) {
            Web.error(request,response,400,"学校日と対象の学期課程を確認してください。");
        }
    }
}
