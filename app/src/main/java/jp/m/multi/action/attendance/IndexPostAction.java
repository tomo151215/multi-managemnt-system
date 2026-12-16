package jp.m.multi.action.attendance;

import java.io.IOException;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.util.ConcurrentModificationException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public class IndexPostAction extends Action {
    @Override
    public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        try {
            var service = AppContext.from(request.getServletContext()).getAttendanceService();
            var actor = Web.getLoginUser(request);
            var input = new AttendanceInput(request.getParameterMap());
            String message;
            String target;
            switch (input.operation()) {
                case "confirm" -> {
                    var form = input.submission();
                    service.confirm(actor, form);
                    message = form.batch() ? "行事の全時限の出欠を確定しました。時限を選ぶと個別に訂正できます。"
                            : form.overwrite() ? "この時限の出欠を更新しました。" : "全員分の出欠を確定しました。";
                    target = "tab=history&scope=all&date=" + form.date() + "&lesson=" + form.lesson();
                }
                case "notice", "delete" -> {
                    var form = input.notice();
                    service.replaceNotice(actor, form);
                    message = form.delete() ? "事前連絡を削除しました。" : "事前連絡を保存しました。";
                    target = "tab=notices&date=" + form.date() + "&student=" + form.student();
                }
                default -> throw new IllegalArgumentException("操作を選択してください。");
            }
            request.getSession().setAttribute("attendanceMessage", message);
            Web.redirect(request, response, "/app/attendance/index?" + target);
            return;
        } catch (NumberFormatException | DateTimeException e) {
            request.setAttribute("formError", "日付と対象を確認してください。");
        } catch (IllegalArgumentException e) {
            request.setAttribute("formError", e.getMessage());
        } catch (ConcurrentModificationException e) {
            Web.error(request, response, 409, e.getMessage());
            return;
        }
        response.setStatus(400);
        PageView.render(request, response, "出欠管理", "attendance", "attendance/index");
    }
}
