package jp.m.multi.action.auth;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Arrays;
import jp.m.multi.action.Action;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.config.AppContext;
import jp.m.multi.security.SessionActivity;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.security.CsrfTokens;
import jp.m.multi.service.auth.AuthService;
import jp.m.multi.util.Web;

public class LoginPostAction extends Action {
    @Override
    public AccessLevel getAccessLevel() {
        return AccessLevel.PUBLIC;
    }

    @Override
    public void execute(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException, SQLException {
        LoginUserDto currentUser = Web.getLoginUser(request);
        if (currentUser != null) {
            Web.redirectAfterLogin(request, response, currentUser);
            return;
        }

        String email = Web.singleParameter(request, "schoolEmail");
        String input = Web.singleParameter(request, "password");
        AppContext context = AppContext.from(request.getServletContext());
        AuthService service = context.getAuthService();
        char[] password = input == null ? new char[0] : input.toCharArray();
        try {
            LoginUserDto user = service.authenticate(email, password);
            if (user == null) {
                showFailure(request, response, "メールアドレスまたはパスワードを確認してください。");
                return;
            }
            if (!startSession(request, user, context.getSessionTimeout())) {
                Web.error(request, response, 409, "ログイン状態が変わりました。画面を開き直してください。");
                return;
            }
            Web.redirectAfterLogin(request, response, user);
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    // 照合中に同じログイン画面が別のタブで使われた場合、先に確定した利用者を上書きしない。
    static boolean startSession(HttpServletRequest request, LoginUserDto user, int timeout) {
        HttpSession session = request.getSession(false);
        if (session == null) return false;
        synchronized (session) {
            try {
                if (session.getAttribute(Web.LOGIN_USER) != null || !CsrfTokens.isValid(request)) return false;
                request.changeSessionId();
                session.setMaxInactiveInterval(timeout);
                session.setAttribute(SessionActivity.KEY, new SessionActivity(timeout, System.currentTimeMillis()));
                CsrfTokens.rotate(session);
                session.setAttribute(Web.LOGIN_USER, user);
                return true;
            } catch (IllegalStateException expired) {
                // 失効したセッションの代わりに新しいセッションを発行しない。
                return false;
            }
        }
    }

    private void showFailure(HttpServletRequest request, HttpServletResponse response, String message)
            throws ServletException, IOException {
        String email = Web.singleParameter(request, "schoolEmail");
        if (email == null) {
            email = "";
        }
        if (email.length() > 254) {
            email = email.substring(0, 254);
        }
        request.setAttribute("schoolEmail", email.strip());
        request.setAttribute("errorMessage", message);
        CsrfTokens.ensure(request.getSession());
        Web.view(request, response, "auth/login");
    }
}
