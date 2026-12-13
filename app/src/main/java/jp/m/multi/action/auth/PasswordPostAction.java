package jp.m.multi.action.auth;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Arrays;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.service.auth.AuthService;
import jp.m.multi.util.Web;

public class PasswordPostAction extends Action {
    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        AuthService service = AppContext.from(request.getServletContext()).getAuthService();
        char[] current = password(request, "currentPassword");
        char[] replacement = password(request, "newPassword");
        char[] confirmation = password(request, "confirmation");
        String error;
        try {
            error = service.changePassword(Web.getLoginUser(request), current, replacement, confirmation);
        } finally {
            Arrays.fill(current, '\0');
            Arrays.fill(replacement, '\0');
            Arrays.fill(confirmation, '\0');
        }
        if (error != null) {
            request.setAttribute("passwordError", error);
            PasswordGetAction.render(request, response);
            return;
        }
        request.getSession(false).setAttribute(PasswordGetAction.CHANGED, true);
        Web.redirect(request, response, "/app/auth/password");
    }

    private static char[] password(HttpServletRequest request, String name) {
        String value = Web.singleParameter(request, name);
        return value == null ? new char[0] : value.toCharArray();
    }
}
