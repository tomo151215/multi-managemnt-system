package jp.m.multi.dao.attendance;

import com.google.gson.Gson;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import jp.m.multi.dto.attendance.AttendancePage.*;

public final class AttendanceDao {
    private static final Gson JSON = new Gson();

    public String dayKind(Connection c, LocalDate date) throws SQLException {
        try (var st = c.prepareStatement("SELECT day_kind FROM school_calendar WHERE day_date=?")) {
            st.setObject(1, date);
            try (ResultSet r = st.executeQuery()) {
                return r.next() ? r.getString(1) : "UNSET";
            }
        }
    }

    public List<Lesson> lessons(Connection c, LocalDate date) throws SQLException {
        String sql = """
                SELECT l.lesson_id,l.row_version,t.term_no,l.period_name,l.starts_at,l.ends_at,
                       COALESCE(l.event_name,l.subject_name) AS title,l.staff_name,l.staff_id,
                       ac.course_name,ac.class_name,l.room_name,l.layout_id,l.event_id,
                       (SELECT COUNT(*) FROM lesson_student ls WHERE ls.lesson_id=l.lesson_id) AS people,
                       (SELECT COUNT(*) FROM attendance a WHERE a.lesson_id=l.lesson_id) AS saved,
                       l.confirmed_at IS NOT NULL AS confirmed,done.lesson_id IS NOT NULL AS completed
                FROM lesson l JOIN school_calendar d ON d.day_date=l.day_date AND d.day_kind='OPEN'
                JOIN term_curriculum tc ON tc.term_curriculum_id=l.term_curriculum_id
                JOIN school_term t ON t.term_id=tc.term_id
                JOIN annual_curriculum ac ON ac.curriculum_id=tc.curriculum_id
                LEFT JOIN completed_lesson done ON done.lesson_id=l.lesson_id
                WHERE l.day_date=? ORDER BY l.starts_at,ac.course_name,ac.class_name,l.lesson_id
                """;
        List<Lesson> result = new ArrayList<>();
        try (var st = c.prepareStatement(sql)) {
            st.setObject(1, date);
            try (ResultSet r = st.executeQuery()) {
                while (r.next()) {
                    result.add(new Lesson(r.getLong("lesson_id"), r.getLong("row_version"), r.getInt("term_no"),
                            r.getString("period_name"), r.getString("starts_at"), r.getString("ends_at"),
                            r.getString("title"), r.getString("staff_name"), r.getLong("staff_id"),
                            r.getString("course_name"), r.getString("class_name"), r.getString("room_name"),
                            r.getLong("layout_id"), r.getLong("event_id"), r.getInt("people"), r.getInt("saved"),
                            r.getBoolean("confirmed"), r.getBoolean("completed")));
                }
            }
        }
        return result;
    }

    // 確定済みの直近の時限のみを候補の継承元にする。席の有無にかかわらず授業対象者が起点。
    public List<Pupil> roster(Connection c, long lesson) throws SQLException {
        String sql = """
                SELECT s.student_id,s.student_number,CONCAT_WS(' ',s.family_name,s.given_name) AS name,
                       ls.row_no,ls.col_no,a.attendance_code,COALESCE(n.whole_day_code,p.notice_code) AS notice,
                       (SELECT a0.attendance_code FROM attendance a0
                        JOIN completed_lesson done ON done.lesson_id=a0.lesson_id
                        JOIN lesson l0 ON l0.lesson_id=done.lesson_id
                        WHERE a0.student_id=ls.student_id AND l0.day_date=l.day_date AND l0.starts_at<l.starts_at
                        ORDER BY l0.starts_at DESC LIMIT 1) AS previous_code
                FROM lesson_student ls JOIN lesson l ON l.lesson_id=ls.lesson_id
                JOIN student s ON s.student_id=ls.student_id
                LEFT JOIN attendance a ON a.lesson_id=l.lesson_id AND a.student_id=ls.student_id
                LEFT JOIN notice_day n ON n.day_date=l.day_date AND n.student_id=ls.student_id
                LEFT JOIN notice_period p ON p.day_date=l.day_date AND p.student_id=ls.student_id AND p.period_id=l.period_id
                WHERE ls.lesson_id=? ORDER BY s.student_number
                """;
        List<Pupil> result = new ArrayList<>();
        try (var st = c.prepareStatement(sql)) {
            st.setLong(1, lesson);
            try (ResultSet r = st.executeQuery()) {
                while (r.next()) result.add(new Pupil(student(r), r.getInt("row_no"), r.getInt("col_no"),
                        r.getString("attendance_code"), r.getString("notice"), r.getString("previous_code")));
            }
        }
        return result;
    }

    public List<Position> positions(Connection c, long layout) throws SQLException {
        String sql = "SELECT row_no,col_no,is_usable FROM seat_position WHERE layout_id=? ORDER BY row_no,col_no";
        List<Position> result = new ArrayList<>();
        try (var st = c.prepareStatement(sql)) {
            st.setLong(1, layout);
            try (ResultSet r = st.executeQuery()) {
                while (r.next()) result.add(new Position(r.getInt(1), r.getInt(2), r.getBoolean(3)));
            }
        }
        return result;
    }

    /** 手続き内で対象授業をID順にロックし、版・全員分を再検証して一括コミットする。 */
    public void confirm(Connection c, List<Confirmation> lessons, boolean overwrite) throws SQLException {
        try (var st = c.prepareStatement("CALL confirm_attendance(?,?)")) {
            st.setString(1, JSON.toJson(lessons));
            st.setBoolean(2, overwrite);
            st.execute();
        }
    }

    static Student student(ResultSet r) throws SQLException {
        return new Student(r.getLong("student_id"), r.getString("student_number"), r.getString("name"));
    }
}
