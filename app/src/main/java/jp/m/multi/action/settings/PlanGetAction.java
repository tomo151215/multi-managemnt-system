package jp.m.multi.action.settings;

import java.io.IOException;
import java.sql.SQLException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public class PlanGetAction extends Action {
    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    static long number(HttpServletRequest req,String key) {
        if (req.getParameterValues(key)==null) return 0;
        return Long.parseLong(Web.singleParameter(req,key));
    }

    @Override public void execute(HttpServletRequest req,HttpServletResponse res) throws IOException,ServletException,SQLException {
        try {
            var plans=AppContext.from(req.getServletContext()).getAcademicPlanService();
            req.setAttribute("plan",plans.read(Web.getLoginUser(req),Math.toIntExact(number(req,"year")),number(req,"course")));
        } catch(ArithmeticException | IllegalArgumentException ex) {
            Web.error(req,res,400,"年度と課程を選び直してください。");
            return;
        }
        for(String key:new String[]{"planError","planNotice"}) {
            req.setAttribute(key,req.getSession().getAttribute(key));
            req.getSession().removeAttribute(key);
        }
        req.setAttribute("activeTab","curriculum");
        PageView.render(req,res,"学期と開講計画の訂正","settings","settings/plan");
    }
}
