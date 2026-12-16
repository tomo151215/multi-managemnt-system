package jp.m.multi.dao.timetable;

import java.sql.Connection;
import java.sql.SQLException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import jp.m.multi.dto.timetable.WeeklyPage.*;
import jp.m.multi.dto.settings.SchoolSettings.Option;
import static jp.m.multi.dao.Jdbc.*;

public final class WeeklyDao {
    public List<Term> terms(Connection c) throws SQLException {
        return query(c, """
                SELECT tc.term_curriculum_id,CONCAT(tc.year_no,'年度 ',IF(t.term_no=1,'前期','後期'),'　',
                    ac.course_name,' ',ac.grade_level,'年 ',ac.class_name),t.starts_on,t.ends_on,tc.row_version,tc.timetable_ready
                FROM term_curriculum tc JOIN school_term t USING(term_id) JOIN annual_curriculum ac USING(curriculum_id)
                ORDER BY tc.year_no DESC,t.term_no,ac.course_name,ac.grade_level
                """, r -> new Term(r.getLong(1),r.getString(2),r.getObject(3,LocalDate.class),
                        r.getObject(4,LocalDate.class),r.getLong(5),r.getBoolean(6)));
    }

    public List<Template> templates(Connection c, long tc) throws SQLException {
        return query(c, """
                SELECT template_id,valid_from,valid_to FROM weekly_template
                WHERE term_curriculum_id=? ORDER BY valid_from
                """, r -> new Template(r.getLong(1),r.getObject(2,LocalDate.class),r.getObject(3,LocalDate.class)),tc);
    }

    public List<Slot> slots(Connection c, long id) throws SQLException {
        return query(c, """
                SELECT p.placement_id,ELT(p.weekday_no,'月','火','水','木','金'),COALESCE(v.period_name,CONCAT('#',s.period_no)),
                       a.subject_name,CONCAT(f.family_name,' ',f.given_name),r.room_name,CONCAT(b.plan_name,'（',l.valid_from,'版）'),
                       p.weekday_no,p.period_id,p.offering_id,p.staff_id,p.room_id,p.layout_id
                FROM weekly_placement p JOIN weekly_template w USING(template_id)
                JOIN subject_offering o ON p.offering_id=o.offering_id JOIN annual_subject a USING(curriculum_id,subject_id)
                JOIN staff f USING(staff_id) JOIN room r USING(room_id) JOIN school_period s USING(period_id)
                LEFT JOIN seat_layout l ON l.layout_id=p.layout_id LEFT JOIN seat_plan b USING(plan_id)
                LEFT JOIN period_version v ON v.period_id=p.period_id AND v.valid_from=(
                    SELECT MAX(x.valid_from) FROM period_version x WHERE x.period_id=p.period_id AND x.valid_from<=w.valid_from)
                WHERE p.template_id=? ORDER BY p.weekday_no,s.period_no,a.subject_name
                """, r -> new Slot(r.getLong(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5),
                    r.getString(6),r.getString(7),r.getInt(8),r.getLong(9),r.getLong(10),r.getLong(11),
                    r.getLong(12),r.getLong(13)),id);
    }

    public List<Option> options(Connection c, String kind, long tc) throws SQLException {
        String sql = switch (kind) {
            case "subjects" -> """
                SELECT o.offering_id,CONCAT(a.subject_name,'（',IF(o.requirement='REQUIRED','必修','選択'),'）')
                FROM subject_offering o JOIN annual_subject a USING(curriculum_id,subject_id)
                WHERE o.term_curriculum_id=? ORDER BY 2
                """;
            case "layouts" -> """
                SELECT l.layout_id,CONCAT(r.room_name,' ／ ',p.plan_name,'（',l.valid_from,'版）')
                FROM term_curriculum tc JOIN annual_curriculum ac USING(curriculum_id)
                JOIN seat_plan p ON p.class_id=ac.class_id AND (p.curriculum_id IS NULL OR p.curriculum_id=ac.curriculum_id)
                JOIN seat_layout l USING(plan_id) JOIN room r ON r.room_id=l.room_id
                WHERE tc.term_curriculum_id=? ORDER BY 2
                """;
            case "periods" -> """
                SELECT p.period_id,CONCAT(p.period_no,'　',v.period_name,' ',CAST(v.starts_at AS CHAR),'〜')
                FROM school_period p JOIN period_version v USING(period_id) JOIN weekly_template w ON w.template_id=?
                WHERE v.valid_from=(SELECT MAX(x.valid_from) FROM period_version x
                    WHERE x.period_id=p.period_id AND x.valid_from<=w.valid_from) ORDER BY p.period_no
                """;
            default -> throw new IllegalArgumentException("選択肢が不正です。");
        };
        return query(c,sql,r -> new Option(r.getLong(1),r.getString(2)),tc);
    }

    public List<Option> rooms(Connection c) throws SQLException {
        return query(c,"SELECT room_id,room_name FROM room WHERE room_use='CLASS' ORDER BY room_name",
                r -> new Option(r.getLong(1),r.getString(2)));
    }

    public Map<LocalDate,Boolean> weeks(Connection c,long template) throws SQLException {
        var result=new HashMap<LocalDate,Boolean>();
        query(c,"SELECT week_start,is_teaching FROM forecast_week WHERE template_id=?",
              r -> new Week(r.getObject(1,LocalDate.class),r.getBoolean(2)),template)
              .forEach(w -> result.put(w.monday(),w.teaching()));
        return result;
    }

    public void lock(Connection c,Edit e) throws SQLException {
        if (query(c,"""
                SELECT y.year_no FROM school_year y JOIN term_curriculum tc USING(year_no)
                WHERE tc.term_curriculum_id=? FOR UPDATE
                """,r->r.getInt(1),e.term()).isEmpty() ||
            update(c,"""
                UPDATE term_curriculum SET row_version=row_version+1 WHERE term_curriculum_id=? AND row_version=?
                """,e.term(),e.version())!=1)
            throw new IllegalArgumentException("課程が変更されました。最新の内容を確認してください。");
    }

    public long create(Connection c, Edit e, Template original) throws SQLException {
        if (original!=null) {
            update(c,"DELETE FROM forecast_week WHERE template_id=? AND DATE_ADD(week_start,INTERVAL 6 DAY)>=?",
                    original.id(),e.start());
            update(c,"UPDATE weekly_template SET valid_to=?,row_version=row_version+1 WHERE template_id=?",
                    e.start().minusDays(1),original.id());
        }
        update(c,"INSERT INTO weekly_template(term_curriculum_id,valid_from,valid_to) VALUES(?,?,?)",e.term(),e.start(),e.end());
        long id=query(c,"SELECT LAST_INSERT_ID()",r->r.getLong(1)).getFirst();
        if (original!=null) update(c,"""
                INSERT INTO weekly_placement(template_id,term_curriculum_id,weekday_no,period_id,offering_id,staff_id,room_id,layout_id)
                SELECT ?,term_curriculum_id,weekday_no,period_id,offering_id,staff_id,room_id,layout_id
                FROM weekly_placement WHERE template_id=?
                """,id,original.id());
        return id;
    }

    private record Original(long lesson, long version, LocalDate date, long student, int row, int col) {}
    private record Target(LocalDate date, long dayVersion, long placement, long period, boolean hr,
                          long offering, long teacher, long room, long layout, long student, int row, int col) {}

    private List<Target> targets(Connection c, Edit e, LocalDate start, LocalDate end, long template,
                                 long placement, boolean before) throws SQLException {
        if ("remove".equals(e.operation())) return List.of();
        boolean split = "split".equals(e.operation());
        // 確認時は入力された配置を仮の1行として参照し、保存時は実際に登録された配置を読む。
        String selection = before && !split ? """
                SELECT 0 placement_id, ? weekday_no, ? period_id, ? offering_id, ? staff_id, ? room_id, ? layout_id
                """ : """
                SELECT placement_id,weekday_no,period_id,offering_id,staff_id,room_id,layout_id
                FROM weekly_placement WHERE template_id=? AND (?=0 OR placement_id=?)
                """;
        Object[] args = before && !split
                ? new Object[]{e.day(),e.period(),e.offering(),e.staff(),e.room(),e.layout(),e.term(),start,end}
                : new Object[]{template,placement,placement,e.term(),start,end};
        return query(c, """
                SELECT d.day_date,d.row_version,p.placement_id,p.period_id,o.subject_kind='HR',p.offering_id,
                       p.staff_id,p.room_id,p.layout_id,en.student_id,a.row_no,a.col_no
                FROM school_calendar d JOIN (%s) p ON p.weekday_no=WEEKDAY(d.day_date)+1
                JOIN subject_offering o ON o.offering_id=p.offering_id AND o.term_curriculum_id=?
                LEFT JOIN enrollment en ON en.offering_id=p.offering_id AND NOT EXISTS (
                    SELECT 1 FROM student_exit x WHERE x.student_id=en.student_id AND x.exit_on<=d.day_date)
                LEFT JOIN seat_assignment a ON a.layout_id=p.layout_id AND a.student_id=en.student_id
                    AND d.day_date BETWEEN a.valid_from AND COALESCE(a.valid_to,'9999-12-31')
                WHERE d.day_kind='OPEN' AND d.day_date BETWEEN ? AND ?
                ORDER BY d.day_date,p.placement_id,en.student_id
                """.formatted(selection),r -> new Target(r.getObject(1,LocalDate.class),r.getLong(2),r.getLong(3),
                        r.getLong(4),r.getBoolean(5),r.getLong(6),r.getLong(7),r.getLong(8),r.getLong(9),
                        r.getLong(10),r.getInt(11),r.getInt(12)),args);
    }

    private String describe(Connection c, Edit e, Template w) throws SQLException {
        if ("split".equals(e.operation())) return "変更日以降の配置と完全な週の予測設定を新しい版に引き継ぎます。";
        String old = "";
        if (!"place".equals(e.operation())) {
            var s = slots(c,w.id()).stream().filter(p->p.id()==e.remove()).findFirst()
                    .orElseThrow(()->new IllegalArgumentException("変更する配置が見つかりません。"));
            old = s.day()+"曜 "+s.period()+"　"+s.subject()+" ／ "+s.teacher()+" ／ "+s.room()
                    +" ／ "+(s.layout()==null?"座席表未設定":s.layout());
        }
        if ("remove".equals(e.operation())) return old+" の配置を外します。";
        var next = query(c,"""
                SELECT CONCAT(ELT(?,'月','火','水','木','金'),'曜 ',v.period_name,'　',a.subject_name,' ／ ',
                    s.family_name,' ',s.given_name,' ／ ',r.room_name,' ／ ',
                    IFNULL(CONCAT(b.plan_name,'（',l.valid_from,'版）'),'座席表未設定'))
                FROM subject_offering o JOIN annual_subject a USING(curriculum_id,subject_id)
                JOIN staff s ON s.staff_id=? JOIN room r ON r.room_id=? AND r.room_use='CLASS'
                JOIN period_version v ON v.period_id=? AND v.valid_from<=?
                LEFT JOIN seat_layout l ON l.layout_id=? LEFT JOIN seat_plan b ON b.plan_id=l.plan_id
                WHERE o.term_curriculum_id=? AND o.offering_id=? ORDER BY v.valid_from DESC LIMIT 1
                """,r->r.getString(1),e.day(),e.staff(),e.room(),e.period(),w.start(),e.layout(),e.term(),e.offering());
        if (next.isEmpty()) throw new IllegalArgumentException("この課程の開講科目・時限・教員・教室を選んでください。");
        return old.isEmpty() ? next.getFirst()+" を追加します。" : old+" から "+next.getFirst()+" に変更します。";
    }

    /** 確認画面は読取専用。保存時は年度・課程の後、開校日、配置、実施枠の順でロックして再照合する。 */
    public Review review(Connection c, Edit e, Template w, boolean lock) throws SQLException {
        boolean split="split".equals(e.operation());
        LocalDate start=split?e.start():w.start();
        LocalDate end=w.end();
        String guard=lock?" FOR UPDATE":"";
        if (lock) {
            query(c,"SELECT day_date FROM school_calendar WHERE day_date BETWEEN ? AND ? ORDER BY day_date FOR UPDATE",
                    r->r.getString(1),start,end);
        }
        var placements=query(c,"""
                SELECT CONCAT(placement_id,':',row_version) FROM weekly_placement
                WHERE template_id=? ORDER BY placement_id
                """+guard,r->r.getString(1),w.id());
        var references=query(c,"""
                SELECT x.day_date FROM day_change x
                WHERE x.term_curriculum_id=? AND (
                    (? AND x.day_date>=? AND EXISTS (SELECT 1 FROM weekly_placement p
                        WHERE p.template_id=? AND p.placement_id IN (x.original_placement_id,x.content_placement_id)))
                    OR (?<>0 AND ? IN (x.original_placement_id,x.content_placement_id))
                    OR (x.action_code='ADD' AND x.day_date BETWEEN ? AND ?
                        AND WEEKDAY(x.day_date)+1=? AND x.period_id=?))
                ORDER BY x.day_date LIMIT 1
                """+guard,r->r.getString(1),e.term(),split,start,w.id(),e.remove(),e.remove(),start,end,e.day(),e.period());
        if(!references.isEmpty()) throw new IllegalArgumentException(references.getFirst()
                +" の日別変更でこの配置または空欄時限を使用しています。先に日別変更を確認してください。");
        var old=query(c,"""
                SELECT l.lesson_id,l.row_version,l.day_date,ls.student_id,ls.row_no,ls.col_no,
                       l.confirmed_at IS NOT NULL,a.student_id IS NOT NULL,l.change_id IS NOT NULL
                FROM lesson l JOIN weekly_placement p ON p.placement_id=l.placement_id
                LEFT JOIN lesson_student ls ON ls.lesson_id=l.lesson_id
                LEFT JOIN attendance a ON a.lesson_id=ls.lesson_id AND a.student_id=ls.student_id
                WHERE p.template_id=? AND (? OR p.placement_id=?) AND l.day_date BETWEEN ? AND ?
                ORDER BY l.lesson_id,ls.student_id
                """+guard,r->{
                    if (r.getBoolean(7)||r.getBoolean(8)) throw new IllegalArgumentException(
                            r.getString(3)+" に確定済みまたは出欠記録のある授業があります。対象期間を変更してください。");
                    if (r.getBoolean(9)) throw new IllegalArgumentException("日別変更のある授業は再生成できません。");
                    return new Original(r.getLong(1),r.getLong(2),r.getObject(3,LocalDate.class),
                            r.getLong(4),r.getInt(5),r.getInt(6));
                },w.id(),split,e.remove(),start,end);
        var next=targets(c,e,start,end,w.id(),0,true);
        int oldLessons=(int)old.stream().map(Original::lesson).distinct().count();
        int newLessons=(int)next.stream().map(t->t.date()+"/"+t.placement()).distinct().count();
        String revision;
        try {
            var data=e.toString()+placements+old+next;
            revision=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data.getBytes(StandardCharsets.UTF_8)));
        } catch(NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
        return new Review(e,start,end,describe(c,e,w),oldLessons,(int)old.stream().filter(r->r.student()!=0).count(),
                newLessons,(int)next.stream().filter(r->r.student()!=0).count(),revision);
    }

    public void clear(Connection c, Review checked) throws SQLException {
        Edit e=checked.edit();
        boolean split="split".equals(e.operation());
        String range="""
                JOIN weekly_placement p ON p.placement_id=l.placement_id
                WHERE p.template_id=? AND (? OR p.placement_id=?) AND l.day_date BETWEEN ? AND ?
                  AND l.change_id IS NULL AND l.confirmed_at IS NULL
                  AND NOT EXISTS(SELECT 1 FROM attendance a WHERE a.lesson_id=l.lesson_id)
                """;
        Object[] args={e.template(),split,e.remove(),checked.start(),checked.end()};
        int pupils=update(c,"DELETE ls FROM lesson_student ls JOIN lesson l USING(lesson_id) "+range,args);
        int lessons=update(c,"DELETE l FROM lesson l "+range,args);
        if (pupils!=checked.oldPeople() || lessons!=checked.oldLessons())
            throw new IllegalArgumentException("実施枠または名簿が更新されました。再確認してください。");
    }

    public void regenerate(Connection c, Review checked, long template, long placement) throws SQLException {
        var daily=new DayChangeDao();
        int pupils=0,lessons=0;
        LocalDate date=null;
        long current=0;
        for (var slot:targets(c,checked.edit(),checked.start(),checked.end(),template,placement,false)) {
            if (slot.date().equals(date) && current==slot.placement()) continue;
            if (!slot.date().equals(date) && date!=null) checkDay(c,date);
            date=slot.date();
            current=slot.placement();
            pupils+=daily.generateWeekly(c,date,slot.period(),current,slot.hr());
            lessons++;
        }
        if (date!=null) checkDay(c,date);
        if (lessons!=checked.newLessons() || pupils!=checked.newPeople())
            throw new IllegalArgumentException("開校日または履修が変更されました。再確認してください。");
    }

    private void checkDay(Connection c,LocalDate date) throws SQLException {
        try (var call=c.prepareCall("CALL check_lesson_day(?)")) {
            call.setObject(1,date);
            call.execute();
        }
    }

    public long place(Connection c,Edit e,Template w) throws SQLException {
        if (e.operation().equals("remove")) {
            if (update(c,"DELETE FROM weekly_placement WHERE template_id=? AND placement_id=?",w.id(),e.remove())!=1)
                throw new IllegalArgumentException("配置が変更されました。再読み込みしてください。");
            return 0;
        }
        if(e.layout()!=null && query(c,"""
                SELECT l.layout_id FROM seat_layout l WHERE l.layout_id=? AND l.room_id=? AND l.valid_from<=?
                AND NOT EXISTS(SELECT 1 FROM seat_layout n WHERE n.plan_id=l.plan_id
                    AND n.valid_from>l.valid_from AND n.valid_from<=?) FOR SHARE
                """,r->r.getLong(1),e.layout(),e.room(),w.start(),w.end()).isEmpty())
            throw new IllegalArgumentException("期間を通じて教室に適用できる座席表版を選択してください。");
        if(query(c,"""
                SELECT s.staff_id FROM staff s JOIN account a USING(account_id)
                WHERE s.staff_id=? AND s.is_active AND a.is_active AND s.employment_status<>'RETIRED'
                  AND NOT EXISTS(SELECT 1 FROM school_calendar d WHERE d.day_kind='OPEN'
                    AND d.day_date BETWEEN ? AND ? AND WEEKDAY(d.day_date)+1=?
                    AND (d.day_date<s.employment_start_date OR d.day_date>s.employment_end_date))
                FOR SHARE
                """,r->r.getLong(1),e.staff(),w.start(),w.end(),e.day()).isEmpty())
            throw new IllegalArgumentException("対象の開校日に在籍している有効な担当教員を選んでください。");
        if("edit".equals(e.operation())) {
            if(update(c,"""
                    UPDATE weekly_placement SET weekday_no=?,period_id=?,offering_id=?,staff_id=?,room_id=?,
                        layout_id=?,row_version=row_version+1 WHERE template_id=? AND placement_id=?
                    """,e.day(),e.period(),e.offering(),e.staff(),e.room(),e.layout(),w.id(),e.remove())!=1)
                throw new IllegalArgumentException("対象の配置を確認してください。");
            return e.remove();
        }
        update(c,"""
                INSERT INTO weekly_placement(template_id,term_curriculum_id,weekday_no,period_id,offering_id,staff_id,room_id,layout_id)
                VALUES (?,?,?,?,?,?,?,?)
                """,w.id(),e.term(),e.day(),e.period(),e.offering(),e.staff(),e.room(),e.layout());
        return query(c,"SELECT LAST_INSERT_ID()",r->r.getLong(1)).getFirst();
    }

    public void forecast(Connection c,long id,LocalDate monday,boolean teaching) throws SQLException {
        update(c,"""
                INSERT INTO forecast_week(template_id,week_start,is_teaching) VALUES(?,?,?)
                ON DUPLICATE KEY UPDATE is_teaching=?,row_version=row_version+1
                """,id,monday,teaching,teaching);
    }

    public void markPending(Connection c,long tc) throws SQLException {
        update(c,"UPDATE term_curriculum SET timetable_ready=0 WHERE term_curriculum_id=?",tc);
    }

    public void complete(Connection c,long tc,List<Template> versions) throws SQLException {
        if(versions.isEmpty()) throw new IllegalArgumentException("週時間割版を作成してください。");
        var errors=query(c,"""
                SELECT CASE
                    WHEN NOT EXISTS (SELECT 1 FROM homeroom_assignment h
                         WHERE h.class_id=a.class_id AND h.starts_on<=t.starts_on) THEN '担任を設定してください。'
                    WHEN NOT EXISTS (SELECT 1 FROM subject_offering o
                         WHERE o.term_curriculum_id=tc.term_curriculum_id AND o.subject_kind='HR'
                         AND o.requirement='REQUIRED') THEN '必修の朝HRを開講してください。'
                    WHEN EXISTS (SELECT 1 FROM annual_subject s LEFT JOIN subject_offering o
                         ON o.term_curriculum_id=tc.term_curriculum_id AND o.subject_id=s.subject_id
                         WHERE s.curriculum_id=a.curriculum_id AND (IF(t.term_no=1,s.first_planned,s.second_planned) IS NULL
                         OR IF(t.term_no=1,s.first_planned,s.second_planned)<>(o.offering_id IS NOT NULL)))
                         THEN '開講計画と学期の開講科目を確認してください。'
                    WHEN EXISTS (SELECT 1 FROM student_membership m JOIN subject_offering o USING(term_curriculum_id)
                         LEFT JOIN enrollment e ON e.offering_id=o.offering_id AND e.student_id=m.student_id
                         WHERE m.term_curriculum_id=tc.term_curriculum_id AND m.status_code='ENROLLED'
                         AND o.requirement='REQUIRED' AND e.student_id IS NULL) THEN '必修科目の履修が不足しています。'
                    WHEN EXISTS (SELECT 1 FROM school_calendar d WHERE d.day_date BETWEEN t.starts_on AND t.ends_on
                         AND d.day_kind='OPEN' AND NOT EXISTS(SELECT 1 FROM weekly_template w WHERE
                         w.term_curriculum_id=tc.term_curriculum_id AND d.day_date BETWEEN w.valid_from AND w.valid_to))
                         THEN '週時間割版のない開校日があります。'
                    WHEN EXISTS (SELECT 1 FROM subject_offering o WHERE o.term_curriculum_id=tc.term_curriculum_id
                         AND NOT EXISTS (SELECT 1 FROM weekly_placement p WHERE p.offering_id=o.offering_id))
                         THEN '週時間割への配置がない開講科目があります。'
                    ELSE '' END
                FROM term_curriculum tc JOIN school_term t USING(term_id)
                JOIN annual_curriculum a USING(curriculum_id) WHERE tc.term_curriculum_id=?
                """,r->r.getString(1),tc);
        if(!errors.getFirst().isEmpty()) throw new IllegalArgumentException(errors.getFirst());
        for(var version:versions) check(c,version.id());
        update(c,"UPDATE term_curriculum SET enrollment_ready=1,timetable_ready=1 WHERE term_curriculum_id=?",tc);
    }

    public void period(Connection c,int number,String name,String from,String until,LocalDate start) throws SQLException {
        query(c,"SELECT year_no FROM school_year ORDER BY year_no FOR UPDATE",r->r.getInt(1));
        var rows=query(c,"SELECT period_id FROM school_period WHERE period_no=? FOR UPDATE",r->r.getLong(1),number);
        if(rows.isEmpty()) {
            update(c,"INSERT INTO school_period(period_no) VALUES(?)",number);
            rows=query(c,"SELECT LAST_INSERT_ID()",r->r.getLong(1));
        }
        long id=rows.getFirst();
        changePeriod(c,id,start,tx -> update(tx,
                "INSERT INTO period_version(period_id,valid_from,period_name,starts_at,ends_at) VALUES(?,?,?,?,?)",
                id,start,name,from,until));
    }

    /** 年度ロック後、時限版の追加／訂正と未実績授業の作り直しを同じ取引で行う。 */
    public void changePeriod(Connection c,long id,LocalDate start,jp.m.multi.dao.Jdbc.Work write) throws SQLException {
        new DayChangeDao().rebuildPeriod(c,id,start,write);
        for(long template:query(c,"""
                SELECT DISTINCT p.template_id FROM weekly_placement p JOIN weekly_template w USING(template_id)
                WHERE p.period_id=? AND w.valid_to>=? AND NOT EXISTS (SELECT 1 FROM period_version v
                    WHERE v.period_id=p.period_id AND v.valid_from>? AND v.valid_from<=w.valid_from)
                """,r->r.getLong(1),id,start,start)) check(c,template);
    }

    public void check(Connection c,long id) throws SQLException {
        try (var s=c.prepareCall("CALL check_weekly_timetable(?)")) {
            s.setLong(1,id);
            s.execute();
        }
        // 別課程で日別変更済みの日も、実施枠を仮生成して検査。検査用の枠は残さない。
        var days = query(c,"""
                SELECT DISTINCT x.day_date FROM weekly_template t JOIN day_change x
                ON x.day_date BETWEEN t.valid_from AND t.valid_to
                JOIN school_calendar d ON d.day_date=x.day_date AND d.day_kind='OPEN'
                WHERE t.template_id=? ORDER BY x.day_date
                """,r->r.getObject(1,LocalDate.class),id);
        if (!days.isEmpty()) {
            var point = c.setSavepoint();
            var changes = new DayChangeDao();
            for (var d:days) changes.fillMissing(c,d);
            c.rollback(point);
            c.releaseSavepoint(point);
        }
    }
}
