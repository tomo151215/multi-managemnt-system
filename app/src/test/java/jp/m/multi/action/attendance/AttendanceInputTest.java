package jp.m.multi.action.attendance;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class AttendanceInputTest {
    @Test
    void duplicateStudentOrPeriodRejectsEntireRequest() {
        assertThrows(IllegalArgumentException.class,
                () -> new AttendanceInput(Map.of("m_11_1", new String[]{"ABSENT", "PRESENT"})));
        assertThrows(IllegalArgumentException.class,
                () -> new AttendanceInput(Map.of("period_1", new String[]{"ABSENT", "EARLY"})));
    }

    @Test
    void disallowsMultipleRepresentationsOfStudentId() {
        var input = new AttendanceInput(Map.of("m_11_01", new String[]{"PRESENT"}));
        assertThrows(IllegalArgumentException.class, input::submission);
    }
}
