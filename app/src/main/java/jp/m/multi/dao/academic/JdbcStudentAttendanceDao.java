package jp.m.multi.dao.academic;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Collections;
import jp.m.multi.dto.academic.AttendanceDto.Lesson;
import jp.m.multi.dto.academic.StudentInfoFilter;
import jp.m.multi.dao.Jdbc;

public final class JdbcStudentAttendanceDao implements StudentAttendanceDao {
    // 本人の履修・対象授業を起点にする。completed_lesson は全員分確定した授業に限定される。
    private static final String LESSONS = """
             FROM enrollment e JOIN school_term t ON t.term_id=e.term_id
             JOIN subject_offering o ON o.offering_id=e.offering_id
             JOIN lesson l ON l.offering_id=e.offering_id
             JOIN lesson_student mine ON mine.lesson_id=l.lesson_id AND mine.student_id=e.student_id
             JOIN %s d ON d.day_date=l.day_date
             LEFT JOIN completed_lesson done ON done.lesson_id=l.lesson_id
             LEFT JOIN attendance a ON a.lesson_id=done.lesson_id AND a.student_id=e.student_id
             WHERE e.student_id IN (%s) AND t.year_no=?
            """;

    private static String lessonRows(List<Long> ids) {
        // 全校集計で祝休日関数を生徒×時限ごとに再実行しない。DISTINCT で年度の開校日を先に確定する。
        String days = ids.size() == 1
                ? "(SELECT day_date FROM school_calendar WHERE day_kind='OPEN')"
                : "(SELECT DISTINCT day_date FROM school_calendar WHERE year_no=? AND day_kind='OPEN')";
        return LESSONS.formatted(days, placeholders(ids));
    }

    @Override
    public List<PeriodTotal> totals(Connection c, long student, LocalDate from, LocalDate through, LocalDate today)
            throws SQLException {
        // 対象期間に履修した科目を起点にし、試験・HR の出欠件数と認定対象の授業数を分ける。
        return Jdbc.query(c, """
                WITH facts AS (
                    SELECT done.offering_id,a.attendance_code,done.counts_as_period
                    FROM completed_lesson done JOIN attendance a USING(lesson_id)
                    JOIN school_calendar d ON d.day_date=done.day_date AND d.day_kind='OPEN'
                    WHERE a.student_id=? AND done.day_date BETWEEN ? AND LEAST(?,?)
                )
                SELECT t.year_no,sub.subject_name,
                       COUNT(IF(f.counts_as_period,1,NULL)) AS total,
                       COUNT(IF(f.counts_as_period AND f.attendance_code IN ('PRESENT','EXCUSED'),1,NULL)) AS credit,
                       COUNT(IF(f.attendance_code='LATE',1,NULL)),COUNT(IF(f.attendance_code='EARLY',1,NULL)),
                       COUNT(IF(f.attendance_code='ABSENT',1,NULL)),COUNT(IF(f.attendance_code='EXCUSED',1,NULL))
                FROM enrollment e JOIN school_term t ON t.term_id=e.term_id
                JOIN subject_offering o ON o.offering_id=e.offering_id
                JOIN annual_subject sub ON sub.subject_id=o.subject_id AND sub.curriculum_id=o.curriculum_id
                LEFT JOIN facts f ON f.offering_id=e.offering_id
                WHERE e.student_id=? AND t.starts_on<=? AND t.ends_on>=?
                GROUP BY t.year_no,o.subject_id,sub.subject_name ORDER BY t.year_no,sub.subject_name,o.subject_id
                """, row -> new PeriodTotal(row.getInt(1), row.getString(2), row.getInt(3), row.getInt(4),
                        row.getInt(5), row.getInt(6), row.getInt(7), row.getInt(8)),
                student, from, through, today, student, through, from);
    }

    @Override
    public List<Count> counts(Connection c, long student, int year, LocalDate today) throws SQLException {
        return batchCounts(c, List.of(student), year, today).getOrDefault(student, List.of());
    }

    @Override
    public Map<Long,List<Count>> batchCounts(Connection c, List<Long> ids, int year, LocalDate today) throws SQLException {
        String sql = """
                SELECT e.student_id,o.subject_id,t.term_no,
                       CASE WHEN l.day_date<=? THEN a.attendance_code END AS confirmed_status,
                       (o.subject_kind='SUBJECT' AND l.lesson_kind IN ('NORMAL','EVENT')) AS countable,
                       COUNT(*) AS lessons,
                       MAX(TIMESTAMP(l.day_date,l.ends_at)>CURRENT_TIMESTAMP) AS unfinished
                """ + lessonRows(ids) + """
                 GROUP BY e.student_id,o.subject_id,t.term_no,confirmed_status,countable
                """;
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setObject(1, today);
            int index = 2;
            if (ids.size() > 1) st.setInt(index++, year);
            for (long id : ids) st.setLong(index++, id);
            st.setInt(index, year);
            try (ResultSet r = st.executeQuery()) {
                Map<Long,List<Count>> rows = new HashMap<>();
                while (r.next()) {
                    rows.computeIfAbsent(r.getLong("student_id"), ignored -> new ArrayList<>())
                            .add(new Count(r.getLong("subject_id"), r.getInt("term_no"),
                            r.getString("confirmed_status"), r.getBoolean("countable"), r.getInt("lessons"),
                            r.getBoolean("unfinished")));
                }
                return rows;
            }
        }
    }

    @Override
    public List<Lesson> activity(Connection c, long student, int year, LocalDate today) throws SQLException {
        // 履歴のページ・絞り込みとは独立した年度の実績。確定前の入力値は表示しない。
        return Jdbc.query(c, """
                SELECT l.day_date,l.period_name,l.subject_name,l.event_name,l.lesson_kind,a.attendance_code,
                       LEFT(l.starts_at,5),LEFT(l.ends_at,5),
                       CASE WHEN done.lesson_id IS NOT NULL THEN
                           done.counts_as_period AND a.attendance_code IN ('PRESENT','EXCUSED') END AS credit
                """ + lessonRows(List.of(student)) + " AND l.day_date<=? ORDER BY l.day_date,l.starts_at,l.lesson_id",
                r -> new Lesson(r.getObject(1, LocalDate.class), r.getString(2), r.getString(3), r.getString(4),
                        r.getString(5), r.getString(6), r.getObject("credit", Integer.class),
                        r.getString(7), r.getString(8)), student, year, today);
    }

    @Override
    public List<Lesson> history(Connection c, long student, int year, LocalDate today, StudentInfoFilter filter)
            throws SQLException {
        String sql = """
                SELECT l.day_date,l.period_name,l.subject_name,l.event_name,l.lesson_kind,a.attendance_code,
                       CASE WHEN done.lesson_id IS NOT NULL THEN
                           done.counts_as_period AND a.attendance_code IN ('PRESENT','EXCUSED') END AS credit
                """ + lessonRows(List.of(student)) + (filter.date() == null ? " AND l.day_date<=? " : " AND l.day_date=? ") + """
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
                            r.getString("attendance_code"), r.getObject("credit", Integer.class), null, null));
                }
                return rows;
            }
        }
    }

    @Override
    public List<Plan> plans(Connection c, long student, int year, LocalDate nextMonday, LocalDate until)
            throws SQLException {
        return batchPlans(c, List.of(student), year, nextMonday, until).getOrDefault(student, List.of());
    }

    private static String placeholders(List<Long> ids) {
        if (ids.isEmpty()) throw new IllegalArgumentException("対象者を指定してください。");
        return String.join(",", Collections.nCopies(ids.size(), "?"));
    }

    @Override
    public Map<Long,List<Plan>> batchPlans(Connection c, List<Long> ids, int year, LocalDate nextMonday, LocalDate until)
            throws SQLException {
        String sql = StudentCourseSql.FOR_ATTENDANCE.formatted(placeholders(ids)) + """
                SELECT s.*,w.valid_from,w.valid_to,
                       (SELECT COUNT(*) FROM weekly_placement p WHERE p.template_id=w.template_id
                           AND p.offering_id=s.enrolled) AS periods,
                       (SELECT COUNT(*) FROM forecast_week f WHERE f.template_id=w.template_id
                           AND f.week_start>=? AND f.week_start<=DATE_SUB(LEAST(?,COALESCE(s.exit_on - INTERVAL 1 DAY,s.ends_on)),INTERVAL 6 DAY)) AS registered_weeks,
                       (SELECT COUNT(*) FROM forecast_week f WHERE f.template_id=w.template_id AND f.is_teaching=1
                           AND f.week_start>=? AND f.week_start<=DATE_SUB(LEAST(?,COALESCE(s.exit_on - INTERVAL 1 DAY,s.ends_on)),INTERVAL 6 DAY)) AS teaching_weeks
                FROM slots s LEFT JOIN weekly_template w
                    ON s.enrolled IS NOT NULL AND w.term_curriculum_id=s.term_curriculum_id
                ORDER BY s.student_id,s.subject_id,s.term_no,w.valid_from
                """;
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setInt(1, year);
            int index = 2;
            for (long id : ids) st.setLong(index++, id);
            st.setObject(index++, nextMonday);
            st.setObject(index++, until);
            st.setObject(index++, nextMonday);
            st.setObject(index, until);
            try (ResultSet r = st.executeQuery()) {
                Map<Long,List<Plan>> rows = new HashMap<>();
                while (r.next()) {
                    rows.computeIfAbsent(r.getLong("student_id"), ignored -> new ArrayList<>())
                            .add(new Plan(r.getLong("subject_id"), r.getString("subject_name"), r.getInt("term_no"),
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
