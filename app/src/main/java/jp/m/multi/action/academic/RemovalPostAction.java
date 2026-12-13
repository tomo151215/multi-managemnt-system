package jp.m.multi.action.academic;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ConcurrentModificationException;
import java.util.NoSuchElementException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.Action;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.config.AppContext;
import jp.m.multi.util.Web;

public class RemovalPostAction extends Action {
    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override public void execute(HttpServletRequest req,HttpServletResponse res) throws IOException,ServletException,SQLException {
        var service=AppContext.from(req.getServletContext()).getRecordRemovalService();
        try {
            long student=StudentRecordPage.studentId(req);
            String ticket=Web.singleParameter(req,"ticket");
            String prefix=ticket+":"+student+":";
            var session=req.getSession();
            String revision;
            synchronized(session) {
                if(ticket==null || !ticket.matches("[a-f0-9-]{36}")
                        || !(session.getAttribute(RemovalGetAction.KEY) instanceof String pending) || !pending.startsWith(prefix))
                    throw new ConcurrentModificationException("対象者と件数を確認画面で再確認してください。");
                session.removeAttribute(RemovalGetAction.KEY);
                revision=pending.substring(prefix.length());
            }
            int pending=service.remove(Web.getLoginUser(req),student,revision,Web.singleParameter(req,"number"),
                    "yes".equals(Web.singleParameter(req,"confirmed")));
            session.setAttribute("removalResult",pending);
            Web.redirect(req,res,"/app/academic/students");
        } catch(NumberFormatException ex) {
            Web.error(req,res,400,"対象の生徒を指定してください。");
        } catch(NoSuchElementException ex) {
            Web.error(req,res,404,"対象の生徒が見つかりません。");
        } catch(IllegalArgumentException ex) {
            Web.error(req,res,400,ex.getMessage());
        } catch(ConcurrentModificationException ex) {
            Web.error(req,res,409,ex.getMessage());
        } catch(IOException ex) {
            Web.error(req,res,503,"写真を整理できません。削除を中止しました。保存先と隔離ファイルを確認してください。");
        }
    }
}
