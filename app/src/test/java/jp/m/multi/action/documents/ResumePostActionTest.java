package jp.m.multi.action.documents;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.junit.jupiter.api.Test;

class ResumePostActionTest {
    private static final String ROW = "[\"0\",\"0\",\"EDUCATION\",\"2026\",\"4\",\"情報科 入学\",false]";

    @Test
    void acceptsMultipleRowsAndPreservesBigintAndRemoval() {
        String json = "[" + (ROW + ",").repeat(8)
                + "[\"9007199254740993\",\"5\",\"WORK\",\"\",\"\",\"\",true]]";
        var rows = ResumePostAction.parseEntries(json);
        assertEquals(9, rows.size());
        assertEquals("情報科 入学", rows.getFirst().content());
        assertEquals(9007199254740993L, rows.getLast().id());
        assertTrue(rows.getLast().remove());
        assertNull(rows.getLast().year());
    }

    @Test
    void rejectsMalformedIncompleteAndDuplicateInputs() {
        for (String json : List.of("null", "[[]]", "[{}]", "[[0,0]]", "[[", "[]false",
                "[" + ROW.replace("false", "null") + "]", "[" + ROW.replace("false", "false,1") + "]")) {
            assertThrows(IllegalArgumentException.class, () -> ResumePostAction.parseEntries(json));
        }
        var request = mock(HttpServletRequest.class);
        when(request.getParameterValues("entriesJson")).thenReturn(new String[] {"[]", "[]"});
        assertThrows(IllegalArgumentException.class, () -> ResumePostAction.entries(request));
        when(request.getParameterValues("entriesJson")).thenReturn(new String[] {"[]"});
        when(request.getParameterValues("entryId")).thenReturn(new String[] {"0"});
        assertThrows(IllegalArgumentException.class, () -> ResumePostAction.entries(request));
    }
}
