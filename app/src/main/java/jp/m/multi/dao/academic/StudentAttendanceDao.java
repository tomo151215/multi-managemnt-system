package jp.m.multi.dao.academic;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import jp.m.multi.dto.academic.AttendanceDto.Lesson;
import jp.m.multi.dto.academic.StudentInfoFilter;

public interface StudentAttendanceDao {
    record Count(long subject, int term, String status, boolean countable, int lessons, boolean unfinished) {
        public Count(long subject, int term, String status, boolean countable, int lessons) {
            this(subject, term, status, countable, lessons, false);
        }
    }
    record PeriodTotal(int year, String subject, int total, int credited, int late, int early, int absent, int excused) { }
    record Plan(long subject, String name, int term, LocalDate start, LocalDate end, boolean enrolled,
            boolean enrollmentReady, boolean timetableReady, LocalDate validFrom, LocalDate validTo,
            int periods, int teachingWeeks, int registeredWeeks) { }

    List<Count> counts(Connection c, long student, int year, LocalDate today) throws SQLException;
    Map<Long,List<Count>> batchCounts(Connection c, List<Long> ids, int year, LocalDate today) throws SQLException;
    Map<Long,List<Plan>> batchPlans(Connection c, List<Long> ids, int year, LocalDate monday, LocalDate end)
            throws SQLException;
    List<PeriodTotal> totals(Connection c, long student, LocalDate from, LocalDate through, LocalDate today) throws SQLException;
    List<Lesson> activity(Connection c, long student, int year, LocalDate today) throws SQLException;
    List<Lesson> history(Connection c, long student, int year, LocalDate today, StudentInfoFilter filter)
            throws SQLException;
    List<Plan> plans(Connection c, long student, int year, LocalDate nextMonday, LocalDate until)
            throws SQLException;
}
