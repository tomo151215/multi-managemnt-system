package jp.m.multi.action.settings;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import jakarta.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import jp.m.multi.action.AccessLevel;
import jp.m.multi.dto.settings.Setup.Term;
import org.junit.jupiter.api.Test;

class EnrollmentContextTest {
    private final List<Term> terms=List.of(new Term(61,2028,1),new Term(62,2028,2),
            new Term(45,2027,1),new Term(46,2027,2));

    private HttpServletRequest request(Map<String,String[]> fields) {
        var request=mock(HttpServletRequest.class);
        when(request.getParameterMap()).thenReturn(fields);
        when(request.getParameterValues(anyString())).thenAnswer(call->fields.get(call.getArgument(0)));
        return request;
    }

    @Test void enrollmentStaysWithinSelectedSchoolYear() {
        assertEquals(AccessLevel.STAFF_ONLY,new EnrollmentGetAction().getAccessLevel());
        assertEquals(AccessLevel.STAFF_ONLY,new EnrollmentPostAction().getAccessLevel());
        var view=request(Map.of("year",new String[]{"2027"}));
        assertEquals(45,EnrollmentContext.parse(view,terms,false).term().id());
        assertEquals(46,EnrollmentContext.select(terms,2027,46).id());
        assertThrows(IllegalArgumentException.class,()->EnrollmentContext.select(terms,2027,61));
        assertThrows(IllegalArgumentException.class,()->EnrollmentContext.select(terms,2026,0));
    }

    @Test void saveRequiresExplicitYearTermAndConfirmation() {
        var fields=new HashMap<String,String[]>();
        fields.put("year",new String[]{"2027"});
        fields.put("term",new String[]{"46"});
        fields.put("student",new String[]{"12"});
        fields.put("course",new String[]{"15"});
        fields.put("status",new String[]{"ENROLLED"});
        fields.put("q",new String[]{"A&B"});
        fields.put("page",new String[]{"2"});
        var req=request(fields);
        assertThrows(IllegalArgumentException.class,()->EnrollmentContext.parse(req,terms,true));
        fields.put("confirmed",new String[]{"yes"});
        var context=EnrollmentContext.parse(req,terms,true);
        assertEquals(2,context.search().term());
        assertEquals("/app/settings/enrollment?year=2027&term=46&student=12&page=2&q=A%26B",context.studentUrl());
        fields.put("year",new String[]{"2027","2028"});
        assertThrows(IllegalArgumentException.class,()->EnrollmentContext.parse(req,terms,true));
        fields.remove("year");
        assertThrows(IllegalArgumentException.class,()->EnrollmentContext.parse(req,terms,true));
        fields.put("year",new String[]{"2027"});
        fields.remove("term");
        assertThrows(IllegalArgumentException.class,()->EnrollmentContext.parse(req,terms,true));
    }

    @Test void unknownFieldsAndRepeatedElectivesAreRejected() {
        var req=request(Map.of("target",new String[]{"2"}));
        assertThrows(IllegalArgumentException.class,()->EnrollmentContext.parse(req,terms,false));
        assertEquals(Set.of(),EnrollmentPostAction.electives(null));
        assertEquals(Set.of(3L,8L),EnrollmentPostAction.electives(new String[]{"3","8"}));
        assertThrows(IllegalArgumentException.class,()->EnrollmentPostAction.electives(new String[]{"8","08"}));
        assertThrows(IllegalArgumentException.class,()->EnrollmentPostAction.electives(new String[]{"0"}));
    }
}
