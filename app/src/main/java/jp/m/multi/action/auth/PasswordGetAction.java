package jp.m.multi.action.auth;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import jp.m.multi.action.Action;
import jp.m.multi.security.PasswordPolicy;
import jp.m.multi.util.PageView;

public class PasswordGetAction extends Action {
    static final String CHANGED = PasswordGetAction.class.getName() + ".changed";

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (Boolean.TRUE.equals(session.getAttribute(CHANGED))) {
            session.removeAttribute(CHANGED);
            request.setAttribute("passwordChanged", true);
        }
        render(request, response);
    }

    static void render(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("passwordRequirements", PasswordPolicy.REQUIREMENTS);
        PageView.render(request, response, "パスワード変更", "password", "auth/password");
    }
}
