package jp.m.multi.action.dashboard;

import java.io.IOException;
import java.sql.SQLException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.Action;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.timetable.TimetableFilter;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public class StaffGetAction extends Action {
    @Override
    public AccessLevel getAccessLevel() {
        return AccessLevel.STAFF_ONLY;
    }

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        TimetableFilter filter;
        try {
            var fields = request.getParameterMap();
            if (fields.keySet().stream().anyMatch(name -> !"scope".equals(name))) {
                throw new IllegalArgumentException("時間割の表示条件が正しくありません。");
            }
            filter = TimetableFilter.parse(fields);
        } catch (IllegalArgumentException ex) {
            Web.error(request, response, 400, ex.getMessage());
            return;
        }
        var context = AppContext.from(request.getServletContext());
        var actor = Web.getLoginUser(request);
        try {
            // 本人以外のIDを受け取らず、管理画面用の個人連絡先や版番号はビューに渡さない。
            var profile = context.getAccountAdminService().staffProfile(actor, actor.getAccountId());
            request.setAttribute("staffCard", profile.basic());
            request.setAttribute("schedule", context.getTimetableService().load(actor, filter));
        } catch (IllegalArgumentException | SecurityException ex) {
            Web.error(request, response, 403, "有効な教職員を選択してください。");
            return;
        }
        request.setAttribute("customPageHeading", true);
        PageView.render(request, response, "教職員ホーム", "home", "dashboard/staff");
    }
}
