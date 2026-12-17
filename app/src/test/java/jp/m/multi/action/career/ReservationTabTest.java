package jp.m.multi.action.career;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.action.Action;
import jp.m.multi.config.AppContext;
import jp.m.multi.dto.auth.AccountType;
import jp.m.multi.dto.auth.LoginUserDto;
import jp.m.multi.dto.career.Career.Rooms;
import jp.m.multi.dto.career.Career.Week;
import jp.m.multi.service.career.BookingService;
import jp.m.multi.util.Web;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ReservationTabTest {
    private final HttpServletRequest request = mock(HttpServletRequest.class);
    private final HttpServletResponse response = mock(HttpServletResponse.class);
    private final BookingService bookings = mock(BookingService.class);
    private final RequestDispatcher view = mock(RequestDispatcher.class);

    private LoginUserDto login(AccountType role, String tab) {
        var actor = mock(LoginUserDto.class);
        when(actor.getAccountType()).thenReturn(role);
        var session = mock(HttpSession.class);
        when(session.getAttribute(Web.LOGIN_USER)).thenReturn(actor);
        when(request.getSession(false)).thenReturn(session);
        when(request.getSession()).thenReturn(session);
        var context = mock(ServletContext.class);
        var app = mock(AppContext.class);
        when(request.getServletContext()).thenReturn(context);
        when(context.getAttribute(AppContext.KEY)).thenReturn(app);
        when(app.getBookingService()).thenReturn(bookings);
        when(request.getParameterMap()).thenReturn(Map.of("tab", new String[]{tab}));
        when(request.getHeader("HX-Request")).thenReturn("true");
        return actor;
    }

    @ParameterizedTest
    @CsvSource({
        "STAFF, teacher-reservation, STAFF_ONLY, overview",
        "STUDENT, reservations, STUDENT_ONLY, applications"
    })
    void selectedTabSurvivesThePageSwap(AccountType role, String tab, AccessLevel level, String content)
            throws Exception {
        var actor = login(role, tab);
        var day = LocalDate.of(2026, 4, 6);
        var rooms = new Rooms(day, "", List.of(), List.of(), List.of());
        var week = new Week(day, List.of(), List.of(), 0);
        when(bookings.load(actor, null, "")).thenReturn(rooms);
        when(bookings.week(actor, day, 0)).thenReturn(week);
        when(request.getRequestDispatcher("/WEB-INF/views/layout/page.jsp")).thenReturn(view);
        Action action = role == AccountType.STAFF ? new OverviewGetAction() : new ApplicationsGetAction();

        assertEquals(level, action.getAccessLevel());
        action.execute(request, response);

        verify(request).setAttribute("careerTab", tab);
        verify(request).setAttribute("activeTab", tab);
        verify(request).setAttribute("activeMenu", "career");
        verify(request).setAttribute("bookingWeek", week);
        verify(request).setAttribute("pageContentView", "/WEB-INF/views/career/" + content + ".jsp");
        verify(view).forward(request, response);
    }

    @ParameterizedTest
    @CsvSource({
        "STAFF, reservations, 400",
        "STUDENT, teacher-reservation, 400",
        "STUDENT, reservations, 403"
    })
    void disallowsOtherRoleOrStudentLookupBeforeLoadingBookings(AccountType role, String tab, int status)
            throws Exception {
        login(role, tab);
        if (status == 403) when(request.getParameterValues("student")).thenReturn(new String[]{"1"});
        when(request.getRequestDispatcher("/WEB-INF/views/error/error.jsp")).thenReturn(view);

        CareerPage.show(request, response);

        verify(response).setStatus(status);
        verify(view).forward(request, response);
        verifyNoInteractions(bookings);
    }
}
