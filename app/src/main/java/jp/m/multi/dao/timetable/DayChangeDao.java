package jp.m.multi.dao.timetable;

import static jp.m.multi.dao.Jdbc.query;
import static jp.m.multi.dao.Jdbc.update;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import jp.m.multi.dao.Jdbc;
import jp.m.multi.dto.timetable.DayChangePage;
import jp.m.multi.dto.timetable.DayChangePage.*;

public final class DayChangeDao {
    private record Day(String kind,long version) { }

    public DayChangePage read(Connection c, LocalDate date, long curriculum, boolean lock) throws SQLException {
        if (lock) {
            query(c,"SELECT year_no FROM school_year WHERE year_no=? FOR UPDATE",
                    r -> r.getInt(1),date.minusMonths(3).getYear());
        }
        var day = query(c,"SELECT day_kind,row_version FROM school_calendar WHERE day_date=?" + (lock ? " FOR UPDATE" : ""),
                r -> new Day(r.getString(1),r.getLong(2)),date).stream().findFirst().orElse(new Day("UNSET",0));
        if (!day.kind().equals("OPEN")) {
            return new DayChangePage(date,day.kind(),day.version(),0,List.of(),List.of(),List.of(),List.of());
        }
        var courses = query(c,"""
                SELECT tc.term_curriculum_id,CONCAT(t.year_no,'年度 ',IF(t.term_no=1,'前期','後期'),' ',
                       a.department_name,' ',a.course_name,' ',a.class_name),tc.enrollment_ready AND tc.timetable_ready
                FROM term_curriculum tc JOIN school_term t USING(term_id)
                JOIN annual_curriculum a ON a.curriculum_id=tc.curriculum_id
                WHERE ? BETWEEN t.starts_on AND t.ends_on ORDER BY a.class_name,a.course_name,tc.term_curriculum_id
                """,r -> new Course(r.getLong(1),r.getString(2),r.getBoolean(3)),date);
        if (curriculum==0) {
            return new DayChangePage(date,day.kind(),day.version(),0,courses,List.of(),List.of(),List.of());
        }
        if (courses.stream().noneMatch(course -> course.id()==curriculum))
            throw new IllegalArgumentException("選択した日付の学期課程を指定してください。");
        if (lock) {
            query(c,"SELECT lesson_id FROM lesson WHERE day_date=? ORDER BY lesson_id FOR UPDATE",r -> r.getLong(1),date);
        }
        var placements = query(c,"""
                SELECT p.placement_id,p.row_version,
                       CONCAT(s.subject_name,' ／ ',st.family_name,' ',st.given_name,' ／ ',r.room_name,
                              ' ／ ',ELT(p.weekday_no,'月','火','水','木','金'),'曜 ',sp.period_no,'番 ',
                              w.valid_from,'〜',w.valid_to,IF(p.layout_id IS NULL,'（座席表未設定）','')),
                       ? BETWEEN w.valid_from AND w.valid_to
                FROM weekly_placement p JOIN weekly_template w USING(template_id)
                JOIN school_period sp ON sp.period_id=p.period_id
                JOIN subject_offering o ON o.offering_id=p.offering_id
                JOIN annual_subject s ON s.curriculum_id=o.curriculum_id AND s.subject_id=o.subject_id
                JOIN staff st ON st.staff_id=p.staff_id JOIN room r ON r.room_id=p.room_id
                WHERE p.term_curriculum_id=? ORDER BY w.valid_from,p.weekday_no,sp.period_no,p.placement_id
                """,r -> new Placement(r.getLong(1),r.getLong(2),r.getString(3),r.getBoolean(4)),date,curriculum);
        var events = query(c,"""
                SELECT event_id,row_version,event_name FROM lesson_event
                WHERE day_date=? AND term_curriculum_id=? ORDER BY event_id
                """,r -> new Event(r.getLong(1),r.getLong(2),r.getString(3)),date,curriculum);

        // 元の配置ごとに1行。空欄の時限には追加用の行を用意し、既にある追加分とは区別する。
        var slots = query(c,"""
                WITH base AS (
                    SELECT p.period_id,p.placement_id FROM weekly_template w JOIN weekly_placement p USING(template_id)
                    WHERE w.term_curriculum_id=? AND ? BETWEEN w.valid_from AND w.valid_to
                      AND p.weekday_no=WEEKDAY(?)+1
                ), active_periods AS (
                    SELECT v.period_id,CONCAT(v.period_name,' ',v.starts_at,'〜',v.ends_at) AS label,v.starts_at
                    FROM period_version v WHERE v.valid_from=(SELECT MAX(v2.valid_from) FROM period_version v2
                            WHERE v2.period_id=v.period_id AND v2.valid_from<=?)
                ), targets AS (
                    SELECT v.period_id,b.placement_id AS original,x.change_id,x.row_version,
                           IF(x.change_id IS NULL,b.placement_id,x.content_placement_id) AS content,
                           IF(x.action_code='CANCEL','CANCEL',COALESCE(x.display_kind,'NORMAL')) AS display_kind,
                           x.event_id
                    FROM active_periods v LEFT JOIN base b USING(period_id)
                    LEFT JOIN day_change x ON x.day_date=? AND x.original_placement_id=b.placement_id
                    UNION ALL
                    SELECT x.period_id,NULL,x.change_id,x.row_version,x.content_placement_id,x.display_kind,x.event_id
                    FROM day_change x WHERE x.day_date=? AND x.term_curriculum_id=? AND x.action_code='ADD'
                )
                SELECT x.period_id,v.label,x.original,x.content,x.change_id,x.row_version,x.display_kind,x.event_id,
                       l.lesson_id,l.row_version,l.confirmed_at IS NOT NULL OR
                            EXISTS(SELECT 1 FROM attendance a WHERE a.lesson_id=l.lesson_id)
                FROM targets x JOIN active_periods v USING(period_id)
                LEFT JOIN lesson l ON l.day_date=? AND l.term_curriculum_id=? AND l.period_id=x.period_id
                    AND l.placement_id=x.content AND (l.change_id <=> x.change_id)
                ORDER BY v.starts_at,x.period_id,x.original,x.change_id
                """,r -> new Slot(r.getLong(1),r.getString(2),r.getLong(3),r.getLong(4),r.getLong(5),
                    r.getLong(6),r.getString(7),r.getLong(8),r.getLong(9),r.getLong(10),r.getBoolean(11)),
                curriculum,date,date,date,date,date,curriculum,date,curriculum);
        return new DayChangePage(date,day.kind(),day.version(),curriculum,courses,placements,events,slots);
    }

    public void apply(Connection c, DayChangePage page, Slot slot, Edit edit) throws SQLException {
        long assigned=edit.display().equals("RESTORE")?slot.original():edit.content();
        if(!"CANCEL".equals(edit.display()) && assigned>0 && query(c,"""
                SELECT st.staff_id FROM weekly_placement p JOIN staff st USING(staff_id)
                WHERE p.placement_id=? AND ? BETWEEN st.employment_start_date
                    AND COALESCE(st.employment_end_date,'9999-12-31') FOR SHARE
                """,r->r.getLong(1),assigned,page.date()).isEmpty())
            throw new IllegalArgumentException("担当教員が対象日に在籍している週配置を選択してください。");
        if (slot.lesson()!=0) {
            update(c,"DELETE FROM lesson_student WHERE lesson_id=?",slot.lesson());
            if (update(c,"DELETE FROM lesson WHERE lesson_id=? AND row_version=? AND confirmed_at IS NULL",
                    slot.lesson(),slot.lessonVersion())!=1) throw new IllegalArgumentException("授業が更新されています。");
        }
        if (edit.display().equals("RESTORE")) {
            if (update(c,"DELETE FROM day_change WHERE change_id=? AND row_version=?",slot.changeId(),slot.version())!=1)
                throw new IllegalArgumentException("日別変更が更新されています。");
        } else {
            boolean cancel = edit.display().equals("CANCEL");
            String operation = cancel ? "CANCEL" : slot.original()==0 ? "ADD" : "REPLACE";
            Long event = null;
            if (edit.display().equals("EVENT")) {
                event = edit.event()!=0 ? edit.event() : insertEvent(c,edit);
            }
            Long content = cancel ? null : edit.content();
            String display = cancel ? null : edit.display();
            if (slot.changeId()==0) {
                update(c,"""
                        INSERT INTO day_change(day_date,term_curriculum_id,period_id,action_code,
                            original_placement_id,content_placement_id,display_kind,event_id)
                        VALUES (?,?,?,?,?,?,?,?)
                        """,edit.date(),edit.curriculum(),slot.period(),operation,slot.original()==0 ? null : slot.original(),
                        content,display,event);
            } else if (update(c,"""
                    UPDATE day_change SET action_code=?,content_placement_id=?,display_kind=?,event_id=?,
                        row_version=row_version+1 WHERE change_id=? AND row_version=?
                    """,operation,content,display,event,slot.changeId(),slot.version())!=1) {
                throw new IllegalArgumentException("日別変更が更新されています。");
            }
        }
        fillMissing(c,edit.date());
        if (update(c,"UPDATE school_day SET row_version=row_version+1 WHERE day_date=? AND row_version=?",
                edit.date(),page.version())!=1) throw new IllegalArgumentException("学校日程が更新されています。");
    }

    private long insertEvent(Connection c,Edit edit) throws SQLException {
        String sql="INSERT INTO lesson_event(day_date,term_curriculum_id,event_name) VALUES (?,?,?)";
        try (var st=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)) {
            st.setObject(1,edit.date());
            st.setLong(2,edit.curriculum());
            st.setString(3,edit.eventName());
            st.executeUpdate();
            try (var r=st.getGeneratedKeys()) {
                if (!r.next()) throw new SQLException("Event key not returned");
                return r.getLong(1);
            }
        }
    }

    private record Pending(long period,long placement,Long change,Long event,String kind) { }

    /** 次版の開始日は含めない。確認済みの枠を変更せず、日別の振替・行事・対象者を維持する。 */
    void rebuildPeriod(Connection c,long period,LocalDate start,Jdbc.Work write) throws SQLException {
        record Existing(long id, LocalDate date, Pending slot) { }
        var affected=query(c,"""
                SELECT l.lesson_id,l.day_date,l.placement_id,l.change_id,l.event_id,l.lesson_kind,
                       l.confirmed_at IS NOT NULL OR l.day_date<=CURRENT_DATE OR
                       EXISTS(SELECT 1 FROM attendance a WHERE a.lesson_id=l.lesson_id FOR SHARE)
                FROM lesson l WHERE l.period_id=? AND l.day_date>=?
                  AND NOT EXISTS(SELECT 1 FROM period_version v WHERE v.period_id=l.period_id
                                 AND v.valid_from>? AND v.valid_from<=l.day_date)
                ORDER BY l.day_date,l.lesson_id FOR UPDATE
                """,r -> {
                    if(r.getBoolean(7))
                        throw new IllegalArgumentException("当日以前または出欠記録のある授業の時限は変更できません。");
                    return new Existing(r.getLong(1),r.getObject(2,LocalDate.class),
                            new Pending(period,r.getLong(3),r.getObject(4,Long.class),r.getObject(5,Long.class),r.getString(6)));
                },period,start,start);
        for (var row:affected) {
            update(c,"DELETE FROM lesson_student WHERE lesson_id=?",row.id());
            if(update(c,"DELETE FROM lesson WHERE lesson_id=? AND confirmed_at IS NULL",row.id())!=1)
                throw new IllegalArgumentException("授業が更新されました。時限を再確認してください。");
        }
        write.run(c);
        for (var row:affected) generate(c,row.date(),row.slot());
        try (var check=c.prepareStatement("CALL check_lesson_day(?)")) {
            for (var day:affected.stream().map(Existing::date).distinct().toList()) {
                check.setObject(1,day);
                check.execute();
            }
        }
    }

    /** 呼出元で学校日をロックする。未生成の実施枠だけを補完して当日全体の競合を検査する。 */
    public void fillMissing(Connection c,LocalDate date) throws SQLException {
        var missing=query(c,"""
                WITH active AS (
                    SELECT p.period_id,p.placement_id,NULL AS change_id,NULL AS event_id,'NORMAL' AS display_kind
                    FROM weekly_template w JOIN weekly_placement p USING(template_id)
                    WHERE ? BETWEEN w.valid_from AND w.valid_to AND p.weekday_no=WEEKDAY(?)+1
                      AND NOT EXISTS (SELECT 1 FROM day_change x WHERE x.day_date=? AND x.original_placement_id=p.placement_id)
                    UNION ALL
                    SELECT x.period_id,x.content_placement_id,x.change_id,x.event_id,x.display_kind
                    FROM day_change x WHERE x.day_date=? AND x.action_code<>'CANCEL'
                )
                SELECT a.period_id,a.placement_id,a.change_id,a.event_id,
                       IF(a.display_kind='NORMAL' AND o.subject_kind='HR','HR',a.display_kind)
                FROM active a JOIN weekly_placement p ON p.placement_id=a.placement_id
                JOIN subject_offering o ON o.offering_id=p.offering_id
                WHERE NOT EXISTS (SELECT 1 FROM lesson l WHERE l.day_date=? AND l.period_id=a.period_id
                    AND l.placement_id=a.placement_id AND l.term_curriculum_id=p.term_curriculum_id AND (l.change_id <=> a.change_id))
                ORDER BY p.term_curriculum_id,a.period_id,a.placement_id
                """,r -> new Pending(r.getLong(1),r.getLong(2),r.getObject(3,Long.class),
                    r.getObject(4,Long.class),r.getString(5)),date,date,date,date,date);
        for (Pending pending:missing) generate(c,date,pending);
        try (var st=c.prepareStatement("CALL check_lesson_day(?)")) {
            st.setObject(1,date);
            st.execute();
        }
    }

    /** 週版の変更対象だけを作り直す。日別変更と他課程の枠には触れない。 */
    int generateWeekly(Connection c, LocalDate date, long period, long placement, boolean hr) throws SQLException {
        return generate(c, date, new Pending(period, placement, null, null, hr ? "HR" : "NORMAL"));
    }

    private int generate(Connection c,LocalDate date,Pending p) throws SQLException {
        if (query(c,"""
                SELECT s.staff_id FROM weekly_placement p JOIN staff s USING(staff_id)
                WHERE p.placement_id=? AND ? BETWEEN s.employment_start_date
                    AND COALESCE(s.employment_end_date,'9999-12-31') FOR SHARE
                """,r->r.getLong(1),p.placement(),date).isEmpty())
            throw new IllegalArgumentException("担当教員の在籍期間外の授業があります。先に時間割の配置を見直してください。");
        String sql="""
                INSERT INTO lesson(day_date,term_curriculum_id,period_id,placement_id,offering_id,staff_id,room_id,
                                   layout_id,change_id,event_id,lesson_kind,starts_at,ends_at,subject_name,staff_name,
                                   room_name,period_name,event_name)
                SELECT ?,p.term_curriculum_id,?,p.placement_id,p.offering_id,p.staff_id,p.room_id,
                       p.layout_id,?,?,?,v.starts_at,v.ends_at,s.subject_name,CONCAT_WS(' ',st.family_name,st.given_name),
                       r.room_name,v.period_name,e.event_name
                FROM weekly_placement p JOIN subject_offering o ON o.offering_id=p.offering_id
                JOIN annual_subject s ON s.curriculum_id=o.curriculum_id AND s.subject_id=o.subject_id
                JOIN staff st ON st.staff_id=p.staff_id
                JOIN room r ON r.room_id=p.room_id
                JOIN period_version v ON v.period_id=? AND v.valid_from=(
                    SELECT MAX(v2.valid_from) FROM period_version v2 WHERE v2.period_id=v.period_id AND v2.valid_from<=?)
                LEFT JOIN lesson_event e ON e.event_id=? WHERE p.placement_id=?
                """;
        long id;
        try (var st=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)) {
            Object[] args={date,p.period(),p.change(),p.event(),p.kind(),p.period(),date,p.event(),p.placement()};
            for(int i=0;i<args.length;i++) st.setObject(i+1,args[i]);
            if(st.executeUpdate()!=1) throw new IllegalArgumentException("対象日の時限または配置が未設定です。");
            try(var keys=st.getGeneratedKeys()) {
                if(!keys.next()) throw new SQLException("Lesson key not returned");
                id=keys.getLong(1);
            }
        }
        return update(c,"""
                INSERT INTO lesson_student(lesson_id,student_id,offering_id,layout_id,row_no,col_no)
                SELECT l.lesson_id,e.student_id,e.offering_id,a.layout_id,a.row_no,a.col_no
                FROM lesson l JOIN enrollment e ON e.offering_id=l.offering_id
                LEFT JOIN seat_assignment a ON a.layout_id=l.layout_id AND a.student_id=e.student_id
                    AND l.day_date BETWEEN a.valid_from AND COALESCE(a.valid_to,'9999-12-31')
                WHERE l.lesson_id=? AND NOT EXISTS(SELECT 1 FROM student_exit x WHERE x.student_id=e.student_id
                    AND x.exit_on<=l.day_date)
                """,id);
    }
}
