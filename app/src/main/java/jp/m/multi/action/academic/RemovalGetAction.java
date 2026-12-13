package jp.m.multi.action.academic;

import java.io.IOException;
import java.sql.SQLException;
import java.util.NoSuchElementException;
import java.util.UUID;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.Action;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.config.AppContext;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public class RemovalGetAction extends Action {
    static final String KEY=RemovalGetAction.class.getName();
    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override public void execute(HttpServletRequest req,HttpServletResponse res) throws IOException,ServletException,SQLException {
        var service=AppContext.from(req.getServletContext()).getRecordRemovalService();
        long student;
        try {
            student=StudentRecordPage.studentId(req);
            var preview=service.preview(Web.getLoginUser(req),student);
            String ticket=UUID.randomUUID().toString();
            req.getSession().setAttribute(KEY,ticket+":"+student+":"+preview.revision());
            req.setAttribute("ticket",ticket);
            req.setAttribute("removal",preview);
        } catch(NoSuchElementException ex) {
            Web.error(req,res,404,"対象の生徒が見つかりません。");
            return;
        } catch(NumberFormatException ex) {
            Web.error(req,res,400,"対象の生徒を指定してください。");
            return;
        } catch(IllegalArgumentException ex) {
            Web.error(req,res,409,ex.getMessage());
            return;
        } catch(IOException ex) {
            Web.error(req,res,503,"写真の保存先を確認できません。削除を中止しました。");
            return;
        }
        PageView.render(req,res,"個人記録の削除確認","academic","academic/removal");
    }
}
