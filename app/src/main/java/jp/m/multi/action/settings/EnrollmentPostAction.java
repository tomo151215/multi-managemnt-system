package jp.m.multi.action.settings;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ConcurrentModificationException;
import java.util.HashSet;
import java.util.NoSuchElementException;
import java.util.Set;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.util.Web;

public final class EnrollmentPostAction extends Action {
    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    static Set<Long> electives(String[] values) {
        var ids=new HashSet<Long>();
        if (values!=null) for (String value:values) {
            long id=Long.parseLong(value);
            if (id<=0 || !ids.add(id)) throw new IllegalArgumentException("この所属の選択科目だけを指定してください。");
        }
        return ids;
    }

    @Override public void execute(HttpServletRequest req,HttpServletResponse res)
            throws IOException,ServletException,SQLException {
        res.setHeader("Cache-Control","private, no-store");
        var context=AppContext.from(req.getServletContext());
        var actor=Web.getLoginUser(req);
        try {
            var terms=context.getSettingsService().setup().terms(actor);
            var form=EnrollmentContext.parse(req,terms,true);
            // 生徒、所属、課程と開講の版照合・ロック・履修更新は生徒要録と同じサービスに集約する。
            context.getEnrollmentService().save(actor,form.student(),form.term().id(),form.course(),form.status(),
                    EnrollmentContext.value(req,"revision",""),electives(req.getParameterValues("elective")));
            req.getSession().setAttribute(EnrollmentContext.NOTICE,form.student()+"/"+form.term().id());
            Web.redirect(req,res,form.studentUrl());
        } catch (NumberFormatException e) {
            Web.error(req,res,400,"生徒、学期、教育課程、科目を確認してください。");
        } catch (IllegalArgumentException e) {
            Web.error(req,res,400,e.getMessage());
        } catch (NoSuchElementException e) {
            Web.error(req,res,404,"指定された生徒は見つかりません。");
        } catch (ConcurrentModificationException e) {
            Web.error(req,res,409,e.getMessage());
        } catch (SecurityException e) {
            Web.error(req,res,403,"教職員のみ登録できます。");
        }
    }
}
