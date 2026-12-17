package jp.m.multi.action.settings;

import java.io.IOException;
import java.sql.SQLException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.action.CreateToken;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.settings.Setup.Term;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public class SetupGetAction extends Action {
    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override public void execute(HttpServletRequest req,HttpServletResponse res)
            throws IOException,ServletException,SQLException {
        var actor=Web.getLoginUser(req);
        var service=AppContext.from(req.getServletContext()).getSettingsService().setup();
        try {
            if (req.getParameterValues("year")!=null) {
                int year=Integer.parseInt(Web.singleParameter(req,"year"));
                req.setAttribute("progress",service.progress(actor,year));
                req.setAttribute("setupYears",service.terms(actor).stream().map(Term::year).distinct().toList());
            } else {
                var page=service.load(actor);
                req.setAttribute("setup",page);
                CreateToken.issue(req,"setup-"+page.revision(),actor.getAccountId());
                req.setAttribute("setupError",req.getSession().getAttribute("setupError"));
                req.getSession().removeAttribute("setupError");
            }
        } catch (NumberFormatException e) {
            Web.error(req,res,400,"年度を選択してください。");
            return;
        } catch (IllegalArgumentException e) {
            Web.error(req,res,400,e.getMessage());
            return;
        }
        PageView.render(req,res,"年度セットアップ","settings","settings/setup");
    }
}
