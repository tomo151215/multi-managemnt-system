package jp.m.multi.action.settings;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.settings.MasterEditPage.Kind;
import jp.m.multi.util.Web;

public final class MasterEditPostAction extends Action {
    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override public void execute(HttpServletRequest request, HttpServletResponse response)
            throws SQLException, IOException, ServletException {
        Kind kind;
        long id, version;
        try {
            if (request.getParameterMap().values().stream().anyMatch(values -> values.length != 1)) {
                throw new IllegalArgumentException();
            }
            kind = Kind.parse(Web.singleParameter(request, "kind"));
            id = Long.parseLong(Web.singleParameter(request, "id"));
            version = Long.parseLong(Web.singleParameter(request, "version"));
        } catch (IllegalArgumentException e) {
            Web.error(request, response, 400, "一覧から訂正する項目を選び直してください。");
            return;
        }
        var session = request.getSession();
        var service = AppContext.from(request.getServletContext()).getMasterEditService();
        String search = Web.singleParameter(request, "q");
        try {
            service.save(Web.getLoginUser(request), kind, id, version,
                    Web.singleParameter(request, "name"), Web.singleParameter(request, "value"));
            session.setAttribute("masterNotice", kind.getLabel() + "を更新しました。");
            // 改称後も検索条件で隠れないよう、保存時はいったん絞り込みを解除する。
            search = null;
        } catch (IllegalArgumentException e) {
            session.setAttribute("masterError", e.getMessage());
        }
        String path = "/app/settings/master-edit?kind=" + kind.getKey();
        if ("newest".equals(Web.singleParameter(request, "sort"))) path += "&sort=newest";
        if (search != null && !search.isBlank()) path += "&q=" + URLEncoder.encode(search, StandardCharsets.UTF_8);
        Web.redirect(request, response, path);
    }
}
