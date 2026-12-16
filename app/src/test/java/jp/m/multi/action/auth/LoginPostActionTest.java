package jp.m.multi.action.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.HashMap;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.security.CsrfTokens;
import jp.m.multi.security.SessionActivity;
import jp.m.multi.util.Web;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LoginPostActionTest {
    private final HttpServletRequest request = mock(HttpServletRequest.class);
    private final HttpSession session = mock(HttpSession.class);
    private final LoginUserDto student = new LoginUserDto(1, 11, AccountType.STUDENT, "", "", 1, "");
    private final LoginUserDto staff = new LoginUserDto(2, 22, AccountType.STAFF, "", "", 1, "");

    @BeforeEach void loginPage() {
        var attributes = new HashMap<String, Object>();
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(anyString())).thenAnswer(call -> attributes.get(call.getArgument(0)));
        doAnswer(call -> {
            attributes.put(call.getArgument(0), call.getArgument(1));
            return null;
        }).when(session).setAttribute(anyString(), any());
        String token = CsrfTokens.ensure(session);
        when(request.getParameterValues(CsrfTokens.KEY)).thenReturn(new String[]{token});
    }

    @Test void duplicateSubmissionCompletingLaterCannotReplaceTheFirstUser() {
        assertTrue(CsrfTokens.isValid(request));
        assertTrue(LoginPostAction.startSession(request, student, 1200));
        assertFalse(CsrfTokens.isValid(request));
        assertFalse(LoginPostAction.startSession(request, staff, 1200));
        assertSame(student, Web.getLoginUser(request));
        assertInstanceOf(SessionActivity.class, session.getAttribute(SessionActivity.KEY));
        verify(request).changeSessionId();
        verify(session).setMaxInactiveInterval(1200);
    }

    @Test void changedTokenOrExpiredSessionCannotStartLoginAfterPasswordVerification() {
        CsrfTokens.rotate(session);
        assertFalse(LoginPostAction.startSession(request, student, 1200));
        when(request.getSession(false)).thenReturn(null);
        assertFalse(LoginPostAction.startSession(request, student, 1200));
        verify(request, never()).changeSessionId();
        verify(request, never()).getSession();
        verify(session, never()).setAttribute(eq(Web.LOGIN_USER), any());
    }

    @Test void duplicateTokenAndConcurrentInvalidationAreRejected() {
        String token = CsrfTokens.ensure(session);
        when(request.getParameterValues(CsrfTokens.KEY)).thenReturn(new String[]{token, token}, new String[]{token});
        assertFalse(CsrfTokens.isValid(request));
        when(session.getAttribute(CsrfTokens.KEY)).thenThrow(new IllegalStateException());
        assertFalse(CsrfTokens.isValid(request));
    }
}
