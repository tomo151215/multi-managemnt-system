package jp.m.multi.dto.timetable;

import static org.junit.jupiter.api.Assertions.*;
import java.time.LocalDate;
import java.util.List;
import jp.m.multi.dto.timetable.TimetableDto.*;
import org.junit.jupiter.api.Test;

class AgendaTest {
    @Test void combinesEveryAppointmentWithLessonsAndRetainsTiesAndUnknownTimes() {
        var date = LocalDate.of(2026, 12, 16);
        var early = new Appointment(date, "08:00", null, "企業", "FINAL", null, 1, "08:00", "");
        var overlap = new Appointment(date, "09:00〜10:00", null, "商事", "WRITTEN", null, 2, "09:00", "10:00");
        var first = new Lesson("1限", "09:00", "10:00", "NORMAL", "英語", "", "", "", "", true, null);
        var tbd = new Lesson("未定", null, null, "EVENT", "行事", "", "", "", "", true, null);
        var day = new Day(date, "OPEN", 2, null, List.of(), List.of(tbd, first), null, List.of(overlap, early));
        var agenda = day.agenda();
        assertEquals(4, agenda.size());
        assertSame(early, agenda.get(0).appointment());
        assertEquals("", agenda.get(0).endsAt());
        assertSame(first, agenda.get(1).lesson());
        assertSame(overlap, agenda.get(2).appointment());
        assertSame(tbd, agenda.getLast().lesson());
    }
}
