package jp.m.multi.action.settings;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.m.multi.action.Action;
import jp.m.multi.action.CreateToken;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.config.AppContext;
import jp.m.multi.util.PageView;
import jp.m.multi.util.Web;

public class IndexGetAction extends Action {
    @Override public AccessLevel getAccessLevel() { return AccessLevel.STAFF_ONLY; }

    @Override public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        var context = AppContext.from(request.getServletContext());
        var actor = Web.getLoginUser(request);
        String tab = Web.singleParameter(request, "tab");
        if (tab == null && request.getParameterValues("tab") == null) tab = "index";
        if (tab == null) {
            Web.error(request, response, 400, "設定の表示条件が重複しています。");
            return;
        }
        try {
            if (tab.equals("account")) {
                if ("staff".equals(Web.singleParameter(request, "edit"))) {
                    long id;
                    try {
                        id = Long.parseLong(Web.singleParameter(request, "target"));
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("教職員を一覧から選択してください。");
                    }
                    request.setAttribute("staffProfile", context.getAccountAdminService().staffProfile(actor, id));
                } else {
                    request.setAttribute("accounts", context.getAccountAdminService().list(actor,
                        Web.singleParameter(request, "q"), Web.singleParameter(request, "type"),
                        Web.singleParameter(request, "status"), Web.singleParameter(request, "sort")));
                }
            } else {
                var page=context.getSettingsService().load(actor, tab);
                request.setAttribute("settings",page);
                if ("curriculum".equals(tab) && request.getParameterValues("year")!=null) {
                    String year=Web.singleParameter(request,"year");
                    var selected=page.catalog().years().stream().filter(y->Long.toString(y.id()).equals(year))
                            .findFirst().orElseThrow(()->new IllegalArgumentException("年度を選択してください。"));
                    request.setAttribute("setupYear",selected.id());
                }
                request.setAttribute("addToken", MasterPostAction.issue(request,tab));
                if ("timetable".equals(tab)) CreateToken.issue(request,"settings-period",actor.getAccountId());
            }
        } catch (IllegalArgumentException e) {
            Web.error(request, response, 400, e.getMessage());
            return;
        }
        for (var key : tab.equals("account") ? List.of("accountNotice","accountError")
                                            : List.of("settingsNotice","settingsError","registeredYear")) {
            request.setAttribute(key, request.getSession().getAttribute(key));
            request.getSession().removeAttribute(key);
        }
        PageView.render(request, response, "設定", "settings", "settings/index");
    }
}
