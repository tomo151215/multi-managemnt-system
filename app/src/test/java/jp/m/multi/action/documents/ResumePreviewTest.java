package jp.m.multi.action.documents;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDate;
import java.util.HashMap;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ResumePreviewTest {
    @Test void requiresSuccessfulPreviewAndExplicitConfirmationForTheSameOwnerVersionAndDay() {
        var session=mock(HttpSession.class);
        var request=mock(HttpServletRequest.class);
        var data=new HashMap<String,Object>();
        when(request.getSession()).thenReturn(session);
        when(session.getAttribute(anyString())).thenAnswer(call -> data.get(call.getArgument(0)));
        doAnswer(call -> data.put(call.getArgument(0),call.getArgument(1)))
                .when(session).setAttribute(anyString(),any());
        var date=LocalDate.of(2026,12,15);
        var preview=new ResumePreview(10,21,2,date);
        when(request.getParameterValues("version")).thenReturn(new String[]{"2"});
        when(request.getParameterValues("date")).thenReturn(new String[]{date.toString()});
        when(request.getParameterValues("confirmed")).thenReturn(new String[]{"1"});
        assertFalse(preview.confirmed(request));
        preview.remember(request);
        new ResumePreview(11,22,2,date).remember(request);
        assertTrue(preview.confirmed(request));
        assertFalse(new ResumePreview(11,21,2,date).confirmed(request));
        when(request.getParameterValues("confirmed")).thenReturn(null);
        assertFalse(preview.confirmed(request));
        when(request.getParameterValues("confirmed")).thenReturn(new String[]{"1"});
        when(request.getParameterValues("version")).thenReturn(new String[]{"3"});
        assertFalse(new ResumePreview(10,21,3,date).confirmed(request));
        when(request.getParameterValues("version")).thenReturn(new String[]{"2"});
        when(request.getParameterValues("date")).thenReturn(new String[]{date.plusDays(1).toString()});
        assertFalse(new ResumePreview(10,21,2,date.plusDays(1)).confirmed(request));
    }
}
