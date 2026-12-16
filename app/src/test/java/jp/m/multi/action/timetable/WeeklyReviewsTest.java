package jp.m.multi.action.timetable;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import jakarta.servlet.http.HttpSession;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import jp.m.multi.dto.timetable.WeeklyPage.Edit;
import jp.m.multi.dto.timetable.WeeklyPage.Review;
import org.junit.jupiter.api.Test;

class WeeklyReviewsTest {
    @Test void savingAReplacementDoesNotImplyCancellationOrRestoration() {
        for (var action : List.of("RESTORE","CANCEL")) {
            assertThrows(IllegalArgumentException.class,()->ChangePostAction.display("SAVE",action));
            assertEquals(action,ChangePostAction.display(action,"NORMAL"));
        }
        assertEquals("EXAM",ChangePostAction.display("SAVE","EXAM"));
    }

    private static Review review(int weekday, String revision) {
        var edit=new Edit(1,2,3,"place",null,null,weekday,1,2,3,4,null,0,List.of());
        var start=LocalDate.of(2027,4,1);
        return new Review(edit,start,start.plusMonths(1),"選択授業",0,0,4,40,revision);
    }

    @Test void concurrentTabsCannotSubstituteOrRepeatAnotherChange() {
        var session=mock(HttpSession.class);
        var data=new HashMap<String,Object>();
        when(session.getAttribute(anyString())).thenAnswer(call -> data.get(call.getArgument(0)));
        doAnswer(call -> data.put(call.getArgument(0),call.getArgument(1)))
                .when(session).setAttribute(anyString(),any());
        var first=review(1,"monday");
        var second=review(2,"tuesday");
        WeeklyReviews.remember(session,first);
        WeeklyReviews.remember(session,second);
        assertEquals(first,WeeklyReviews.lookup(session,1,2,"monday",false));
        assertThrows(IllegalArgumentException.class,()->WeeklyReviews.lookup(session,1,3,"monday",true));
        assertEquals(first,WeeklyReviews.lookup(session,1,2,"monday",true));
        assertThrows(IllegalArgumentException.class,()->WeeklyReviews.lookup(session,1,2,"monday",true));
        assertEquals(second,WeeklyReviews.lookup(session,1,2,"tuesday",true));
    }
}
