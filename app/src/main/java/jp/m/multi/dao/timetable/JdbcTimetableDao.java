package jp.m.multi.dao.timetable;

import jp.m.multi.dto.timetable.TimetableDto.Appointment;
import jp.m.multi.dao.Jdbc;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import jp.m.multi.dto.timetable.TimetableDto.Item;
import jp.m.multi.dto.timetable.TimetableDto.Lesson;

/** 要件 2.3、3.2、4。日程・予定、課程の準備状況、授業を別に読む。 */
public final class JdbcTimetableDao {
    public record CalendarDay(String kind, int term, String holiday, List<Item> items) { }
    public record Setup(boolean leave, boolean exited, boolean curriculumMissing, boolean enrollmentMissing,
            boolean timetableMissing, boolean homeroomMissing) { }
    public record Slot(LocalDate date, Lesson lesson) { }

    /** 就活予定は本人または現在の担任に限定。授業の全コース表示とは独立した条件。 */
    public List<Appointment> appointments(Connection c, LocalDate from, LocalDate to, Long student, long actor)
            throws SQLException {
        String scope = student != null ? "a.student_id=?" : """
                EXISTS (SELECT 1 FROM student_membership m JOIN school_term t USING(term_id)
                     JOIN term_curriculum tc ON tc.term_curriculum_id=m.term_curriculum_id
                     JOIN annual_curriculum ac ON ac.curriculum_id=tc.curriculum_id
                     JOIN homeroom_assignment h ON h.class_id=ac.class_id
                     WHERE m.student_id=a.student_id AND CURRENT_DATE BETWEEN t.starts_on AND t.ends_on
                       AND h.staff_id=? AND h.starts_on<=CURRENT_DATE
                       AND NOT EXISTS(SELECT 1 FROM homeroom_assignment n WHERE n.class_id=h.class_id
                           AND n.starts_on>h.starts_on AND n.starts_on<=CURRENT_DATE)
                       AND NOT EXISTS(SELECT 1 FROM student_exit x WHERE x.student_id=m.student_id AND x.exit_on<=CURRENT_DATE))
                """;
        return Jdbc.query(c,"""
                SELECT DATE(d.starts_at),CONCAT(DATE_FORMAT(d.starts_at,'%H:%i'),
                    COALESCE(DATE_FORMAT(d.ends_at,IF(DATE(d.ends_at)=DATE(d.starts_at),'〜%H:%i','〜%m/%d %H:%i')),'')),
                    CONCAT(s.family_name,' ',s.given_name),b.company_name,
                    IF(d.selection_kind='OTHER',d.other_name,d.selection_kind),
                    COALESCE(r.room_name,d.venue_detail),a.application_id,
                    DATE_FORMAT(d.starts_at,'%H:%i'),
                    CASE WHEN d.ends_at IS NULL THEN ''
                         WHEN DATE(d.ends_at)>DATE(d.starts_at) THEN '24:00'
                         ELSE DATE_FORMAT(d.ends_at,'%H:%i') END
                FROM selection_step d JOIN job_application a USING(application_id)
                JOIN company b USING(company_id) JOIN student s USING(student_id)
                LEFT JOIN school_booking bk USING(selection_id) LEFT JOIN room r USING(room_id)
                WHERE d.starts_at>=? AND d.starts_at<? AND
                """+scope+" ORDER BY d.starts_at,d.selection_id",r -> new Appointment(
                r.getObject(1,LocalDate.class),r.getString(2),student==null?r.getString(3):null,
                r.getString(4),r.getString(5),r.getString(6),r.getLong(7),r.getString(8),r.getString(9)),
                from.atStartOfDay(),to.plusDays(1).atStartOfDay(),
                student==null?actor:student);
    }

    public Map<LocalDate, CalendarDay> calendar(Connection c, LocalDate start, LocalDate end) throws SQLException {
        String sql = """
                SELECT d.day_date,d.day_kind,d.holiday_name,t.term_no,i.item_id,i.row_version,i.item_kind,i.item_name
                FROM school_calendar d
                LEFT JOIN school_term t ON t.year_no=d.year_no AND d.day_date BETWEEN t.starts_on AND t.ends_on
                LEFT JOIN calendar_item i ON i.day_date=d.day_date
                WHERE d.day_date BETWEEN ? AND ? ORDER BY d.day_date,i.item_id
                """;
        Map<LocalDate, CalendarDay> result = new LinkedHashMap<>();
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setObject(1, start);
            st.setObject(2, end);
            try (ResultSet r = st.executeQuery()) {
                while (r.next()) {
                    LocalDate date = r.getObject("day_date", LocalDate.class);
                    if (!result.containsKey(date)) {
                        result.put(date, new CalendarDay(r.getString("day_kind"), r.getInt("term_no"), r.getString("holiday_name"), new ArrayList<>()));
                    }
                    if (r.getString("item_name") != null) {
                        result.get(date).items().add(new Item(r.getLong("item_id"), r.getLong("row_version"),
                                r.getString("item_kind"), r.getString("item_name")));
                    }
                }
            }
        }
        return result;
    }

    // 生徒の場合は本人の学期所属だけを検査。教職員は年度課程に対する学期課程の未登録も検出する。
    public Map<LocalDate, Setup> setup(Connection c, LocalDate start, LocalDate end, Long student) throws SQLException {
        String status = student == null ? "0 AS on_leave,0 AS exited," : """
                MAX(m.status_code='LEAVE') AS on_leave,MAX(x.exit_on <= d.day_date) AS exited,
                """;
        String curriculum = student == null ? """
                LEFT JOIN annual_curriculum ac ON ac.year_no=d.year_no
                LEFT JOIN term_curriculum tc ON tc.curriculum_id=ac.curriculum_id AND tc.term_id=t.term_id
                """ : """
                LEFT JOIN student_membership m ON m.term_id=t.term_id AND m.student_id=?
                LEFT JOIN student_exit x ON x.student_id=m.student_id
                LEFT JOIN term_curriculum tc ON tc.term_curriculum_id=m.term_curriculum_id
                LEFT JOIN annual_curriculum ac ON ac.curriculum_id=tc.curriculum_id
                """;
        String sql = "SELECT d.day_date," + status + """
                       MAX(tc.term_curriculum_id IS NULL) AS curriculum_missing,
                       MAX(tc.enrollment_ready=0) AS enrollment_missing,
                       MAX(tc.timetable_ready=0 OR w.template_id IS NULL) AS timetable_missing,
                       MAX(NOT EXISTS (SELECT 1 FROM homeroom_assignment h
                           WHERE h.class_id=ac.class_id AND h.starts_on<=d.day_date)) AS homeroom_missing
                FROM school_calendar d
                JOIN school_term t ON t.year_no=d.year_no AND d.day_date BETWEEN t.starts_on AND t.ends_on
                """ + curriculum + """
                LEFT JOIN weekly_template w ON w.term_curriculum_id=tc.term_curriculum_id
                    AND d.day_date BETWEEN w.valid_from AND w.valid_to
                WHERE d.day_date BETWEEN ? AND ? AND d.day_kind='OPEN' GROUP BY d.day_date
                """;
        Map<LocalDate, Setup> result = new LinkedHashMap<>();
        try (PreparedStatement st = c.prepareStatement(sql)) {
            int i = 1;
            if (student != null) st.setLong(i++, student);
            st.setObject(i++, start);
            st.setObject(i, end);
            try (ResultSet r = st.executeQuery()) {
                while (r.next()) {
                    result.put(r.getObject("day_date", LocalDate.class),
                            new Setup(r.getBoolean("on_leave"), r.getBoolean("exited"), r.getBoolean("curriculum_missing"),
                                    r.getBoolean("enrollment_missing"), r.getBoolean("timetable_missing"),
                                    r.getBoolean("homeroom_missing")));
                }
            }
        }
        return result;
    }

    // 実施枠は記録当時の表示を保持。未生成分だけ有効な週版と日別変更から予定を求める。
    // 並行選択を混同しないよう、取消・振替の判定には必ず変更元の配置IDを含める。
    private static final String LESSONS = """
            WITH open_days AS (
                SELECT day_date FROM school_calendar WHERE day_date BETWEEN ? AND ? AND day_kind='OPEN'
            ), plans AS (
                SELECT d.day_date,p.period_id,p.placement_id,'NORMAL' AS display_kind,NULL AS event_id
                FROM open_days d JOIN weekly_template w ON d.day_date BETWEEN w.valid_from AND w.valid_to
                JOIN weekly_placement p ON p.template_id=w.template_id AND p.weekday_no=WEEKDAY(d.day_date)+1
                WHERE NOT EXISTS (SELECT 1 FROM day_change x
                    WHERE x.day_date=d.day_date AND x.original_placement_id=p.placement_id)
                UNION ALL
                SELECT x.day_date,x.period_id,x.content_placement_id,x.display_kind,x.event_id
                FROM open_days d JOIN day_change x ON x.day_date=d.day_date WHERE x.action_code<>'CANCEL'
            ), slots AS (
                SELECT l.day_date,l.lesson_id,l.term_curriculum_id,l.offering_id,l.staff_id,
                       l.starts_at,l.ends_at,l.period_name,l.lesson_kind,l.subject_name,l.event_name,l.staff_name,l.room_name
                FROM open_days d JOIN lesson l ON l.day_date=d.day_date
                UNION ALL
                SELECT f.day_date,NULL,p.term_curriculum_id,p.offering_id,p.staff_id,
                       v.starts_at,v.ends_at,v.period_name,
                       IF(f.display_kind='NORMAL' AND o.subject_kind='HR','HR',f.display_kind),
                       a.subject_name,ev.event_name,CONCAT_WS(' ',s.family_name,s.given_name),r.room_name
                FROM plans f JOIN weekly_placement p ON p.placement_id=f.placement_id
                JOIN subject_offering o ON o.offering_id=p.offering_id
                JOIN annual_subject a ON a.curriculum_id=o.curriculum_id AND a.subject_id=o.subject_id
                JOIN staff s ON s.staff_id=p.staff_id JOIN room r ON r.room_id=p.room_id
                LEFT JOIN lesson_event ev ON ev.event_id=f.event_id
                LEFT JOIN period_version v ON v.period_id=f.period_id AND v.valid_from=(
                    SELECT MAX(pv.valid_from) FROM period_version pv
                    WHERE pv.period_id=f.period_id AND pv.valid_from<=f.day_date)
                WHERE NOT EXISTS (SELECT 1 FROM lesson l WHERE l.day_date=f.day_date
                    AND l.term_curriculum_id=p.term_curriculum_id AND l.period_id=f.period_id
                    AND l.placement_id=f.placement_id)
            )
            SELECT u.day_date,u.lesson_id IS NULL AS planned,u.period_name,
                   TIME_FORMAT(u.starts_at,'%H:%i:%s') AS start_time,TIME_FORMAT(u.ends_at,'%H:%i:%s') AS end_time,
                   u.lesson_kind,COALESCE(u.event_name,u.subject_name) AS title,u.staff_name,u.room_name,
                   ac.course_name,ac.class_name,/*attendance*/ AS attendance_code
            FROM slots u JOIN term_curriculum tc ON tc.term_curriculum_id=u.term_curriculum_id
            JOIN annual_curriculum ac ON ac.curriculum_id=tc.curriculum_id
            """;

    private static final String PERSONAL = """
            JOIN enrollment e ON e.offering_id=u.offering_id AND e.student_id=?
            LEFT JOIN completed_lesson done ON done.lesson_id=u.lesson_id
            LEFT JOIN attendance a ON a.lesson_id=done.lesson_id AND a.student_id=e.student_id
            LEFT JOIN student_exit x ON x.student_id=e.student_id
            WHERE (u.lesson_id IS NULL AND (x.exit_on IS NULL OR u.day_date<x.exit_on))
                OR EXISTS (SELECT 1 FROM lesson_student ls WHERE ls.lesson_id=u.lesson_id AND ls.student_id=e.student_id)
            """;

    public List<Slot> lessons(Connection c, LocalDate start, LocalDate end, Long student, Long teacher)
            throws SQLException {
        String restriction = student != null ? PERSONAL : teacher != null ? " WHERE u.staff_id=? " : "";
        String sql = LESSONS.replace("/*attendance*/", student == null ? "NULL" : "a.attendance_code") + restriction + " ORDER BY u.day_date,u.starts_at,ac.course_name,ac.class_name,title,u.lesson_id";
        List<Slot> result = new ArrayList<>();
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setObject(1, start);
            st.setObject(2, end);
            if (student != null) st.setLong(3, student);
            else if (teacher != null) st.setLong(3, teacher);
            try (ResultSet r = st.executeQuery()) {
                while (r.next()) {
                    var lesson = new Lesson(r.getString("period_name"), time(r, "start_time"), time(r, "end_time"),
                            r.getString("lesson_kind"), r.getString("title"), r.getString("staff_name"),
                            r.getString("room_name"), r.getString("course_name"), r.getString("class_name"),
                            r.getBoolean("planned"), r.getString("attendance_code"));
                    result.add(new Slot(r.getObject("day_date", LocalDate.class), lesson));
                }
            }
        }
        return result;
    }

    // DBML の終了時刻は 24:00:00 も許容するため、LocalTime に変換しない。
    private static String time(ResultSet r, String column) throws SQLException {
        String value = r.getString(column);
        return value != null && value.endsWith(":00") ? value.substring(0, value.length() - 3) : value;
    }
}
