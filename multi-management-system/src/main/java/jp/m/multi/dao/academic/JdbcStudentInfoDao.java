package jp.m.multi.dao.academic;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import jp.m.multi.dto.academic.StudentInfoDto.Membership;
import jp.m.multi.dto.academic.StudentInfoDto.Profile;
import jp.m.multi.dto.academic.StudentInfoDto.Qualification;

public final class JdbcStudentInfoDao implements StudentInfoDao {
    @Override
    public Profile profile(Connection c, long student, long account) throws SQLException {
        String sql = """
                SELECT s.student_number, CONCAT_WS(' ',s.family_name,s.given_name) AS name,
                       CONCAT_WS(' ',s.family_name_kana,s.given_name_kana) AS kana,
                       s.birth_date,s.gender,s.phone,a.school_email,s.contact_email,
                       s.postal_code,s.address,s.address_kana,s.photo_key,x.exit_on,x.exit_kind
                FROM student s JOIN account a USING(account_id)
                LEFT JOIN student_exit x USING(student_id)
                WHERE s.student_id=? AND a.account_id=? AND a.is_active=1 AND s.is_active=1
                """;
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setLong(1, student);
            st.setLong(2, account);
            try (ResultSet r = st.executeQuery()) {
                if (!r.next()) return null;
                return new Profile(r.getString("student_number"), r.getString("name"), r.getString("kana"),
                        r.getObject("birth_date", LocalDate.class), r.getString("gender"), r.getString("phone"),
                        r.getString("school_email"), r.getString("contact_email"), r.getString("postal_code"),
                        r.getString("address"), r.getString("address_kana"), r.getString("photo_key"), r.getObject("exit_on", LocalDate.class),
                        r.getString("exit_kind"));
            }
        }
    }

    @Override
    public List<Membership> memberships(Connection c, long student, LocalDate today) throws SQLException {
        String sql = """
                SELECT t.year_no,t.term_no,t.starts_on,t.ends_on,m.status_code,ac.department_name,
                       ac.course_name,ac.grade_level,ac.class_name,tc.enrollment_ready,tc.timetable_ready,
                       (SELECT CONCAT_WS(' ',s.family_name,s.given_name)
                        FROM homeroom_assignment h JOIN staff s USING(staff_id)
                        WHERE h.class_id=ac.class_id AND h.starts_on <= LEAST(t.ends_on,
                            GREATEST(t.starts_on,LEAST(?,COALESCE(x.exit_on,t.ends_on))))
                        ORDER BY h.starts_on DESC LIMIT 1) AS teacher
                FROM student_membership m JOIN school_term t USING(term_id)
                JOIN term_curriculum tc ON tc.term_curriculum_id=m.term_curriculum_id
                JOIN annual_curriculum ac ON ac.curriculum_id=tc.curriculum_id
                LEFT JOIN student_exit x ON x.student_id=m.student_id
                WHERE m.student_id=? ORDER BY t.year_no DESC,t.term_no
                """;
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setObject(1, today);
            st.setLong(2, student);
            try (ResultSet r = st.executeQuery()) {
                List<Membership> rows = new ArrayList<>();
                while (r.next()) {
                    rows.add(new Membership(r.getInt("year_no"), r.getInt("term_no"),
                            r.getObject("starts_on", LocalDate.class), r.getObject("ends_on", LocalDate.class),
                            r.getString("status_code"), r.getString("department_name"), r.getString("course_name"),
                            r.getInt("grade_level"), r.getString("class_name"), r.getString("teacher"),
                            r.getBoolean("enrollment_ready"), r.getBoolean("timetable_ready")));
                }
                return rows;
            }
        }
    }

    @Override
    public List<Qualification> qualifications(Connection c, long student) throws SQLException {
        String sql = """
                SELECT q.qualification_name,a.attempt_no,a.exam_date,a.result_code,a.acquired_on,
                       a.expiry_kind,a.expires_on,a.remarks
                FROM qualification_attempt a JOIN qualification q USING(qualification_id)
                WHERE a.student_id=? ORDER BY a.exam_date DESC,a.attempt_id DESC
                """;
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setLong(1, student);
            try (ResultSet r = st.executeQuery()) {
                List<Qualification> rows = new ArrayList<>();
                while (r.next()) {
                    rows.add(new Qualification(r.getString("qualification_name"), r.getInt("attempt_no"),
                            r.getObject("exam_date", LocalDate.class), r.getString("result_code"),
                            r.getObject("acquired_on", LocalDate.class), r.getString("expiry_kind"),
                            r.getObject("expires_on", LocalDate.class), r.getString("remarks")));
                }
                return rows;
            }
        }
    }
}
