package jp.m.multi.action;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.HashMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CreateTokenTest {
    private final HttpSession session=mock(HttpSession.class);
    private final HttpServletRequest request=mock(HttpServletRequest.class);
    private final HashMap<String,Object> data=new HashMap<>();

    @BeforeEach void setup() {
        when(request.getSession()).thenReturn(session);
        when(session.getAttribute(anyString())).thenAnswer(call -> data.get(call.getArgument(0)));
        doAnswer(call -> data.put(call.getArgument(0),call.getArgument(1)))
                .when(session).setAttribute(anyString(),any());
        doAnswer(call -> data.put("token",call.getArgument(1)))
                .when(request).setAttribute(eq("createToken"),any());
    }

    private String open(String operation,long owner) {
        CreateToken.issue(request,operation,owner);
        return (String)data.get("token");
    }

    private void submit(String operation,long owner,String... tokens) {
        when(request.getParameterValues("createToken")).thenReturn(tokens);
        CreateToken.consume(request,operation,owner);
    }

    @Test void independentTabsAndRedisplayedFormsWorkOnceEach() {
        var first=open("resume",31);
        var second=open("resume",31);
        assertNotEquals(first,second);
        submit("resume",31,first);
        assertThrows(IllegalArgumentException.class,()->submit("resume",31,first));
        var retry=open("resume",31);
        submit("resume",31,retry);
        submit("resume",31,second);
    }

    @Test void tokenIsBoundToOneOperationOwnerAndSession() {
        var token=open("office",8);
        assertThrows(IllegalArgumentException.class,()->submit("office",9,token));
        assertThrows(IllegalArgumentException.class,()->submit("resume",8,token));
        assertThrows(IllegalArgumentException.class,()->submit("office",8,token,token));
        assertThrows(IllegalArgumentException.class,()->submit("office",8));
        submit("office",8,token);
        var next=open("company",0);
        data.clear();
        assertThrows(IllegalArgumentException.class,()->submit("company",0,next));
    }
}
