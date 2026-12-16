package jp.m.multi.action.timetable;

import java.io.IOException;
import java.sql.SQLException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.*;
import jp.m.multi.action.*;
import jp.m.multi.config.AppContext;
import jp.m.multi.util.*;

public class WeeklyGetAction extends Action {
    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    static long value(HttpServletRequest req,String name) {
        if(req.getParameterValues(name)==null) return 0;
        long n=Long.parseLong(Web.singleParameter(req,name));
        if(n<0) throw new NumberFormatException();
        return n;
    }

    @Override public void execute(HttpServletRequest req,HttpServletResponse res) throws IOException,ServletException,SQLException {
        try {
            var service=AppContext.from(req.getServletContext()).getWeeklyService();
            var page=service.read(Web.getLoginUser(req),value(req,"term"),value(req,"template"));
            req.setAttribute("weekly",page);
            long placement=value(req,"placement");
            if(placement>0) {
                req.setAttribute("editing",page.slots().stream().filter(s->s.id()==placement).findFirst()
                        .orElseThrow(IllegalArgumentException::new));
            }
            if(req.getParameterValues("review")!=null && page.selected()!=null) {
                try {
                    var review=WeeklyReviews.lookup(req.getSession(),page.term().id(),page.selected().id(),
                            Web.singleParameter(req,"review"),false);
                    req.setAttribute("review",review);
                } catch(IllegalArgumentException ex) {
                    req.setAttribute("weeklyError",ex.getMessage());
                }
            }
        } catch(IllegalArgumentException ex) {
            Web.error(req,res,400,"学期課程と週時間割版を選び直してください。");
            return;
        }
        for(String key:new String[]{"weeklyNotice","weeklyError"}) {
            if (req.getAttribute(key)==null) req.setAttribute(key,req.getSession().getAttribute(key));
            req.getSession().removeAttribute(key);
        }
        req.setAttribute("activeTab","timetable");
        PageView.render(req,res,"週時間割の設定","settings","timetable/weekly-edit");
    }
}
