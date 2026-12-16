package jp.m.multi.util;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;

class FailureLogTest {
    private final HttpServletRequest request = mock(HttpServletRequest.class);
    private final HttpServletResponse response = mock(HttpServletResponse.class);
    private final ServletContext context = mock(ServletContext.class);

    @Test void logsCauseTypeAndApplicationLocationWithoutDriverTextOrParameterValues() {
        var error = new ServletException("secret", new SQLException("secret", "23000", 1062));
        String summary = FailureLog.summary(error);
        assertTrue(summary.contains("SQLException SQLState=23000 code=1062"));
        assertTrue(summary.contains("jp.m.multi.util.FailureLogTest."));
        assertFalse(summary.contains("secret"));
        assertFalse(FailureLog.summary(new SQLException("secret", "08\nsecret")).contains("secret"));
    }

    @Test void committedResponseDoesNotPassTheOriginalExceptionToContainerLogs() {
        when(request.getServletContext()).thenReturn(context);
        when(response.isCommitted()).thenReturn(true);
        var failure = new SQLException("secret", "08001");
        var thrown = assertThrows(ServletException.class, () -> Web.internalError(request, response, failure));
        assertNull(thrown.getCause());
        assertFalse(thrown.getMessage().contains("secret"));
        verify(context).log(contains("SQLState=08001"));
        verify(request, never()).getRequestDispatcher(anyString());
    }

    @Test void databaseUnavailableRemainsDistinctAndErrorPageFailureIsAlsoSanitized() throws Exception {
        var dispatcher = mock(RequestDispatcher.class);
        when(request.getServletContext()).thenReturn(context);
        when(request.getRequestDispatcher(anyString())).thenReturn(dispatcher);
        doThrow(new ServletException("secret")).when(dispatcher).forward(request, response);
        var failure = new SQLException("secret", "08001");
        var thrown = assertThrows(ServletException.class, () -> Web.internalError(request, response, failure));
        verify(response).setStatus(503);
        verify(context, times(2)).log(argThat(message -> !message.contains("secret")));
        assertNull(thrown.getCause());
    }
}
