package jp.m.multi.dao.academic;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import jp.m.multi.dto.academic.AttendanceDto.Lesson;
import jp.m.multi.dto.academic.StudentInfoFilter;

public interface StudentAttendanceDao {
    record Count(long subject, int term, String status, boolean countable, int lessons) { }
    record Plan(long subject, String name, int term, LocalDate start, LocalDate end, boolean enrolled,
            boolean enrollmentReady, boolean timetableReady, LocalDate validFrom, LocalDate validTo,
            int periods, int teachingWeeks, int registeredWeeks) { }

    List<Count> counts(Connection c, long student, int year, LocalDate today) throws SQLException;
    List<Lesson> history(Connection c, long student, int year, LocalDate today, StudentInfoFilter filter)
            throws SQLException;
    List<Plan> plans(Connection c, long student, int year, LocalDate nextMonday, LocalDate until)
            throws SQLException;
}
