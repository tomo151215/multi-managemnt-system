package jp.m.multi.action.settings;

import java.io.IOException;
import java.sql.SQLException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.util.Web;

public final class SchoolPostAction extends Action {
    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override public void execute(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException, SQLException {
        String tab = Web.singleParameter(request,"tab");
        if (!"index".equals(tab) && !"certificate".equals(tab)) {
            Web.error(request,response,400,"保存する設定を選択してください。");
            return;
        }
        var service = AppContext.from(request.getServletContext()).getSettingsService();
        var actor = Web.getLoginUser(request);
        try {
            long version = Long.parseLong(Web.singleParameter(request,"version"));
            if (tab.equals("index")) {
                service.saveSchool(actor, Web.singleParameter(request,"name"), Web.singleParameter(request,"opens"),
                        Web.singleParameter(request,"closes"), version);
            } else {
                String id = Web.singleParameter(request,"staff");
                service.saveContact(actor, "".equals(id) ? null : Long.valueOf(id), version);
            }
            request.getSession().setAttribute("settingsNotice", "設定を保存しました。");
        } catch (NumberFormatException e) {
            request.getSession().setAttribute("settingsError", "対象を選択し直してください。");
        } catch (IllegalArgumentException e) {
            request.getSession().setAttribute("settingsError", e.getMessage());
        }
        Web.redirect(request,response,"/app/settings/index?tab=" + tab);
    }
}
