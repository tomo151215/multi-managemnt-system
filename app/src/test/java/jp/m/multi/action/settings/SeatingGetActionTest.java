package jp.m.multi.action.settings;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import jakarta.servlet.http.HttpSession;
import java.time.LocalDate;
import java.util.HashMap;
import jp.m.multi.action.settings.SeatingGetAction.Target;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SeatingGetActionTest {
    private final HttpSession session = mock(HttpSession.class);
    private final LocalDate date = LocalDate.of(2027,4,1);
    private final Target viewed = new Target(2027, 3, 1, 8, date);

    @BeforeEach void sessionAttributes() {
        var attributes = new HashMap<String,Object>();
        when(session.getAttribute(anyString())).thenAnswer(call -> attributes.get(call.getArgument(0)));
        doAnswer(call -> {
            attributes.put(call.getArgument(0),call.getArgument(1));
            return null;
        }).when(session).setAttribute(anyString(),any());
    }

    @Test void tabsCanBeSubmittedIndependentlyButNeverTwice() {
        String first = SeatingGetAction.issue(session,viewed);
        String second = SeatingGetAction.issue(session,new Target(2028,0,0,0,date.plusYears(1)));
        SeatingGetAction.consume(session,first,2027,3,1,8,date);
        SeatingGetAction.consume(session,second,2028,0,0,0,null);
        assertThrows(IllegalArgumentException.class, () -> SeatingGetAction.consume(session,first,2027,3,1,8,date));
        assertThrows(IllegalArgumentException.class, () -> SeatingGetAction.consume(session,second,2028,0,0,0,null));
    }

    @Test void changingYearPlanRevisionLayoutOrDateRequiresRedisplay() {
        for (var edited : new Target[]{new Target(2028,3,1,8,date), new Target(2027,2,1,8,date),
                new Target(2027,3,2,8,date), new Target(2027,3,1,9,date), new Target(2027,3,1,8,date.plusDays(1))}) {
            String token = SeatingGetAction.issue(session,viewed);
            assertThrows(IllegalArgumentException.class, () -> SeatingGetAction.consume(session,token,
                    edited.year(),edited.plan(),edited.version(),edited.layout(),edited.date()));
        }
        String token = SeatingGetAction.issue(session,new Target(2027,0,0,0,date));
        assertThrows(IllegalArgumentException.class, () -> SeatingGetAction.consume(session,token,2028,0,0,0,null));
    }
}
