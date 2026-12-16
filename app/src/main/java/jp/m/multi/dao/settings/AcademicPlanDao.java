package jp.m.multi.dao.settings;

import static jp.m.multi.dao.Jdbc.query;
import static jp.m.multi.dao.Jdbc.update;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ConcurrentModificationException;
import java.util.List;
import jp.m.multi.dto.settings.AcademicPlan.*;
import jp.m.multi.dto.settings.SchoolSettings.Option;
import jp.m.multi.dao.academic.EnrollmentDao;
import jp.m.multi.dao.timetable.WeeklyDao;

public final class AcademicPlanDao {
    public List<Integer> years(Connection c) throws SQLException {
        return query(c,"SELECT year_no FROM school_year ORDER BY year_no DESC",r->r.getInt(1));
    }

    public List<Term> terms(Connection c, int year, boolean lock) throws SQLException {
        if(lock) query(c,"SELECT year_no FROM school_year WHERE year_no=? FOR UPDATE",r->r.getInt(1),year);
        return query(c,"""
                SELECT term_id,term_no,starts_on,ends_on,row_version
                FROM school_term WHERE year_no=? ORDER BY term_no
                """+(lock?" FOR UPDATE":""),r-> new Term(r.getLong(1),r.getInt(2),r.getObject(3,LocalDate.class),
                    r.getObject(4,LocalDate.class),r.getLong(5)),year);
    }

    public List<Course> courses(Connection c,int year) throws SQLException {
        return query(c,"""
                SELECT curriculum_id,course_id,grade_level,class_id,
                    CONCAT(department_name,' ／ ',course_name,' ',grade_level,'年 ',class_name),row_version
                FROM annual_curriculum WHERE year_no=? ORDER BY department_name,course_name,grade_level
                """,r->new Course(r.getLong(1),r.getLong(2),r.getInt(3),r.getLong(4),r.getString(5),r.getLong(6)),year);
    }

    public List<Option> choices(Connection c) throws SQLException {
        return query(c,"SELECT course_id,CONCAT(department_name,' ／ ',course_name) FROM course JOIN department USING(department_id) ORDER BY 2",
                r->new Option(r.getLong(1),r.getString(2)));
    }

    public List<Option> classes(Connection c,int year) throws SQLException {
        return query(c,"SELECT class_id,class_name FROM annual_class WHERE year_no=? ORDER BY class_name",
                r->new Option(r.getLong(1),r.getString(2)),year);
    }

    public List<Offering> offerings(Connection c,long curriculum) throws SQLException {
        return query(c,"""
                SELECT a.subject_id,a.subject_name,s.subject_kind='HR',
                  COALESCE(MAX(IF(t.term_no=1,o.requirement,NULL)),IF(a.first_planned=0,'OFF','MISSING')),
                  COALESCE(MAX(IF(t.term_no=2,o.requirement,NULL)),IF(a.second_planned=0,'OFF','MISSING')),a.row_version
                FROM annual_subject a JOIN subject s USING(subject_id)
                LEFT JOIN subject_offering o USING(curriculum_id,subject_id)
                LEFT JOIN term_curriculum tc ON tc.term_curriculum_id=o.term_curriculum_id
                LEFT JOIN school_term t ON t.term_id=tc.term_id
                WHERE a.curriculum_id=? GROUP BY a.subject_id,a.subject_name,s.subject_kind,
                    a.first_planned,a.second_planned,a.row_version ORDER BY a.subject_name
                """,r->new Offering(r.getLong(1),r.getString(2),r.getBoolean(3),r.getString(4),
                        r.getString(5),r.getLong(6)),curriculum);
    }

    public List<Period> periods(Connection c,LocalDate today) throws SQLException {
        return query(c,"""
                SELECT p.period_id,p.period_no,v.valid_from,v.period_name,CAST(v.starts_at AS CHAR),
                    CAST(v.ends_at AS CHAR),v.row_version
                FROM school_period p JOIN period_version v USING(period_id)
                WHERE v.valid_from>? ORDER BY v.valid_from,p.period_no
                """,r->new Period(r.getLong(1),r.getInt(2),r.getObject(3,LocalDate.class),r.getString(4),
                        r.getString(5),r.getString(6),r.getLong(7)),today);
    }

    private static void applied(int rows) {
        if(rows!=1) throw new ConcurrentModificationException("登録内容が変わりました。再表示して確認してください。");
    }

    public void changeTerm(Connection c,Term term,LocalDate start,LocalDate end) throws SQLException {
        for(long student:query(c,"""
                SELECT student_id FROM student_membership WHERE term_id=? AND status_code='LEAVE' FOR SHARE
                """,r->r.getLong(1),term.id())) EnrollmentDao.checkLeave(c,student,start,end);
        // 異動の登録後に学期を動かす場合にも、卒退学日以降に新たな所属を作らない。
        if(!query(c,"""
                SELECT m.student_id FROM student_membership m JOIN student_exit x USING(student_id)
                WHERE m.term_id=? AND x.exit_on<=? LIMIT 1 FOR SHARE
                """,r->r.getLong(1),term.id(),start).isEmpty())
            throw new IllegalArgumentException("変更後の学期開始日までに卒業・退学する生徒が所属しています。日付と所属を確認してください。");
        if(!query(c,"""
                SELECT x.change_id FROM term_curriculum tc JOIN day_change x USING(term_curriculum_id)
                WHERE tc.term_id=? AND x.day_date NOT BETWEEN ? AND ? LIMIT 1 FOR SHARE
                """,r->r.getLong(1),term.id(),start,end).isEmpty())
            throw new IllegalArgumentException("学期外になる日別変更があります。対象日の時間割を先に確認してください。");
        // 選択授業専用の版は、その開講学期の範囲でしか利用できない。
        if(!query(c,"""
                SELECT v.layout_id FROM term_curriculum tc JOIN subject_offering o USING(term_curriculum_id)
                JOIN seat_plan p ON p.offering_id=o.offering_id JOIN seat_layout v ON v.plan_id=p.plan_id
                WHERE tc.term_id=? AND v.valid_from NOT BETWEEN ? AND ? LIMIT 1 FOR SHARE
                """,r->r.getLong(1),term.id(),start,end).isEmpty())
            throw new IllegalArgumentException("選択授業用の座席表版が学期外になります。適用開始日を確認してください。");
        applied(update(c,"""
                UPDATE school_term SET starts_on=?,ends_on=?,row_version=row_version+1
                WHERE term_id=? AND row_version=? AND starts_on>CURRENT_DATE AND ?>CURRENT_DATE
                """,start,end,term.id(),term.version(),start));
        update(c,"UPDATE term_curriculum SET timetable_ready=0,row_version=row_version+1 WHERE term_id=?",term.id());
    }

    public void changePeriod(Connection c,long period,LocalDate start,String name,String from,String until,long version)
            throws SQLException {
        query(c,"SELECT year_no FROM school_year ORDER BY year_no FOR UPDATE",r->r.getInt(1));
        new WeeklyDao().changePeriod(c,period,start,tx -> applied(update(tx,"""
                UPDATE period_version SET period_name=?,starts_at=?,ends_at=?,row_version=row_version+1
                WHERE period_id=? AND valid_from=? AND row_version=? AND valid_from>CURRENT_DATE
                """,name,from,until,period,start,version)));
    }

    // 年度課程の名称スナップショットはDBで変更禁止。参照がない未使用課程だけを同一取引で再作成。
    public void rebuild(Connection c,int year,long curriculum,long version,long course,int grade,long classroom) throws SQLException {
        applied(query(c,"""
                SELECT curriculum_id FROM annual_curriculum WHERE year_no=? AND curriculum_id=? AND row_version=? FOR UPDATE
                """,r->r.getLong(1),year,curriculum,version).size());
        if(query(c,"SELECT class_id FROM annual_class WHERE class_id=? AND year_no=? FOR SHARE",
                r->r.getLong(1),classroom,year).isEmpty())
            throw new IllegalArgumentException("同じ年度のクラスを選んでください。");
        update(c,"DELETE FROM term_curriculum WHERE curriculum_id=?",curriculum);
        applied(update(c,"DELETE FROM annual_curriculum WHERE curriculum_id=? AND row_version=?",curriculum,version));
        new SettingsDao().registerAcademic(c,"program",null,course,classroom,grade,null);
    }

    public void changeOffering(Connection c,int year,long curriculum, Offering previous,String first,String second)
            throws SQLException {
        SettingsDao.ensureTermCurricula(c,curriculum,
                !previous.first().equals(first) && !"OFF".equals(first),
                !previous.second().equals(second) && !"OFF".equals(second));
        var terms=query(c,"""
                SELECT tc.term_curriculum_id FROM annual_curriculum a JOIN school_term t USING(year_no)
                LEFT JOIN term_curriculum tc ON tc.curriculum_id=a.curriculum_id AND tc.term_id=t.term_id
                WHERE a.curriculum_id=? AND a.year_no=? ORDER BY t.term_no FOR UPDATE
                """,r->r.getLong(1),curriculum,year);
        if(terms.size()!=2) throw new IllegalArgumentException("前後期の課程を確認してください。");
        long subject=previous.subject();
        String[] before={previous.first(),previous.second()}, after={first,second};
        for(int i=0;i<2;i++) {
            if(before[i].equals(after[i])) continue;
            if("OFF".equals(after[i]))
                update(c,"DELETE FROM subject_offering WHERE term_curriculum_id=? AND subject_id=?",terms.get(i),subject);
        }
        if("OFF".equals(first) && "OFF".equals(second)) {
            applied(update(c,"DELETE FROM annual_subject WHERE curriculum_id=? AND subject_id=? AND row_version=?",
                    curriculum,subject,previous.version()));
        } else {
            // 未設定（NULL）と開講予定で開講行がない場合の両方を、変更しない学期ではそのまま残す。
            applied(update(c,"""
                    UPDATE annual_subject SET first_planned=IF(?,first_planned,?),
                        second_planned=IF(?,second_planned,?),row_version=row_version+1
                    WHERE curriculum_id=? AND subject_id=? AND row_version=?
                    """,before[0].equals(first),!"OFF".equals(first),before[1].equals(second),
                    !"OFF".equals(second),curriculum,subject,previous.version()));
        }
        for(int i=0;i<2;i++) {
            if(before[i].equals(after[i])) continue;
            long tc=terms.get(i);
            if(tc==0) {
                if("OFF".equals(after[i])) continue;
                throw new IllegalArgumentException("開講先の学期課程がありません。学期と年度を確認してください。");
            }
            if(!"OFF".equals(after[i])) {
                if("OFF".equals(before[i]) || "MISSING".equals(before[i])) {
                    applied(update(c,"""
                            INSERT INTO subject_offering(term_curriculum_id,curriculum_id,subject_id,subject_kind,requirement)
                            SELECT ?,?,subject_id,subject_kind,? FROM subject WHERE subject_id=?
                            """,tc,curriculum,after[i],subject));
                } else {
                    if("REQUIRED".equals(after[i]) && !query(c,"""
                            SELECT p.plan_id FROM subject_offering o JOIN seat_plan p USING(offering_id)
                            WHERE o.term_curriculum_id=? AND o.subject_id=? LIMIT 1 FOR SHARE
                            """,r->r.getLong(1),tc,subject).isEmpty())
                        throw new IllegalArgumentException("選択授業用の座席表が登録されているため、必修へ変更できません。");
                    applied(update(c,"""
                            UPDATE subject_offering SET requirement=?,row_version=row_version+1
                            WHERE term_curriculum_id=? AND subject_id=?
                            """,after[i],tc,subject));
                }
                if("REQUIRED".equals(after[i])) {
                    if(!query(c,"""
                            SELECT l.lesson_id FROM lesson l JOIN subject_offering o ON o.offering_id=l.offering_id
                            WHERE o.term_curriculum_id=? AND o.subject_id=? LIMIT 1 FOR SHARE
                            """,r->r.getLong(1),tc,subject).isEmpty())
                        throw new IllegalArgumentException("授業名簿が生成されています。名簿を維持するため必修への変更を中止しました。");
                    update(c,"""
                            INSERT INTO enrollment(offering_id,student_id,term_curriculum_id,term_id)
                            SELECT o.offering_id,m.student_id,m.term_curriculum_id,m.term_id
                            FROM subject_offering o JOIN student_membership m USING(term_curriculum_id)
                            WHERE o.term_curriculum_id=? AND o.subject_id=? AND m.status_code='ENROLLED'
                            """,tc,subject);
                    var check=new WeeklyDao();
                    for(var w:check.templates(c,tc)) check.check(c,w.id());
                }
            }
            update(c,"UPDATE term_curriculum SET enrollment_ready=0,timetable_ready=0,row_version=row_version+1 WHERE term_curriculum_id=?",tc);
        }
    }
}
