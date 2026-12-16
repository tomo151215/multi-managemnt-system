package jp.m.multi.dao.academic;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import jp.m.multi.dto.academic.StudentDirectoryDto;
import jp.m.multi.dto.academic.AttendanceOutlook.Target;
import jp.m.multi.dto.academic.StudentDirectoryFilter;
import jp.m.multi.dto.academic.StudentInfoDto.Membership;
import jp.m.multi.dto.academic.StudentInfoDto.Profile;
import jp.m.multi.dto.academic.StudentInfoDto.Qualification;
import jp.m.multi.dto.academic.StudentInfoDto.QualificationName;
import jp.m.multi.dto.academic.QualificationEdit;
import jp.m.multi.dto.academic.StudentEdit;
import jp.m.multi.dto.academic.StudentInfoDto.Editor;
import jp.m.multi.dao.Jdbc;
import jp.m.multi.dto.academic.StudentInfoDto.CareerDigest;

public final class JdbcStudentInfoDao implements StudentInfoDao {
    @Override
    public CareerDigest careerDigest(Connection c, long student) throws SQLException {
        return Jdbc.query(c, """
                SELECT totals.applications,n.application_id,n.company_name,DATE_FORMAT(n.starts_at,'%m/%d %H:%i')
                FROM (SELECT COUNT(*) applications FROM job_application a WHERE a.student_id=?
                      AND EXISTS (SELECT 1 FROM application_progress p WHERE p.application_id=a.application_id)) totals
                LEFT JOIN (SELECT a.application_id,co.company_name,d.starts_at
                           FROM job_application a JOIN selection_step d USING(application_id)
                           JOIN company co USING(company_id)
                           WHERE a.student_id=? AND d.starts_at>=CURRENT_TIMESTAMP AND d.state_code='PLANNED'
                           ORDER BY d.starts_at,d.selection_id LIMIT 1) n ON TRUE
                """, r -> new CareerDigest(r.getInt(1), r.getObject(2, Long.class), r.getString(3), r.getString(4)),
                student, student).getFirst();
    }

    @Override
    public Profile profile(Connection c, long student, long account) throws SQLException {
        return readProfile(c, student, account);
    }

    @Override
    public Profile profileForStaff(Connection c, long student) throws SQLException {
        // 停止はログインの制限。過年度の個票は学校の保存期間中、参照できる。
        return readProfile(c, student, null);
    }

    private Profile readProfile(Connection c, long student, Long ownAccount) throws SQLException {
        String sql = """
                SELECT s.student_number, CONCAT_WS(' ',s.family_name,s.given_name) AS name,
                       CONCAT_WS(' ',s.family_name_kana,s.given_name_kana) AS kana,
                       s.birth_date,s.gender,s.phone,a.school_email,s.contact_email,
                       s.postal_code,s.address,s.address_kana,s.photo_key,x.exit_on,x.exit_kind,s.is_active AND a.is_active AS active
                FROM student s JOIN account a USING(account_id)
                LEFT JOIN student_exit x USING(student_id)
                WHERE s.student_id=?
                """ + (ownAccount == null ? "" : " AND a.account_id=? AND a.is_active=1 AND s.is_active=1");
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setLong(1, student);
            if (ownAccount != null) st.setLong(2, ownAccount);
            try (ResultSet r = st.executeQuery()) {
                if (!r.next()) return null;
                return new Profile(r.getString("student_number"), r.getString("name"), r.getString("kana"),
                        r.getObject("birth_date", LocalDate.class), r.getString("gender"), r.getString("phone"),
                        r.getString("school_email"), r.getString("contact_email"), r.getString("postal_code"),
                        r.getString("address"), r.getString("address_kana"), r.getString("photo_key"), r.getObject("exit_on", LocalDate.class),
                        r.getString("exit_kind"), r.getBoolean("active"));
            }
        }
    }

    @Override
    public Editor editor(Connection c, long student) throws SQLException {
        return Jdbc.query(c, """
                SELECT s.account_id,s.is_active AND a.is_active,s.row_version,s.family_name,s.given_name,
                       s.family_name_kana,s.given_name_kana,x.row_version
                FROM student s JOIN account a USING(account_id) LEFT JOIN student_exit x USING(student_id)
                WHERE s.student_id=?
                """, r -> new Editor(r.getLong(1), r.getBoolean(2), r.getLong(3), r.getString(4),
                        r.getString(5), r.getString(6), r.getString(7), r.getObject(8, Long.class)),
                student).stream().findFirst().orElse(null);
    }

    @Override
    public int updatePhoto(Connection c, long student, long version, String photoKey) throws SQLException {
        return Jdbc.update(c, "UPDATE student SET photo_key=?, row_version=row_version+1 WHERE student_id=? AND row_version=?",
                photoKey, student, version);
    }

    @Override
    public int updateProfile(Connection c, StudentEdit e) throws SQLException {
        return Jdbc.update(c, """
                UPDATE student SET family_name=?,given_name=?,family_name_kana=?,given_name_kana=?,
                    birth_date=?,gender=?,phone=?,contact_email=?,postal_code=?,address=?,address_kana=?,
                    row_version=row_version+1
                WHERE student_id=? AND row_version=?
                """, e.family(), e.given(), e.familyKana(), e.givenKana(), e.birthDate(), e.gender(),
                e.phone(), e.contactEmail(), e.postalCode(), e.address(), e.addressKana(), e.student(), e.version());
    }

    @Override
    public int lockForExit(Connection c, long student, long version) throws SQLException {
        // 個票の読取り後に別の教職員が生徒情報を更新していたら異動も取り消す。
        return Jdbc.update(c, """
                UPDATE student s JOIN account a USING(account_id)
                SET s.row_version=s.row_version+1
                WHERE s.student_id=? AND s.row_version=? AND s.is_active=1 AND a.is_active=1
                """, student, version);
    }

    @Override
    public boolean hasLaterRecords(Connection c, long student, LocalDate date) throws SQLException {
        return !Jdbc.query(c, """
                SELECT 1 FROM student_membership m JOIN school_term t USING(term_id)
                WHERE m.student_id=? AND t.starts_on>=? LIMIT 1 FOR SHARE
                """, r -> true, student, date).isEmpty()
                || !Jdbc.query(c, """
                SELECT 1 FROM notice_day WHERE student_id=? AND day_date>=? LIMIT 1 FOR SHARE
                """, r -> true, student, date).isEmpty()
                || !Jdbc.query(c, """
                SELECT 1 FROM job_application j LEFT JOIN selection_step s USING(application_id)
                LEFT JOIN school_booking b USING(selection_id)
                WHERE j.student_id=? AND (b.day_date>=? OR s.starts_at>=? OR s.ends_at>? OR j.opened_on>=?)
                LIMIT 1 FOR SHARE
                """, r -> true, student, date, date.atStartOfDay(), date.atStartOfDay(), date).isEmpty()
                || !Jdbc.query(c, """
                SELECT 1 FROM job_application j JOIN application_progress p USING(application_id)
                WHERE j.student_id=? AND p.recorded_at>=? LIMIT 1 FOR SHARE
                """, r -> true, student, date.atStartOfDay()).isEmpty()
                || !Jdbc.query(c, """
                SELECT 1 FROM qualification_attempt WHERE student_id=? AND (exam_date>=? OR acquired_on>=?)
                LIMIT 1 FOR SHARE
                """, r -> true, student, date, date).isEmpty();
    }

    @Override
    public void insertExit(Connection c, long student, LocalDate date, String kind) throws SQLException {
        Jdbc.update(c, "INSERT INTO student_exit(student_id,exit_on,exit_kind) VALUES (?,?,?)", student, date, kind);
        // 未実績の授業は本人だけ名簿から外す。確定・入力済みは授業ロック下で拒否し異動も戻す。
        new EnrollmentDao().adjustRosters(c, student, null, date);
    }

    @Override
    public int updateExit(Connection c, long student, LocalDate date, String kind, long version) throws SQLException {
        var previous = Jdbc.query(c, "SELECT exit_on FROM student_exit WHERE student_id=? AND row_version=? FOR UPDATE",
                r -> r.getObject(1, LocalDate.class), student, version);
        if (previous.isEmpty()) return 0;
        int updated = Jdbc.update(c, """
                UPDATE student_exit SET exit_on=?, exit_kind=?, row_version=row_version+1
                WHERE student_id=? AND row_version=?
                """, date, kind, student, version);
        if (updated == 1) new EnrollmentDao().adjustRosters(c, student, previous.getFirst(), date);
        return updated;
    }

    @Override
    public String schoolName(Connection c) throws SQLException {
        return Jdbc.query(c, "SELECT school_name FROM school_setting WHERE setting_id=1",
                r -> r.getString(1)).stream().findFirst().orElse("");
    }

    @Override
    public List<Integer> schoolYears(Connection c) throws SQLException {
        try (PreparedStatement st = c.prepareStatement("SELECT year_no FROM school_year ORDER BY year_no DESC");
                ResultSet r = st.executeQuery()) {
            List<Integer> years = new ArrayList<>();
            while (r.next()) years.add(r.getInt(1));
            return years;
        }
    }

    @Override
    public List<StudentDirectoryDto.Row> students(Connection c, long staff, int year, LocalDate today,
            StudentDirectoryFilter filter) throws SQLException {
        return directory(c, staff, year, today, filter, true,
                r -> new StudentDirectoryDto.Row(r.getLong("student_id"), r.getString("student_number"),
                        r.getString("name"), r.getString("kana"), r.getString("recipient"), r.getInt("term_no"),
                        r.getString("department_name"), r.getString("course_name"), r.getInt("grade_level"),
                        r.getString("class_name"), r.getString("teacher"), r.getString("status_code")));
    }

    @Override
    public List<Target> outlookTargets(Connection c, long staff, int year, LocalDate today,
            StudentDirectoryFilter filter) throws SQLException {
        return directory(c, staff, year, today, filter, false, r -> new Target(r.getLong("student_id"),
                r.getString("student_number"), r.getString("name"), r.getString("class_name"),
                r.getObject("exit_on", LocalDate.class)));
    }

    private <T> List<T> directory(Connection c, long staff, int year, LocalDate today,
            StudentDirectoryFilter filter, boolean paginate, Jdbc.Reader<T> reader) throws SQLException {
        // 要件 2.1・3.1。学期未指定では基準日前の直近の所属、開始前なら先頭の所属を採用する。
        // 所属未登録・停止済みでも全体検索から個票に進める。担当絞り込みは最新の交代日の判定後に行う。
        String order = switch (filter.sort()) {
            case "kana" -> "s.family_name_kana,s.given_name_kana,s.student_number";
            case "class" -> "ac.class_name IS NULL,ac.grade_level,ac.class_name,s.student_number";
            default -> "s.student_number";
        };
        String sql = """
                WITH affiliations AS (
                    SELECT m.student_id,m.term_curriculum_id,m.status_code,t.term_no,t.starts_on,t.ends_on,
                           ROW_NUMBER() OVER (PARTITION BY m.student_id ORDER BY
                               CASE WHEN t.starts_on <= ? THEN t.starts_on END DESC,t.starts_on) AS priority_no
                    FROM student_membership m JOIN school_term t USING(term_id)
                    WHERE t.year_no=? AND (?=0 OR t.term_no=?)
                )
                SELECT s.student_id,s.student_number,x.exit_on,CONCAT_WS(' ',s.family_name,s.given_name) AS name,
                       CONCAT_WS(' ',s.family_name_kana,s.given_name_kana) AS kana,
                       COALESCE(NULLIF(TRIM(s.contact_email),''),acc.school_email) AS recipient,
                       m.term_no,ac.department_name,ac.course_name,ac.grade_level,ac.class_name,
                       CASE WHEN h.staff_id IS NOT NULL THEN CONCAT_WS(' ',h.family_name,h.given_name) END AS teacher,
                       CASE WHEN x.exit_on<=? THEN x.exit_kind
                            WHEN m.student_id IS NULL THEN 'UNASSIGNED'
                            WHEN m.starts_on>? THEN 'UPCOMING' ELSE m.status_code END AS status_code
                FROM student s JOIN account acc ON acc.account_id=s.account_id
                LEFT JOIN student_exit x USING(student_id)
                LEFT JOIN affiliations m ON m.student_id=s.student_id AND m.priority_no=1
                LEFT JOIN term_curriculum tc ON tc.term_curriculum_id=m.term_curriculum_id
                LEFT JOIN annual_curriculum ac ON ac.curriculum_id=tc.curriculum_id
                LEFT JOIN staff h ON h.staff_id=(
                    SELECT ha.staff_id FROM homeroom_assignment ha
                    WHERE ha.class_id=ac.class_id AND ha.starts_on<=LEAST(m.ends_on,
                        GREATEST(m.starts_on,LEAST(?,COALESCE(x.exit_on,m.ends_on))))
                    ORDER BY ha.starts_on DESC LIMIT 1)
                WHERE (?='all' OR h.staff_id=?)
                  AND LOCATE(?, CONCAT_WS(' ',s.student_number,CONCAT(s.family_name,s.given_name),
                      CONCAT(s.family_name_kana,s.given_name_kana),ac.department_name,ac.course_name,ac.class_name))>0
                """ + (paginate ? "" : """
                  AND EXISTS (SELECT 1 FROM affiliations target WHERE target.student_id=s.student_id
                              AND target.status_code='ENROLLED')
                """) + " ORDER BY " + order + (paginate ? " LIMIT ? OFFSET ?" : "");
        try (PreparedStatement st = c.prepareStatement(sql)) {
            LocalDate yearEnd = LocalDate.of(year + 1, 3, 31);
            st.setObject(1, today);
            st.setInt(2, year);
            st.setInt(3, filter.term());
            st.setInt(4, filter.term());
            st.setObject(5, today.isBefore(yearEnd) ? today : yearEnd);
            st.setObject(6, today);
            st.setObject(7, today);
            st.setString(8, filter.scope());
            st.setLong(9, staff);
            st.setString(10, filter.query().replace(" ", "").replace("　", ""));
            if (paginate) {
                st.setInt(11, StudentDirectoryFilter.PAGE_SIZE + 1);
                st.setInt(12, (filter.page() - 1) * StudentDirectoryFilter.PAGE_SIZE);
            }
            try (ResultSet r = st.executeQuery()) {
                List<T> rows = new ArrayList<>();
                while (r.next()) rows.add(reader.read(r));
                return rows;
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
    public List<Integer> qualificationYears(Connection c, long student) throws SQLException {
        return Jdbc.query(c, """
                SELECT DISTINCT YEAR(exam_date) - (MONTH(exam_date)<4)
                FROM qualification_attempt WHERE student_id=?
                """, r -> r.getInt(1), student);
    }

    @Override
    public List<Qualification> qualifications(Connection c, long student) throws SQLException {
        String sql = """
                SELECT q.qualification_name,a.attempt_no,a.exam_date,a.result_code,a.acquired_on,
                       a.expiry_kind,a.expires_on,a.remarks,a.attempt_id,a.qualification_id,a.row_version,a.original_checked
                FROM qualification_attempt a JOIN qualification q USING(qualification_id)
                WHERE a.student_id=? ORDER BY a.exam_date DESC,a.attempt_id DESC
                """;
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setLong(1, student);
            try (ResultSet r = st.executeQuery()) {
                List<Qualification> rows = new ArrayList<>();
                while (r.next()) {
                    rows.add(new Qualification(r.getString("qualification_name"), r.getLong("attempt_no"),
                            r.getObject("exam_date", LocalDate.class), r.getString("result_code"),
                            r.getObject("acquired_on", LocalDate.class), r.getString("expiry_kind"),
                            r.getObject("expires_on", LocalDate.class), r.getString("remarks"),
                            r.getLong("attempt_id"), r.getLong("qualification_id"), r.getLong("row_version"),
                            r.getBoolean("original_checked")));
                }
                return rows;
            }
        }
    }

    @Override
    public List<QualificationName> qualificationNames(Connection c) throws SQLException {
        return Jdbc.query(c, """
                SELECT qualification_id,qualification_name FROM qualification ORDER BY qualification_name,qualification_id
                """, r -> new QualificationName(r.getLong(1), r.getString(2)));
    }

    @Override
    public int saveQualification(Connection c, QualificationEdit e) throws SQLException {
        // 卒業・退学の登録と同じ生徒行を先にロックする。異動前の記録は後から訂正できる。
        if (Jdbc.query(c, """
                SELECT s.student_id FROM student s LEFT JOIN student_exit x USING(student_id)
                WHERE s.student_id=? AND (x.exit_on IS NULL OR x.exit_on>?) FOR UPDATE
                """, r -> true, e.student(), e.acquired() == null ? e.exam() : e.acquired()).isEmpty()) {
            throw new IllegalArgumentException("生徒の登録と、受験日・取得日が卒業・退学日より前かを確認してください。");
        }
        if (e.id() == null) {
            return Jdbc.update(c, """
                    INSERT INTO qualification_attempt(student_id,qualification_id,attempt_no,exam_date,result_code,
                        original_checked,acquired_on,expiry_kind,expires_on,remarks)
                    VALUES (?,?,?,?,?,?,?,?,?,?)
                    """, e.student(), e.qualification(), e.attempt(), e.exam(), e.result(), e.checked(),
                    e.acquired(), e.expiry(), e.expires(), e.remarks());
        }
        return Jdbc.update(c, """
                UPDATE qualification_attempt SET exam_date=?,result_code=?,original_checked=?,acquired_on=?,
                    expiry_kind=?,expires_on=?,remarks=?,row_version=row_version+1
                WHERE attempt_id=? AND student_id=? AND qualification_id=? AND attempt_no=? AND row_version=?
                """, e.exam(), e.result(), e.checked(), e.acquired(), e.expiry(), e.expires(), e.remarks(),
                e.id(), e.student(), e.qualification(), e.attempt(), e.version());
    }
}
