package jp.m.multi.action.settings;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.settings.MasterEditPage.Kind;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public final class MasterEditGetAction extends Action {
    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override public void execute(HttpServletRequest request, HttpServletResponse response)
            throws SQLException, IOException, ServletException {
        try {
            Kind kind = Kind.parse(Web.singleParameter(request, "kind"));
            var service = AppContext.from(request.getServletContext()).getMasterEditService();
            request.setAttribute("editor", service.load(Web.getLoginUser(request), kind,
                    Web.singleParameter(request, "q"), "newest".equals(Web.singleParameter(request, "sort"))));
            request.setAttribute("kinds", Kind.values());
            var session = request.getSession();
            for (String key : List.of("masterError", "masterNotice")) {
                request.setAttribute(key, session.getAttribute(key));
                session.removeAttribute(key);
            }
            PageView.render(request, response, kind.getLabel() + "の確認・訂正", "settings", "settings/master-edit");
        } catch (IllegalArgumentException e) {
            Web.error(request, response, 400, e.getMessage());
        }
    }
}
