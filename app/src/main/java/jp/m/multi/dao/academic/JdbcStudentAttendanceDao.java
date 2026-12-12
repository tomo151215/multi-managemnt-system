package jp.m.multi.dao.academic;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import jp.m.multi.dto.academic.AttendanceDto.Lesson;
import jp.m.multi.dto.academic.StudentInfoFilter;

public final class JdbcStudentAttendanceDao implements StudentAttendanceDao {
    // 本人の履修・対象授業を起点にする。completed_lesson は全員分確定した授業に限定される。
    private static final String LESSONS = """
             FROM enrollment e JOIN school_term t ON t.term_id=e.term_id
             JOIN subject_offering o ON o.offering_id=e.offering_id
             JOIN lesson l ON l.offering_id=e.offering_id
             JOIN lesson_student mine ON mine.lesson_id=l.lesson_id AND mine.student_id=e.student_id
             JOIN school_day d ON d.day_date=l.day_date AND d.day_kind='OPEN'
             LEFT JOIN completed_lesson done ON done.lesson_id=l.lesson_id
             LEFT JOIN attendance a ON a.lesson_id=done.lesson_id AND a.student_id=e.student_id
             WHERE e.student_id=? AND t.year_no=?
            """;

    @Override
    public List<Count> counts(Connection c, long student, int year, LocalDate today) throws SQLException {
        String sql = """
                SELECT o.subject_id,t.term_no,
                       CASE WHEN l.day_date<=? THEN a.attendance_code END AS confirmed_status,
                       (o.subject_kind='SUBJECT' AND l.lesson_kind IN ('NORMAL','EVENT')) AS countable,
                       COUNT(*) AS lessons
                """ + LESSONS + """
                 GROUP BY o.subject_id,t.term_no,confirmed_status,countable
                """;
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setObject(1, today);
            st.setLong(2, student);
            st.setInt(3, year);
            try (ResultSet r = st.executeQuery()) {
                List<Count> rows = new ArrayList<>();
                while (r.next()) {
                    rows.add(new Count(r.getLong("subject_id"), r.getInt("term_no"),
                            r.getString("confirmed_status"), r.getBoolean("countable"), r.getInt("lessons")));
                }
                return rows;
            }
        }
    }

    @Override
    public List<Lesson> history(Connection c, long student, int year, LocalDate today, StudentInfoFilter filter)
            throws SQLException {
        String sql = """
                SELECT l.day_date,l.period_name,l.subject_name,l.event_name,l.lesson_kind,a.attendance_code,
                       CASE WHEN done.lesson_id IS NOT NULL THEN
                           done.counts_as_period AND a.attendance_code IN ('PRESENT','EXCUSED') END AS credit
                """ + LESSONS + (filter.date() == null ? " AND l.day_date<=? " : " AND l.day_date=? ") + """
                 AND (?=0 OR t.term_no=?) AND (?='all' OR COALESCE(a.attendance_code,'UNCONFIRMED')=?)
                 ORDER BY l.day_date DESC,l.starts_at,l.lesson_id LIMIT ? OFFSET ?
                """;
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setLong(1, student);
            st.setInt(2, year);
            st.setObject(3, filter.date() == null ? today : filter.date());
            st.setInt(4, filter.term());
            st.setInt(5, filter.term());
            st.setString(6, filter.attendance());
            st.setString(7, filter.attendance());
            st.setInt(8, StudentInfoFilter.PAGE_SIZE + 1);
            st.setInt(9, (filter.page() - 1) * StudentInfoFilter.PAGE_SIZE);
            try (ResultSet r = st.executeQuery()) {
                List<Lesson> rows = new ArrayList<>();
                while (r.next()) {
                    rows.add(new Lesson(r.getObject("day_date", LocalDate.class), r.getString("period_name"),
                            r.getString("subject_name"), r.getString("event_name"), r.getString("lesson_kind"),
                            r.getString("attendance_code"), r.getObject("credit", Integer.class)));
                }
                return rows;
            }
        }
    }

    @Override
    public List<Plan> plans(Connection c, long student, int year, LocalDate nextMonday, LocalDate until)
            throws SQLException {
        String sql = StudentCourseSql.FOR_STUDENT + """
                SELECT s.*,w.valid_from,w.valid_to,
                       (SELECT COUNT(*) FROM weekly_placement p WHERE p.template_id=w.template_id
                           AND p.offering_id=s.enrolled) AS periods,
                       (SELECT COUNT(*) FROM forecast_week f WHERE f.template_id=w.template_id
                           AND f.week_start>=? AND f.week_start<=DATE_SUB(?,INTERVAL 6 DAY)) AS registered_weeks,
                       (SELECT COUNT(*) FROM forecast_week f WHERE f.template_id=w.template_id AND f.is_teaching=1
                           AND f.week_start>=? AND f.week_start<=DATE_SUB(?,INTERVAL 6 DAY)) AS teaching_weeks
                FROM slots s LEFT JOIN weekly_template w
                    ON s.enrolled IS NOT NULL AND w.term_curriculum_id=s.term_curriculum_id
                ORDER BY s.subject_id,s.term_no,w.valid_from
                """;
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setInt(1, year);
            st.setLong(2, student);
            st.setLong(3, student);
            st.setObject(4, nextMonday);
            st.setObject(5, until);
            st.setObject(6, nextMonday);
            st.setObject(7, until);
            try (ResultSet r = st.executeQuery()) {
                List<Plan> rows = new ArrayList<>();
                while (r.next()) {
                    rows.add(new Plan(r.getLong("subject_id"), r.getString("subject_name"), r.getInt("term_no"),
                            r.getObject("starts_on", LocalDate.class), r.getObject("ends_on", LocalDate.class),
                            r.getObject("enrolled") != null, r.getBoolean("ready"), r.getBoolean("timetable_ready"),
                            r.getObject("valid_from", LocalDate.class), r.getObject("valid_to", LocalDate.class),
                            r.getInt("periods"), r.getInt("teaching_weeks"), r.getInt("registered_weeks")));
                }
                return rows;
            }
        }
    }
}
