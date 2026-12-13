package jp.m.multi.action.settings;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public final class SeatingGetAction extends Action {
    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override public void execute(HttpServletRequest request,HttpServletResponse response)
            throws IOException,ServletException,SQLException {
        try {
            String year=Web.singleParameter(request,"year");
            String plan=Web.singleParameter(request,"plan");
            String date=Web.singleParameter(request,"date");
            var service=AppContext.from(request.getServletContext()).getSeatingService();
            var page=service.load(Web.getLoginUser(request),year==null ? null : Integer.valueOf(year),
                    plan==null || plan.isBlank() ? null : Long.valueOf(plan),date==null ? null : LocalDate.parse(date));
            request.setAttribute("seating",page);
            var session=request.getSession();
            if (page.plan()==null) session.setAttribute("newPlanToken",UUID.randomUUID().toString());
            for (String key:List.of("seatingError","seatingNotice")) {
                request.setAttribute(key,session.getAttribute(key));
                session.removeAttribute(key);
            }
        } catch (NumberFormatException | DateTimeParseException e) {
            Web.error(request,response,400,"年度・座席表・日付を確認してください。");
            return;
        } catch (IllegalArgumentException e) {
            Web.error(request,response,400,e.getMessage());
            return;
        }
        PageView.render(request,response,"座席表の管理","settings","settings/seating");
    }
}
