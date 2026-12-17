package jp.m.multi.dao.settings;

import static jp.m.multi.dao.Jdbc.query;
import static jp.m.multi.dao.Jdbc.update;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import jp.m.multi.dto.settings.SchoolSettings.*;

public final class SettingsDao {
    public Catalog catalog(Connection c) throws SQLException {
        return new Catalog(options(c,"SELECT year_no,year_no FROM school_year ORDER BY year_no DESC"),
            options(c,"SELECT department_id,department_name FROM department ORDER BY department_name"),
            options(c,"SELECT course_id,CONCAT(department_name,' / ',course_name) FROM course JOIN department USING(department_id) ORDER BY 2"),
            options(c,"SELECT class_id,CONCAT(year_no,'年度 ',class_name) FROM annual_class ORDER BY year_no DESC,class_name"),
            options(c,"SELECT subject_id,subject_name FROM subject ORDER BY subject_name"),
            options(c,"SELECT curriculum_id,CONCAT(year_no,'年度 ',course_name,' ',grade_level,'年 ',class_name) FROM annual_curriculum ORDER BY year_no DESC,course_name,grade_level"),
            query(c,"""
                    SELECT a.class_id,CONCAT(a.year_no,'年度 ',a.class_name),a.row_version,
                           (SELECT CONCAT(h.starts_on,'〜 ',s.family_name,' ',s.given_name)
                            FROM homeroom_assignment h JOIN staff s USING(staff_id)
                            WHERE h.class_id=a.class_id ORDER BY h.starts_on DESC LIMIT 1)
                    FROM annual_class a
                    ORDER BY a.year_no DESC,a.class_name
                    """,r->new Homeroom(r.getLong(1),r.getString(2),r.getLong(3),r.getString(4))));
    }

    public void homeroom(Connection c,long classroom,long staff,LocalDate start,long version,boolean replace) throws SQLException {
        if(update(c,"UPDATE annual_class SET row_version=row_version+1 WHERE class_id=? AND row_version=?",
                classroom,version)!=1)
            throw new IllegalArgumentException("担任の登録状況が変わりました。交代日を再確認してください。");
        // クラスをロックした後で次の交代日を求め、担当期間全体を検査する。
        LocalDate until=query(c,"""
                SELECT COALESCE(DATE_SUB((SELECT MIN(h.starts_on) FROM homeroom_assignment h
                    WHERE h.class_id=x.class_id AND h.starts_on>?),INTERVAL 1 DAY),
                    DATE(CONCAT(x.year_no+1,'-03-31')))
                FROM annual_class x WHERE x.class_id=?
                """,r->r.getObject(1,LocalDate.class),start,classroom).getFirst();
        requireEmployment(c,staff,start,until);
        if(replace) {
            int changed=update(c,"""
                    UPDATE homeroom_assignment h JOIN staff s ON s.staff_id=?
                    JOIN account a ON a.account_id=s.account_id
                    SET h.staff_id=s.staff_id,h.row_version=h.row_version+1
                    WHERE h.class_id=? AND h.starts_on=? AND h.starts_on>CURRENT_DATE
                      AND s.is_active AND a.is_active AND s.employment_status<>'RETIRED'
                      AND s.employment_start_date<=h.starts_on
                      AND (s.employment_end_date IS NULL OR s.employment_end_date>=h.starts_on)
                    """,staff,classroom,start);
            if(changed!=1) throw new IllegalArgumentException("訂正できるのは明日以降の登録済みの交代予定です。日付と担任を確認してください。");
            return;
        }
        int inserted=update(c,"""
                INSERT INTO homeroom_assignment(class_id,starts_on,staff_id)
                SELECT x.class_id,?,s.staff_id FROM annual_class x JOIN staff s ON s.staff_id=?
                JOIN account a USING(account_id)
                WHERE x.class_id=? AND x.year_no=YEAR(DATE_SUB(?,INTERVAL 3 MONTH))
                  AND ?>=CURRENT_DATE AND s.is_active AND a.is_active AND s.employment_status<>'RETIRED'
                  AND s.employment_start_date<=? AND (s.employment_end_date IS NULL OR s.employment_end_date>=?)
                """,start,staff,classroom,start,start,start,start);
        if(inserted!=1) throw new IllegalArgumentException("交代日は今日以降のクラス年度内とし、在籍中の担任を選択してください。");
    }

    private static void requireEmployment(Connection c,long staff,LocalDate start,LocalDate until) throws SQLException {
        if (query(c,"""
                SELECT staff_id FROM staff WHERE staff_id=? AND employment_start_date<=?
                  AND (employment_end_date IS NULL OR employment_end_date>=?) FOR SHARE
                """,r->r.getLong(1),staff,start,until).isEmpty())
            throw new IllegalArgumentException("担当期間（"+start+"〜"+until+"）を通して在籍する担任を選択してください。");
    }

    List<Option> options(Connection c,String sql) throws SQLException {
        return query(c,sql,r -> new Option(r.getLong(1),r.getString(2)));
    }

    // 一部の学期にしか課程がない年度では、指定された開始前の学期だけを補う。
    // 年度課程と学校年度の一致は同じSELECTと複合外部キーで保証する。
    static void ensureTermCurricula(Connection c,long curriculum,boolean first,boolean second) throws SQLException {
        if(!first && !second) return;
        var missing=query(c,"""
                SELECT t.term_id FROM annual_curriculum a JOIN school_term t USING(year_no)
                LEFT JOIN term_curriculum tc ON tc.curriculum_id=a.curriculum_id AND tc.term_id=t.term_id
                WHERE a.curriculum_id=? AND t.starts_on>CURRENT_DATE AND tc.term_curriculum_id IS NULL
                    AND IF(t.term_no=1,?,?) ORDER BY t.term_no FOR UPDATE
                """,r->r.getLong(1),curriculum,first,second);
        for(long term:missing) {
            update(c,"""
                    INSERT INTO term_curriculum(curriculum_id,term_id,year_no)
                    SELECT curriculum_id,?,year_no FROM annual_curriculum WHERE curriculum_id=?
                    """,term,curriculum);
        }
    }

    public void registerAcademic(Connection c,String kind,String name,long source,long target,int grade,String category)
            throws SQLException {
        switch (kind) {
            case "department" -> update(c,"INSERT INTO department(department_name) VALUES(?)",name);
            case "course" -> update(c,"INSERT INTO course(department_id,course_name) VALUES(?,?)",source,name);
            case "subject" -> update(c,"INSERT INTO subject(subject_name,subject_kind) VALUES(?,?)",name,category);
            case "class" -> {
                requireEmployment(c,target,LocalDate.of((int)source,4,1),LocalDate.of((int)source+1,3,31));
                update(c,"INSERT INTO annual_class(year_no,class_name) VALUES(?,?)",source,name);
                int inserted=update(c,"""
                        INSERT INTO homeroom_assignment(class_id,starts_on,staff_id)
                        SELECT LAST_INSERT_ID(),?,s.staff_id FROM staff s JOIN account a USING(account_id)
                        WHERE s.staff_id=? AND s.is_active AND a.is_active AND s.employment_status<>'RETIRED'
                        """,LocalDate.of((int)source,4,1),target);
                if (inserted!=1) throw new IllegalArgumentException("有効な担任を選択してください。");
            }
            case "program" -> {
                int count=update(c,"""
                        INSERT INTO annual_curriculum(year_no,course_id,grade_level,class_id)
                        SELECT year_no,?,?,class_id FROM annual_class WHERE class_id=?
                        """,source,grade,target);
                if (count!=1) throw new IllegalArgumentException("年度クラスを選択してください。");
                count=update(c,"""
                        INSERT INTO term_curriculum(curriculum_id,term_id,year_no)
                        SELECT a.curriculum_id,t.term_id,a.year_no FROM annual_curriculum a JOIN school_term t USING(year_no)
                        WHERE a.curriculum_id=LAST_INSERT_ID()
                        """);
                if (count!=2) throw new IllegalArgumentException("前後期の学期を設定してください。");
            }
            case "offering" -> {
                boolean first=!"second".equals(category);
                boolean second=!"first".equals(category);
                ensureTermCurricula(c,source,first,second);
                if (!query(c,"""
                        SELECT tc.term_id FROM term_curriculum tc JOIN school_term t USING(term_id)
                        WHERE tc.curriculum_id=? AND ((t.term_no=1 AND ?) OR (t.term_no=2 AND ?))
                            AND (tc.enrollment_ready=1 OR tc.timetable_ready=1 OR t.starts_on<=CURRENT_DATE) FOR UPDATE
                        """, r -> r.getLong(1),source,first,second).isEmpty())
                    throw new IllegalArgumentException("開講を追加できるのは、履修と時間割が未確定の開始前の学期です。");
                update(c,"INSERT INTO annual_subject(curriculum_id,subject_id,first_planned,second_planned) VALUES(?,?,?,?)",
                        source,target,first,second);
                int count=update(c,"""
                        INSERT INTO subject_offering(term_curriculum_id,curriculum_id,subject_id,subject_kind,requirement)
                        SELECT tc.term_curriculum_id,tc.curriculum_id,s.subject_id,s.subject_kind,?
                        FROM term_curriculum tc JOIN school_term t USING(term_id) JOIN subject s ON s.subject_id=?
                        WHERE tc.curriculum_id=? AND ((t.term_no=1 AND ?) OR (t.term_no=2 AND ?))
                        """,name,target,source,first,second);
                if (count!= (first && second ? 2 : 1)) throw new IllegalArgumentException("開講科目と学期を確認してください。");
                if ("REQUIRED".equals(name)) update(c,"""
                        INSERT INTO enrollment(offering_id,student_id,term_curriculum_id,term_id)
                        SELECT o.offering_id,m.student_id,m.term_curriculum_id,m.term_id
                        FROM subject_offering o JOIN student_membership m USING(term_curriculum_id)
                        WHERE o.curriculum_id=? AND o.subject_id=? AND m.status_code='ENROLLED'
                        """,source,target);
            }
            default -> throw new IllegalArgumentException("登録する項目を選択してください。");
        }
    }

    public void academicYear(Connection c, int year, LocalDate firstStart, LocalDate firstEnd,
                             LocalDate secondStart, LocalDate secondEnd) throws SQLException {
        update(c,"INSERT INTO school_year(year_no) VALUES(?)",year);
        // 年度、前後期、開校・休日を判定できる全日付を同じ取引で確定する。
        int days=query(c,"""
                SELECT COUNT(*) FROM school_calendar
                WHERE year_no=? AND day_kind IN ('OPEN','HOLIDAY')
                """,r->r.getInt(1),year).getFirst();
        if (days!=LocalDate.of(year+1,1,1).lengthOfYear()) {
            throw new IllegalArgumentException("年間カレンダーを作成できなかったため、年度の登録を取り消しました。");
        }
        update(c,"""
                INSERT INTO school_term(year_no,term_no,starts_on,ends_on) VALUES(?,1,?,?),(?,2,?,?)
                """,year,firstStart,firstEnd,year,secondStart,secondEnd);
    }

    public void addRoom(Connection c,String name,String use) throws SQLException {
        update(c,"INSERT INTO room(room_name,room_use) VALUES(?,?)",name,use);
    }

    public void addQualification(Connection c,String name) throws SQLException {
        update(c,"INSERT INTO qualification(qualification_name) VALUES(?)",name);
    }

    public School school(Connection c) throws SQLException {
        return query(c, """
                SELECT s.school_name,CAST(s.opens_at AS CHAR),CAST(s.closes_at AS CHAR),s.certificate_staff_id,
                       CONCAT(t.family_name,' ',t.given_name),t.is_active AND a.is_active AND t.employment_status<>'RETIRED',
                       s.row_version
                FROM school_setting s LEFT JOIN staff t ON s.certificate_staff_id=t.staff_id
                LEFT JOIN account a ON a.account_id=t.account_id WHERE s.setting_id=1
                """, r -> new School(r.getString(1), r.getString(2), r.getString(3), r.getObject(4,Long.class),
                    r.getString(5), r.getBoolean(6), r.getLong(7))).stream().findFirst().orElse(null);
    }

    public List<Option> contacts(Connection c) throws SQLException {
        return query(c, """
                SELECT t.staff_id,CONCAT(t.family_name,' ',t.given_name,'（',a.school_email,'）')
                FROM staff t JOIN account a USING(account_id)
                WHERE t.is_active=1 AND a.is_active=1 AND t.employment_status<>'RETIRED'
                ORDER BY t.family_name_kana,t.given_name_kana,t.staff_id
                """, r -> new Option(r.getLong(1), r.getString(2)));
    }

    public int setContact(Connection c, Long staffId, long version) throws SQLException {
        return update(c, """
                UPDATE school_setting SET certificate_staff_id=?,row_version=row_version+1
                WHERE setting_id=1 AND row_version=? AND (? IS NULL OR EXISTS (
                    SELECT 1 FROM staff t JOIN account a USING(account_id)
                    WHERE t.staff_id=? AND t.is_active=1 AND a.is_active=1 AND t.employment_status<>'RETIRED'))
                """, staffId, version, staffId, staffId);
    }

    public int setSchool(Connection c, String name, String opens, String closes, long version) throws SQLException {
        // 更新時は tr_school_setting_bu も未来予約と照合する（DBML 01、12）。
        if (version == -1) {
            return update(c, "INSERT INTO school_setting(setting_id,school_name,opens_at,closes_at) VALUES(1,?,?,?)",
                    name, opens, closes);
        }
        return update(c, """
                UPDATE school_setting SET school_name=?,opens_at=?,closes_at=?,row_version=row_version+1
                WHERE setting_id=1 AND row_version=?
                """, name, opens, closes, version);
    }

    // 設定画面の参照一覧。固定の列見出しと文字列だけを JSP に渡す。
    public Table load(Connection c, String tab) throws SQLException {
        return switch (tab) {
            case "index" -> table(c, List.of("年度","学期","開始日","終了日"), """
                    SELECT y.year_no,IF(n.term_no=1,'前期','後期'),t.starts_on,t.ends_on FROM school_year y
                    CROSS JOIN (SELECT 1 term_no UNION ALL SELECT 2) n
                    LEFT JOIN school_term t ON t.year_no=y.year_no AND t.term_no=n.term_no
                    ORDER BY y.year_no DESC,n.term_no LIMIT 2
                    """);
            case "curriculum" -> table(c, List.of("年度","学科・コース","学年","クラス","学期","履修","時間割"), """
                    SELECT ac.year_no,CONCAT(ac.department_name,' / ',ac.course_name),ac.grade_level,ac.class_name,
                           IF(n.term_no=1,'前期','後期'),IF(tc.enrollment_ready,'設定済み','設定未完了'),
                           IF(tc.timetable_ready,'設定済み','設定未完了')
                    FROM annual_curriculum ac CROSS JOIN (SELECT 1 term_no UNION ALL SELECT 2) n
                    LEFT JOIN school_term t ON t.year_no=ac.year_no AND t.term_no=n.term_no
                    LEFT JOIN term_curriculum tc ON tc.curriculum_id=ac.curriculum_id AND tc.term_id=t.term_id
                    ORDER BY ac.year_no DESC,ac.department_name,ac.course_name,ac.grade_level,n.term_no
                    """);
            case "timetable" -> table(c, List.of("時限","名称","適用開始日","開始時刻","終了時刻"), """
                    SELECT p.period_no,v.period_name,v.valid_from,v.starts_at,v.ends_at
                    FROM school_period p LEFT JOIN period_version v USING(period_id)
                    WHERE v.valid_from IS NULL OR v.valid_from=(
                        SELECT MAX(n.valid_from) FROM period_version n WHERE n.period_id=p.period_id)
                    ORDER BY p.period_no
                    """);
            case "classroom" -> table(c, List.of("教室","用途","座席表","適用開始日","行","列","使用可能席"), """
                    SELECT r.room_name,IF(r.room_use='CLASS','授業','選考予約'),
                           IF(r.room_use='CLASS',p.plan_name,'対象外'),v.valid_from,v.row_count,v.col_count,
                           (SELECT SUM(is_usable) FROM seat_position sp WHERE sp.layout_id=v.layout_id)
                    FROM room r LEFT JOIN seat_plan p USING(room_id) LEFT JOIN seat_layout v USING(plan_id)
                    WHERE v.valid_from IS NULL OR v.valid_from=(
                        SELECT MAX(n.valid_from) FROM seat_layout n WHERE n.plan_id=p.plan_id)
                    ORDER BY r.room_name,p.plan_name
                    """);
            case "certificate" -> table(c, List.of("資格名","受験記録","結果待ち","合格","不合格"), """
                    SELECT q.qualification_name,COUNT(a.attempt_id),COUNT(IF(a.result_code='PENDING',1,NULL)),
                           COUNT(IF(a.result_code='PASSED',1,NULL)),COUNT(IF(a.result_code='FAILED',1,NULL))
                    FROM qualification q LEFT JOIN qualification_attempt a USING(qualification_id)
                    GROUP BY q.qualification_id,q.qualification_name ORDER BY q.qualification_name
                    """);
            default -> throw new IllegalArgumentException("表示する設定を選択してください。");
        };
    }

    private Table table(Connection c, List<String> headers, String sql) throws SQLException {
        return new Table(headers, query(c, sql, r -> {
            List<String> row = new ArrayList<>();
            for (int i = 1; i <= headers.size(); i++) row.add(r.getString(i));
            return row;
        }));
    }
}
