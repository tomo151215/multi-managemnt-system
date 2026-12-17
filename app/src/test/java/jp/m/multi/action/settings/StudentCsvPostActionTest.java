package jp.m.multi.action.settings;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.CreateToken;
import jp.m.multi.dto.settings.StudentCsv;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class StudentCsvPostActionTest {
    @Test
    void onlyStaffMayAccessPageTemplateAndBothPosts() {
        assertEquals(AccessLevel.STAFF_ONLY, new StudentCsvGetAction().getAccessLevel());
        assertEquals(AccessLevel.STAFF_ONLY, new StudentCsvPostAction().getAccessLevel());
    }

    @Test
    void confirmationRejectsMalformedOrOversizePayloads() {
        assertThrows(IllegalArgumentException.class, () -> StudentCsvPostAction.decode(null));
        assertThrows(IllegalArgumentException.class, () -> StudentCsvPostAction.decode(""));
        assertThrows(IllegalArgumentException.class, () -> StudentCsvPostAction.decode("/?"));
        var encoder = Base64.getEncoder();
        assertThrows(IllegalArgumentException.class, () ->
                StudentCsvPostAction.decode(encoder.encodeToString(new byte[StudentCsv.MAX_BYTES + 1])));
        byte[] max = new byte[StudentCsv.MAX_BYTES];
        assertArrayEquals(max, StudentCsvPostAction.decode(encoder.encodeToString(max)));
    }

    @Test
    void tokenIsBoundToTheOperatorAndExactUploadAndCannotBeReused() {
        var request = mock(HttpServletRequest.class);
        var session = mock(HttpSession.class);
        var attributes = new HashMap<String, Object>();
        when(request.getSession()).thenReturn(session);
        when(session.getAttribute(anyString())).thenAnswer(call -> attributes.get(call.getArgument(0)));
        doAnswer(call -> attributes.put(call.getArgument(0), call.getArgument(1)))
                .when(session).setAttribute(anyString(), any());
        byte[] bytes = new byte[64];
        new SecureRandom().nextBytes(bytes);
        String operation = StudentCsvPostAction.operation(bytes);
        CreateToken.issue(request, operation, 1L);
        var token = ArgumentCaptor.forClass(String.class);
        verify(request).setAttribute(eq("createToken"), token.capture());
        when(request.getParameterValues("createToken")).thenReturn(new String[] {token.getValue()});
        bytes[0] ^= 1;
        assertThrows(IllegalArgumentException.class, () ->
                CreateToken.consume(request, StudentCsvPostAction.operation(bytes), 1L));
        assertThrows(IllegalArgumentException.class, () -> CreateToken.consume(request, operation, 2L));
        CreateToken.consume(request, operation, 1L);
        assertThrows(IllegalArgumentException.class, () -> CreateToken.consume(request, operation, 1L));
    }
}
