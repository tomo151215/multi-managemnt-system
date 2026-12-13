package jp.m.multi.action.settings;

import static jp.m.multi.action.settings.PlanGetAction.number;
import java.io.IOException;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ConcurrentModificationException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.util.Web;

public class PlanPostAction extends Action {
    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    private static String value(HttpServletRequest req,String key) {
        String value=Web.singleParameter(req,key);
        if(value==null || value.isBlank()) throw new IllegalArgumentException("入力が不足または重複しています。");
        return value.strip();
    }

    @Override public void execute(HttpServletRequest req,HttpServletResponse res) throws IOException,SQLException {
        var service=AppContext.from(req.getServletContext()).getAcademicPlanService();
        var actor=Web.getLoginUser(req);
        int year=0;
        long course=0;
        try {
            year=Integer.parseInt(value(req,"year"));
            course=number(req,"course");
            long version=Long.parseLong(value(req,"version"));
            switch(value(req,"operation")) {
                case "term" -> service.term(actor,year,number(req,"term"),version,
                        LocalDate.parse(value(req,"start")),LocalDate.parse(value(req,"end")));
                case "rebuild" -> {
                    if(!"yes".equals(value(req,"confirmed"))) throw new IllegalArgumentException("課程の作り直しを確認してください。");
                    service.rebuild(actor,year,course,version,number(req,"target"),Math.toIntExact(number(req,"grade")),number(req,"classroom"));
                    course=0;
                }
                case "offering" -> service.offering(actor,year,course,version,number(req,"subject"),
                        value(req,"first"),value(req,"second"),"yes".equals(Web.singleParameter(req,"confirmed")));
                case "period" -> service.period(actor,number(req,"period"),version,LocalDate.parse(value(req,"start")),
                        value(req,"name"),value(req,"from"),value(req,"until"));
                default -> throw new IllegalArgumentException("訂正対象を選択してください。");
            }
            req.getSession().setAttribute("planNotice","訂正を保存しました。");
        } catch (NumberFormatException | DateTimeException | ArithmeticException ex) {
            req.getSession().setAttribute("planError","日付・番号を確認してください。");
        } catch (ConcurrentModificationException | IllegalArgumentException ex) {
            req.getSession().setAttribute("planError",ex.getMessage());
        }
        Web.redirect(req,res,"/app/settings/plan?year="+year+"&course="+course);
    }
}
