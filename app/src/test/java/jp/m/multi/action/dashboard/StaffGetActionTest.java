package jp.m.multi.action.dashboard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.Map;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.settings.AccountRegistration;
import jp.m.multi.dto.settings.StaffProfile;
import jp.m.multi.dto.timetable.TimetableFilter;
import jp.m.multi.service.settings.AccountAdminService;
import jp.m.multi.service.timetable.TimetableService;
import jp.m.multi.util.Web;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class StaffGetActionTest {
    private final StaffGetAction action = new StaffGetAction();
    private final HttpServletRequest request = mock(HttpServletRequest.class);
    private final HttpServletResponse response = mock(HttpServletResponse.class);

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"all", "mine"})
    void scopesOnlyTodaysLessonsAndUsesSessionAccount(String scope) throws Exception {
        assertEquals(AccessLevel.STAFF_ONLY, action.getAccessLevel());
        var context = mock(ServletContext.class);
        var app = mock(AppContext.class);
        var accounts = mock(AccountAdminService.class);
        var timetable = mock(TimetableService.class);
        var session = mock(HttpSession.class);
        var actor = mock(LoginUserDto.class);
        var profile = mock(StaffProfile.class);
        var basic = mock(AccountRegistration.class);
        when(request.getParameterMap()).thenReturn(scope == null ? Map.of() : Map.of("scope", new String[]{scope}));
        when(request.getSession(false)).thenReturn(session);
        when(request.getSession()).thenReturn(session);
        when(session.getAttribute(Web.LOGIN_USER)).thenReturn(actor);
        when(actor.getAccountId()).thenReturn(17L);
        when(request.getServletContext()).thenReturn(context);
        when(context.getAttribute(AppContext.KEY)).thenReturn(app);
        when(app.getAccountAdminService()).thenReturn(accounts);
        when(accounts.staffProfile(actor, 17L)).thenReturn(profile);
        when(profile.basic()).thenReturn(basic);
        when(app.getTimetableService()).thenReturn(timetable);
        when(request.getRequestDispatcher("/WEB-INF/views/layout/dashboard.jsp")).thenReturn(mock(RequestDispatcher.class));

        action.execute(request, response);

        verify(request).setAttribute("staffCard", basic);
        verify(timetable).load(actor, new TimetableFilter("day", null, scope == null ? "mine" : scope));
        verify(request).setAttribute("pageContentView", "/WEB-INF/views/dashboard/staff.jsp");
    }

    @Test
    void rejectsOtherIdentitiesDatesAndAmbiguousFiltersBeforeDatabaseAccess() throws Exception {
        for (var params : java.util.List.of(
                Map.of("staff", new String[]{"1"}),
                Map.of("date", new String[]{"2020-01-01"}),
                Map.of("scope", new String[]{"mine", "all"}),
                Map.of("scope", new String[]{"invalid"}))) {
            when(request.getParameterMap()).thenReturn(params);
            when(request.getRequestDispatcher("/WEB-INF/views/error/error.jsp")).thenReturn(mock(RequestDispatcher.class));
            action.execute(request, response);
        }
        verify(response, times(4)).setStatus(400);
        verify(request, never()).getServletContext();
    }
}
