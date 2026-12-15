package jp.m.multi.action.timetable;

import static org.mockito.Mockito.*;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.timetable.TimetableDto;
import jp.m.multi.dto.timetable.TimetableFilter;
import jp.m.multi.service.timetable.TimetableService;
import jp.m.multi.util.Web;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class IndexGetActionTest {
    @ParameterizedTest
    @CsvSource({
        "STUDENT, day,   dashboard-page,   false, layout/page,       timetable/student",
        "STUDENT, week,  student-schedule, false, timetable/student,",
        "STUDENT, day,   schedule-detail,  false, timetable/day,",
        "STUDENT, month, student-schedule, true,  layout/dashboard,  timetable/student",
        "STAFF,   week,  student-schedule, false, layout/page,       timetable/index",
        "STAFF,   day,   schedule-detail,  false, timetable/day,"
    })
    void selectsFragmentByRoleTargetAndHistory(AccountType role, String tab, String target,
            boolean restore, String view, String content) throws Exception {
        var request = mock(HttpServletRequest.class);
        var response = mock(HttpServletResponse.class);
        var session = mock(HttpSession.class);
        var context = mock(ServletContext.class);
        var app = mock(AppContext.class);
        var service = mock(TimetableService.class);
        var dispatcher = mock(RequestDispatcher.class);
        var actor = new LoginUserDto(1, 2, role, "テスト", "", 1, "");
        var today = LocalDate.of(2026, 4, 1);
        var schedule = new TimetableDto(tab, "mine", role == AccountType.STAFF, actor.getDisplayName(),
                today, today, null, null, List.of());
        when(request.getParameterMap()).thenReturn(Map.of("tab", new String[]{tab}));
        when(request.getHeader("HX-Request")).thenReturn("true");
        when(request.getHeader("HX-Target")).thenReturn(target);
        when(request.getHeader("HX-History-Restore-Request")).thenReturn(Boolean.toString(restore));
        when(request.getSession()).thenReturn(session);
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(Web.LOGIN_USER)).thenReturn(actor);
        when(request.getServletContext()).thenReturn(context);
        when(context.getAttribute(AppContext.KEY)).thenReturn(app);
        when(app.getTimetableService()).thenReturn(service);
        when(service.load(actor, new TimetableFilter(tab, null, "mine"))).thenReturn(schedule);
        when(request.getRequestDispatcher("/WEB-INF/views/" + view + ".jsp")).thenReturn(dispatcher);

        new IndexGetAction().execute(request, response);

        verify(dispatcher).forward(request, response);
        verify(request).setAttribute("schedule", schedule);
        verify(request).setAttribute("activeTab", tab);
        verify(response).addHeader("Vary", "HX-Target");
        verify(response).setHeader(eq("Cache-Control"), contains("no-store"));
        if (content != null) {
            verify(request).setAttribute("pageContentView", "/WEB-INF/views/" + content + ".jsp");
        }
    }
}
