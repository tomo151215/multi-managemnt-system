package jp.m.multi.dao.settings;

import static jp.m.multi.dao.Jdbc.query;
import static jp.m.multi.dao.Jdbc.update;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import jp.m.multi.dto.settings.SchoolSettings.Option;
import jp.m.multi.dto.settings.Setup.*;

public final class SetupDao {
    private final SettingsDao settings = new SettingsDao();

    /** 年度のみ先に設定した学校では、直近の学期とクラスを独立して探す。 */
    public Reference reference(Connection c) throws SQLException {
        var terms = query(c, """
                SELECT a.year_no,a.starts_on,a.ends_on,b.starts_on,b.ends_on
                FROM school_term a JOIN school_term b USING(year_no)
                WHERE a.term_no=1 AND b.term_no=2 ORDER BY a.year_no DESC LIMIT 1
                """, r -> new Dates(r.getInt(1),r.getObject(2,LocalDate.class),r.getObject(3,LocalDate.class),
                        r.getObject(4,LocalDate.class),r.getObject(5,LocalDate.class)));
        int latestYear = query(c,"SELECT MAX(year_no) FROM school_year",r->r.getInt(1)).getFirst();
        int groupYear = query(c,"SELECT MAX(year_no) FROM annual_class",r->r.getInt(1)).getFirst();
        return new Reference(settings.school(c), terms.isEmpty() ? null : terms.getFirst(), latestYear,
                settings.contacts(c), settings.options(c,"SELECT department_id,department_name FROM department ORDER BY 2,1"),
                settings.options(c,"""
                        SELECT course_id,CONCAT(department_name,' / ',course_name)
                        FROM course JOIN department USING(department_id) ORDER BY 2,1
                        """),
                settings.options(c,"SELECT subject_id,subject_name FROM subject WHERE subject_kind='SUBJECT' ORDER BY 2,1"),
                groupYear == 0 ? List.of() : groups(c,groupYear),
                query(c,"""
                        SELECT p.period_no,v.period_name,CAST(v.starts_at AS CHAR),CAST(v.ends_at AS CHAR),v.valid_from
                        FROM school_period p JOIN period_version v USING(period_id)
                        WHERE v.valid_from=(SELECT MAX(w.valid_from) FROM period_version w WHERE w.period_id=p.period_id)
                        ORDER BY p.period_no
                        """,r->new Period(r.getInt(1),r.getString(2),r.getString(3),r.getString(4),r.getObject(5,LocalDate.class))),
                settings.options(c,"SELECT room_id,room_name FROM room WHERE room_use='CLASS' ORDER BY 2,1"));
    }

    private List<Group> groups(Connection c, int year) throws SQLException {
        // 課程・科目の数が増えても SELECT の回数を一定にする。各学期で異なる必選区分を保持。
        var subjects = new HashMap<Long,List<Offering>>();
        query(c,"""
                SELECT a.curriculum_id,a.subject_id,s.subject_name,a.first_planned,a.second_planned,
                       MAX(IF(t.term_no=1,o.requirement,NULL)),MAX(IF(t.term_no=2,o.requirement,NULL)),a.row_version
                FROM annual_subject a JOIN annual_curriculum ac USING(curriculum_id)
                JOIN subject s USING(subject_id)
                LEFT JOIN subject_offering o ON o.curriculum_id=a.curriculum_id AND o.subject_id=a.subject_id
                LEFT JOIN term_curriculum tc USING(term_curriculum_id)
                LEFT JOIN school_term t USING(term_id)
                WHERE ac.year_no=?
                GROUP BY a.curriculum_id,a.subject_id,s.subject_name,a.first_planned,a.second_planned,a.row_version
                ORDER BY a.curriculum_id,a.subject_id
                """,r->subjects.computeIfAbsent(r.getLong(1),k->new ArrayList<>()).add(
                        new Offering(r.getLong(2),r.getString(3),r.getObject(4,Boolean.class),r.getObject(5,Boolean.class),
                                r.getString(6),r.getString(7),r.getLong(8))),year);
        var programs = new HashMap<Long,List<Program>>();
        query(c,"""
                SELECT ac.class_id,ac.curriculum_id,ac.course_id,CONCAT(d.department_name,' / ',co.course_name),
                       ac.grade_level,ac.row_version
                FROM annual_curriculum ac JOIN course co USING(course_id)
                JOIN department d ON d.department_id=co.department_id
                WHERE ac.year_no=? ORDER BY ac.class_id,ac.curriculum_id
                """,r->programs.computeIfAbsent(r.getLong(1),k->new ArrayList<>()).add(
                        new Program(r.getLong(2),r.getLong(3),r.getString(4),r.getInt(5),r.getLong(6),
                                subjects.getOrDefault(r.getLong(2),List.of()))),year);
        return query(c,"""
                SELECT a.class_id,a.class_name,a.row_version,
                       (SELECT h.staff_id FROM homeroom_assignment h WHERE h.class_id=a.class_id
                        ORDER BY h.starts_on DESC LIMIT 1)
                FROM annual_class a WHERE a.year_no=? ORDER BY a.class_name,a.class_id
                """,r->new Group(r.getLong(1),year,r.getString(2),r.getLong(4),r.getLong(3),
                        programs.getOrDefault(r.getLong(1),List.of())),year);
    }

    public long lastId(Connection c) throws SQLException {
        return query(c,"SELECT LAST_INSERT_ID()",r->r.getLong(1)).getFirst();
    }

    public long program(Connection c,long group,long course,int grade) throws SQLException {
        settings.registerAcademic(c,"program",null,course,group,grade,null);
        return query(c,"SELECT curriculum_id FROM annual_curriculum WHERE class_id=? AND course_id=? AND grade_level=?",
                r->r.getLong(1),group,course,grade).getFirst();
    }

    public void copyOfferings(Connection c,Program previous,long target) throws SQLException {
        int annual = update(c,"""
                INSERT INTO annual_subject(curriculum_id,subject_id,first_planned,second_planned)
                SELECT ?,subject_id,first_planned,second_planned FROM annual_subject WHERE curriculum_id=?
                """,target,previous.id());
        int opened = update(c,"""
                INSERT INTO subject_offering(term_curriculum_id,curriculum_id,subject_id,subject_kind,requirement)
                SELECT n.term_curriculum_id,n.curriculum_id,o.subject_id,o.subject_kind,o.requirement
                FROM subject_offering o JOIN term_curriculum p USING(term_curriculum_id)
                JOIN school_term t USING(term_id) JOIN term_curriculum n ON n.curriculum_id=?
                JOIN school_term nt ON nt.term_id=n.term_id AND nt.term_no=t.term_no
                WHERE o.curriculum_id=?
                """,target,previous.id());
        int expected = previous.offerings().stream().mapToInt(o->(o.first()==null?0:1)+(o.second()==null?0:1)).sum();
        if (annual!=previous.offerings().size() || opened!=expected)
            throw new IllegalArgumentException("開講計画が変更されました。年度セットアップをやり直してください。");
    }

    public long homeroomSubject(Connection c) throws SQLException {
        var hr = query(c,"SELECT subject_id FROM subject WHERE subject_kind='HR' ORDER BY subject_id DESC LIMIT 1",
                r->r.getLong(1));
        if (!hr.isEmpty()) return hr.getFirst();
        settings.registerAcademic(c,"subject","朝HR",0,0,0,"HR");
        return lastId(c);
    }

    public List<Term> terms(Connection c) throws SQLException {
        return query(c,"SELECT term_id,year_no,term_no FROM school_term ORDER BY year_no DESC,term_no",
                r->new Term(r.getLong(1),r.getInt(2),r.getInt(3)));
    }

    public Progress progress(Connection c,int year) throws SQLException {
        // 週時間割のパラメーターは学期IDではなく当該年度の学期課程ID。
        var choices=query(c,"""
                SELECT tc.term_curriculum_id,t.term_no,
                       CONCAT(a.department_name,' / ',a.course_name,' / ',a.grade_level,' / ',a.class_name)
                FROM term_curriculum tc JOIN school_term t USING(term_id,year_no)
                JOIN annual_curriculum a USING(curriculum_id,year_no)
                WHERE tc.year_no=?
                ORDER BY t.term_no,a.department_name,a.course_name,a.grade_level,tc.term_curriculum_id
                """,r->new WeeklyChoice(r.getLong(1),r.getInt(2),r.getString(3)),year);
        return query(c,"""
                SELECT y.year_no,
                   (SELECT COUNT(*) FROM annual_class a WHERE a.year_no=y.year_no),
                   (SELECT COUNT(*) FROM annual_curriculum a WHERE a.year_no=y.year_no),
                   (SELECT COUNT(*) FROM subject_offering o JOIN term_curriculum tc USING(term_curriculum_id)
                       WHERE tc.year_no=y.year_no),
                   (SELECT COUNT(*) FROM student_membership m JOIN term_curriculum tc USING(term_curriculum_id)
                       WHERE tc.year_no=y.year_no),
                   (SELECT COUNT(*) FROM enrollment e JOIN term_curriculum tc USING(term_curriculum_id)
                       WHERE tc.year_no=y.year_no),
                   (SELECT COUNT(*) FROM account WHERE account_type='STAFF' AND is_active),
                   (SELECT COUNT(*) FROM account WHERE account_type='STUDENT' AND is_active),
                   (SELECT COUNT(*) FROM school_period),
                   (SELECT COUNT(*) FROM room WHERE room_use='CLASS'),
                   (SELECT COUNT(*) FROM seat_layout l JOIN seat_plan p USING(plan_id)
                       JOIN annual_class a USING(class_id) WHERE a.year_no=y.year_no),
                   (SELECT COUNT(*) FROM weekly_template w JOIN term_curriculum tc USING(term_curriculum_id)
                       WHERE tc.year_no=y.year_no)
                FROM school_year y WHERE y.year_no=?
                """,r->new Progress(r.getInt(1),r.getInt(2),r.getInt(3),r.getInt(4),r.getInt(5),r.getInt(6),
                        r.getInt(7),r.getInt(8),r.getInt(9),r.getInt(10),r.getInt(11),r.getInt(12),choices),year)
                .stream().findFirst().orElseThrow(()->new IllegalArgumentException("年度を選択してください。"));
    }
}
