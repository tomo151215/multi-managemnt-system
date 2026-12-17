package jp.m.multi.action.settings;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ConcurrentModificationException;
import java.util.NoSuchElementException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.settings.Setup.Term;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public final class EnrollmentGetAction extends Action {
    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override public void execute(HttpServletRequest req,HttpServletResponse res)
            throws IOException,ServletException,SQLException {
        res.setHeader("Cache-Control","private, no-store");
        var context=AppContext.from(req.getServletContext());
        var actor=Web.getLoginUser(req);
        try {
            var terms=context.getSettingsService().setup().terms(actor);
            if (!terms.isEmpty() || !req.getParameterMap().isEmpty()) {
                var selection=EnrollmentContext.parse(req,terms,false);
                var term=selection.term();
                req.setAttribute("setupYear",term.year());
                req.setAttribute("selectedTerm",term);
                req.setAttribute("setupYears",terms.stream().map(Term::year).distinct().toList());
                req.setAttribute("setupTerms",terms.stream().filter(t->t.year()==term.year()).toList());
                req.setAttribute("search",selection.search());
                if (selection.student()==0) {
                    req.setAttribute("directory",context.getStudentInfoService().directory(actor,selection.search()));
                } else {
                    var page=context.getEnrollmentService().load(actor,selection.student(),term.id(),
                            selection.course(),selection.status());
                    if (page.term().year()!=term.year()) throw new IllegalArgumentException("年度と学期を確認してください。");
                    req.setAttribute("enrollment",page);
                    if ((selection.student()+"/"+term.id()).equals(req.getSession().getAttribute(EnrollmentContext.NOTICE))) {
                        req.getSession().removeAttribute(EnrollmentContext.NOTICE);
                        req.setAttribute("enrollmentSaved",true);
                    }
                }
            }
            req.setAttribute("settingsEnrollment",true);
            PageView.render(req,res,"所属・履修管理","settings","settings/enrollment");
        } catch (NumberFormatException e) {
            Web.error(req,res,400,"生徒、学期、教育課程を確認してください。");
        } catch (IllegalArgumentException e) {
            Web.error(req,res,400,e.getMessage());
        } catch (NoSuchElementException e) {
            Web.error(req,res,404,"指定された生徒は見つかりません。");
        } catch (ConcurrentModificationException e) {
            Web.error(req,res,409,e.getMessage());
        } catch (SecurityException e) {
            Web.error(req,res,403,"教職員のみ閲覧できます。");
        }
    }
}
