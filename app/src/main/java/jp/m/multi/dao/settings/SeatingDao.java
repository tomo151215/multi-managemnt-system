package jp.m.multi.dao.settings;

import static jp.m.multi.dao.Jdbc.query;
import static jp.m.multi.dao.Jdbc.update;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import jp.m.multi.dao.timetable.DayChangeDao;
import jp.m.multi.dto.settings.SeatingPage.*;

public final class SeatingDao {
    public List<Integer> years(Connection c) throws SQLException {
        return query(c, "SELECT year_no FROM school_year ORDER BY year_no DESC", r -> r.getInt(1));
    }

    /** 時間割・日別変更・学期訂正と同じ順で、年度を先にロックする。 */
    public void lockYear(Connection c, int year) throws SQLException {
        check(query(c, "SELECT year_no FROM school_year WHERE year_no=? FOR UPDATE", r -> r.getInt(1), year).size());
    }

    public List<Option> rooms(Connection c) throws SQLException {
        return query(c, "SELECT room_id,room_name FROM room WHERE room_use='CLASS' ORDER BY room_name",
                r -> new Option(r.getLong(1), r.getString(2)));
    }

    public List<Scope> scopes(Connection c, int year) throws SQLException {
        LocalDate start = LocalDate.of(year, 4, 1);
        var scopes = new ArrayList<Scope>();
        scopes.addAll(query(c, "SELECT class_id,class_name FROM annual_class WHERE year_no=? ORDER BY class_name",
                r -> new Scope("class-" + r.getLong(1), r.getString(2) + " 共通", r.getLong(1),
                        null, null, start, start.plusYears(1).minusDays(1)), year));
        scopes.addAll(query(c, """
                SELECT class_id,curriculum_id,CONCAT(class_name,' / ',course_name)
                FROM annual_curriculum WHERE year_no=? ORDER BY class_name,course_name
                """, r -> new Scope("course-" + r.getLong(2), r.getString(3), r.getLong(1), r.getLong(2),
                null, start, start.plusYears(1).minusDays(1)), year));
        scopes.addAll(query(c, """
                SELECT ac.class_id,ac.curriculum_id,o.offering_id,
                       CONCAT(ac.class_name,' / ',ac.course_name,' / ',IF(t.term_no=1,'前期 ','後期 '),s.subject_name),
                       t.starts_on,t.ends_on
                FROM subject_offering o JOIN annual_curriculum ac ON ac.curriculum_id=o.curriculum_id
                JOIN term_curriculum tc ON tc.term_curriculum_id=o.term_curriculum_id
                JOIN school_term t ON t.term_id=tc.term_id
                JOIN annual_subject s ON s.curriculum_id=o.curriculum_id AND s.subject_id=o.subject_id
                WHERE ac.year_no=? AND o.requirement='ELECTIVE' AND o.subject_kind='SUBJECT'
                ORDER BY ac.class_name,ac.course_name,t.term_no,s.subject_name
                """, r -> new Scope("offering-" + r.getLong(3), r.getString(4), r.getLong(1), r.getLong(2),
                r.getLong(3), r.getObject(5, LocalDate.class), r.getObject(6, LocalDate.class)), year));
        return scopes;
    }

    public List<Plan> plans(Connection c, int year, Long lock) throws SQLException {
        LocalDate start = LocalDate.of(year, 4, 1);
        String sql = """
                SELECT p.plan_id,CONCAT_WS(' / ',cl.class_name,ac.course_name,s.subject_name,r.room_name,p.plan_name),
                       p.room_id,p.row_version,t.starts_on,t.ends_on
                FROM seat_plan p JOIN annual_class cl ON cl.class_id=p.class_id JOIN room r ON p.room_id=r.room_id
                LEFT JOIN annual_curriculum ac ON ac.curriculum_id=p.curriculum_id
                LEFT JOIN subject_offering o ON o.offering_id=p.offering_id
                LEFT JOIN annual_subject s ON s.curriculum_id=o.curriculum_id AND s.subject_id=o.subject_id
                LEFT JOIN term_curriculum tc ON tc.term_curriculum_id=o.term_curriculum_id
                LEFT JOIN school_term t ON t.term_id=tc.term_id WHERE cl.year_no=?
                """ + (lock == null ? " ORDER BY cl.class_name,p.plan_name,p.plan_id" : " AND p.plan_id=? FOR UPDATE");
        return query(c, sql, r -> new Plan(r.getLong(1), r.getString(2), r.getLong(3), r.getLong(4),
                r.getDate(5) == null ? start : r.getObject(5, LocalDate.class),
                r.getDate(6) == null ? start.plusYears(1).minusDays(1) : r.getObject(6, LocalDate.class)),
                lock == null ? new Object[]{year} : new Object[]{year, lock});
    }

    public List<Layout> layouts(Connection c, long plan, boolean lock) throws SQLException {
        return query(c, "SELECT layout_id,valid_from,row_count,col_count FROM seat_layout WHERE plan_id=? "
                + "ORDER BY valid_from DESC" + (lock ? " FOR UPDATE" : ""),
                r -> new Layout(r.getLong(1), r.getObject(2, LocalDate.class), r.getInt(3), r.getInt(4)), plan);
    }

    public List<Seat> seats(Connection c, long layout, LocalDate day) throws SQLException {
        return query(c, """
                SELECT p.row_no,p.col_no,p.is_usable,a.student_id,CONCAT(s.family_name,' ',s.given_name)
                FROM seat_position p LEFT JOIN seat_assignment a ON a.layout_id=p.layout_id
                    AND a.row_no=p.row_no AND a.col_no=p.col_no AND ? BETWEEN a.valid_from AND COALESCE(a.valid_to,'9999-12-31')
                LEFT JOIN student s ON a.student_id=s.student_id WHERE p.layout_id=? ORDER BY p.row_no,p.col_no
                """, r -> new Seat(r.getInt(1),r.getInt(2),r.getBoolean(3),r.getObject(4,Long.class),r.getString(5)), day, layout);
    }

    public List<History> history(Connection c, long layout, boolean lock) throws SQLException {
        return query(c, """
                SELECT a.assignment_id,a.row_no,a.col_no,a.student_id,CONCAT(s.student_number,' ',s.family_name,' ',s.given_name),
                       a.valid_from,a.valid_to,a.row_version
                FROM seat_assignment a JOIN student s USING(student_id)
                WHERE a.layout_id=? ORDER BY a.valid_from DESC,a.row_no,a.col_no
                """ + (lock ? " FOR UPDATE" : ""), r -> new History(r.getLong(1),r.getInt(2),r.getInt(3),r.getLong(4),
                r.getString(5),r.getObject(6,LocalDate.class),r.getObject(7,LocalDate.class),r.getLong(8)),layout);
    }

    public List<Option> students(Connection c, long plan, LocalDate day, LocalDate until, boolean lock) throws SQLException {
        String guard = lock ? " FOR SHARE" : "";
        return query(c, """
                SELECT s.student_id,CONCAT(s.student_number,' ',s.family_name,' ',s.given_name)
                FROM seat_plan p JOIN annual_curriculum ac ON ac.class_id=p.class_id
                JOIN term_curriculum tc ON tc.curriculum_id=ac.curriculum_id
                JOIN school_term t ON t.term_id=tc.term_id
                JOIN student_membership m ON m.term_curriculum_id=tc.term_curriculum_id
                JOIN student s ON s.student_id=m.student_id LEFT JOIN student_exit x ON x.student_id=s.student_id
                WHERE p.plan_id=? AND t.starts_on<=? AND ?<=t.ends_on AND m.status_code='ENROLLED'
                  AND (p.curriculum_id IS NULL OR p.curriculum_id=ac.curriculum_id)
                  AND (p.offering_id IS NULL OR EXISTS (SELECT 1 FROM enrollment e
                      WHERE e.offering_id=p.offering_id AND e.student_id=s.student_id%s))
                  AND (x.exit_on IS NULL OR x.exit_on>?) ORDER BY s.student_number
                """.formatted(guard) + guard, r -> new Option(r.getLong(1),r.getString(2)),plan,day,until,until);
    }

    public LocalDate termEnd(Connection c, int year, LocalDate day) throws SQLException {
        return query(c,"SELECT ends_on FROM school_term WHERE year_no=? AND ? BETWEEN starts_on AND ends_on",
                r -> r.getObject(1,LocalDate.class),year,day).stream().findFirst().orElse(null);
    }

    public long createPlan(Connection c, Scope scope, long room, String name) throws SQLException {
        check(update(c, """
                INSERT INTO seat_plan(room_id,class_id,curriculum_id,offering_id,plan_name)
                SELECT room_id,?,?,?,? FROM room WHERE room_id=? AND room_use='CLASS'
                """,scope.classId(),scope.curriculum(),scope.offering(),name,room));
        return query(c,"SELECT LAST_INSERT_ID()",r -> r.getLong(1)).getFirst();
    }

    public void addLayout(Connection c, long plan, long room, LocalDate start, LocalDate end, int rows, int cols,
            Set<String> disabled) throws SQLException {
        if (!query(c, """
                SELECT l.lesson_id FROM lesson l JOIN seat_layout v USING(layout_id)
                WHERE v.plan_id=? AND l.day_date BETWEEN ? AND ? LIMIT 1 FOR UPDATE
                """,r -> r.getLong(1),plan,start,end).isEmpty() || !query(c, """
                SELECT w.placement_id FROM weekly_placement w JOIN seat_layout v USING(layout_id)
                JOIN weekly_template t USING(template_id)
                WHERE v.plan_id=? AND t.valid_from<=? AND t.valid_to>=? LIMIT 1 FOR UPDATE
                """,r -> r.getLong(1),plan,end,start).isEmpty() || !query(c, """
                SELECT x.change_id FROM day_change x JOIN weekly_placement w ON w.placement_id=x.content_placement_id
                JOIN seat_layout v ON v.layout_id=w.layout_id
                WHERE v.plan_id=? AND x.day_date BETWEEN ? AND ? LIMIT 1 FOR UPDATE
                """,r -> r.getLong(1),plan,start,end).isEmpty()) {
            throw new IllegalArgumentException("この期間は旧版を使う授業・週配置・日別変更があります。使用期間後の適用日を指定してください。");
        }
        update(c,"INSERT INTO seat_layout(plan_id,room_id,valid_from,row_count,col_count) VALUES(?,?,?,?,?)",
                plan,room,start,rows,cols);
        long layout = query(c,"SELECT LAST_INSERT_ID()",r -> r.getLong(1)).getFirst();
        try (var st=c.prepareStatement("INSERT INTO seat_position(layout_id,row_no,col_no,is_usable) VALUES(?,?,?,?)")) {
            for (int row=1; row<=rows; row++) {
                for (int col=1; col<=cols; col++) {
                    st.setLong(1,layout);
                    st.setInt(2,row);
                    st.setInt(3,col);
                    st.setBoolean(4,!disabled.contains(row+"-"+col));
                    st.addBatch();
                }
            }
            st.executeBatch();
        }
    }

    public void bump(Connection c, Plan plan) throws SQLException {
        check(update(c,"UPDATE seat_plan SET row_version=row_version+1 WHERE plan_id=? AND row_version=?",
                plan.id(),plan.version()));
    }

    public void truncate(Connection c, History old, LocalDate from) throws SQLException {
        if (old.start().isBefore(from)) {
            check(update(c,"UPDATE seat_assignment SET valid_to=?,row_version=row_version+1 WHERE assignment_id=? AND row_version=?",
                    from.minusDays(1),old.id(),old.version()));
        } else {
            check(update(c,"DELETE FROM seat_assignment WHERE assignment_id=? AND row_version=? AND valid_from>CURRENT_DATE",
                    old.id(),old.version()));
        }
    }

    public void assign(Connection c, long layout, int row, int col, long student, LocalDate start, LocalDate end)
            throws SQLException {
        check(update(c, "INSERT INTO seat_assignment(layout_id,row_no,col_no,student_id,valid_from,valid_to) VALUES(?,?,?,?,?,?)",
                layout,row,col,student,start,end));
    }

    /** 授業名簿は座席未割当を含めて維持し、使用前かつ実績のない枠だけを再生成する。 */
    public void refreshLessons(Connection c, long layout, LocalDate start, LocalDate end) throws SQLException {
        record Lesson(long id, LocalDate day, long version, boolean confirmed) { }
        var lessons = query(c, """
                SELECT lesson_id,day_date,row_version,confirmed_at IS NOT NULL FROM lesson
                WHERE layout_id=? AND day_date BETWEEN ? AND ? ORDER BY day_date,lesson_id FOR UPDATE
                """, r -> new Lesson(r.getLong(1),r.getObject(2,LocalDate.class),r.getLong(3),r.getBoolean(4)),layout,start,end);
        for (var lesson : lessons) {
            if (lesson.confirmed() || !query(c,"SELECT student_id FROM attendance WHERE lesson_id=? LIMIT 1 FOR UPDATE",
                    r -> r.getLong(1),lesson.id()).isEmpty()) {
                throw new IllegalArgumentException("出欠がある授業の座席は変更できません。適用期間を確認してください。");
            }
            var students = query(c,"SELECT student_id FROM lesson_student WHERE lesson_id=? FOR UPDATE",r -> r.getLong(1),lesson.id());
            update(c,"DELETE FROM lesson_student WHERE lesson_id=?",lesson.id());
            for (long student : students) {
                check(update(c, """
                        INSERT INTO lesson_student(lesson_id,student_id,offering_id,layout_id,row_no,col_no)
                        SELECT l.lesson_id,?,l.offering_id,a.layout_id,a.row_no,a.col_no FROM lesson l
                        LEFT JOIN seat_assignment a ON a.layout_id=l.layout_id AND a.student_id=?
                          AND l.day_date BETWEEN a.valid_from AND COALESCE(a.valid_to,'9999-12-31')
                        WHERE l.lesson_id=?
                        """, student,student,lesson.id()));
            }
            check(update(c,"UPDATE lesson SET row_version=row_version+1 WHERE lesson_id=? AND row_version=? AND confirmed_at IS NULL",
                    lesson.id(),lesson.version()));
        }
        try (var check = c.prepareCall("CALL check_lesson_day(?)")) {
            for (LocalDate day : lessons.stream().map(Lesson::day).distinct().toList()) {
                check.setObject(1,day);
                check.execute();
            }
        }
        var templates = query(c, """
                SELECT DISTINCT w.template_id FROM weekly_placement w JOIN weekly_template t USING(template_id)
                WHERE w.layout_id=? AND t.valid_from<=? AND t.valid_to>=? ORDER BY w.template_id
                """, r -> r.getLong(1),layout,end,start);
        try (var check = c.prepareCall("CALL check_weekly_timetable(?)")) {
            for (long template : templates) {
                check.setLong(1,template);
                check.execute();
            }
        }
        // 未生成の振替・追加と通常授業の組み合わせも照合する。検査のために補った枠は保存しない。
        var days = query(c, """
                SELECT d.day_date FROM school_calendar d WHERE d.day_kind='OPEN' AND d.day_date BETWEEN ? AND ?
                  AND EXISTS (SELECT 1 FROM day_change x WHERE x.day_date=d.day_date)
                  AND (EXISTS (SELECT 1 FROM weekly_placement p JOIN weekly_template t USING(template_id)
                         WHERE p.layout_id=? AND d.day_date BETWEEN t.valid_from AND t.valid_to
                           AND p.weekday_no=WEEKDAY(d.day_date)+1)
                       OR EXISTS (SELECT 1 FROM day_change x JOIN weekly_placement p ON p.placement_id=x.content_placement_id
                         WHERE x.day_date=d.day_date AND p.layout_id=?))
                ORDER BY d.day_date FOR UPDATE
                """, r -> r.getObject(1,LocalDate.class), start,end,layout,layout);
        if (!days.isEmpty()) {
            var point = c.setSavepoint();
            var changes = new DayChangeDao();
            for (LocalDate day : days) changes.fillMissing(c,day);
            c.rollback(point);
            c.releaseSavepoint(point);
        }
    }

    private static void check(int count) {
        if (count != 1) throw new IllegalArgumentException("他の操作で情報が変更されました。再表示してください。");
    }
}
