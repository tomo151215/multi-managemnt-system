package jp.m.multi.dao.career;

import static jp.m.multi.dao.Jdbc.query;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import jp.m.multi.dto.career.Career.*;

public final class CareerDao {
    private static final String APPLICATION = """
            SELECT a.application_id,CONCAT(s.student_number,' ',s.family_name,' ',s.given_name),
                   c.company_name,COALESCE(p.progress_code,'CONSIDERING'),a.opened_on,a.memo,a.row_version,
                   COALESCE(p.sequence_no,0),o.office_name,CONCAT(o.prefecture,' ',o.address)
            FROM job_application a JOIN student s USING(student_id) JOIN company c USING(company_id)
            LEFT JOIN company_office o ON o.company_id=a.company_id AND o.office_id=a.office_id
            LEFT JOIN application_progress p ON p.application_id=a.application_id AND p.sequence_no=(
                SELECT MAX(last_row.sequence_no) FROM application_progress last_row WHERE last_row.application_id=a.application_id)
            WHERE (?=0 OR a.student_id=?)
            """;

    private static Application map(java.sql.ResultSet r) throws SQLException {
        return new Application(r.getLong(1),r.getString(2),r.getString(3),r.getString(4),
                r.getObject(5,LocalDate.class),r.getString(6),r.getLong(7),r.getInt(8),r.getString(9),r.getString(10));
    }

    /** ホームでは実応募済みの進行中案件をページ制限なしで返す。 */
    public List<Application> activeApplications(Connection c, long student) throws SQLException {
        if (student <= 0) throw new SecurityException();
        return query(c, APPLICATION + """
                AND p.progress_code IN ('APPLIED','SELECTING','INFORMAL_OFFER','OFFER')
                ORDER BY a.opened_on DESC, a.application_id DESC
                """, CareerDao::map, student, student);
    }

    public List<Application> applications(Connection c, long owner, Filter f, List<Counts> students) throws SQLException {
        // 担任対象をページ分割前に適用する。氏名や入力値をSQLに連結しない。
        if (f.mine() && students.isEmpty()) return List.of();
        var scope = f.mine() ? " AND a.student_id IN (" +
                String.join(",", java.util.Collections.nCopies(students.size(), "?")) + ")" : "";
        var args = new java.util.ArrayList<Object>();
        java.util.Collections.addAll(args,owner,owner,f.search(),f.state(),f.state(),f.kind(),f.result(),
                f.kind(),f.kind(),f.result(),f.result());
        if (f.mine()) students.forEach(student -> args.add(student.studentId()));
        args.add((f.page()-1L)*30);
        return query(c, APPLICATION + """
                AND LOCATE(?, CONCAT(s.student_number,s.family_name,s.given_name,c.company_name,c.name_kana))>0
                AND (?='' OR COALESCE(p.progress_code,'CONSIDERING')=?)
                AND ((?='' AND ?='') OR EXISTS(SELECT 1 FROM selection_step d
                    WHERE d.application_id=a.application_id AND (?='' OR d.selection_kind=?)
                    AND (?='' OR d.result_code=?)))
                """ + scope + " ORDER BY a.opened_on DESC,a.application_id DESC LIMIT 31 OFFSET ?",
                CareerDao::map, args.toArray());
    }

    /** 応募一覧で認可された案件だけを1回で取得する。 */
    public java.util.Map<Long,List<Stage>> stages(Connection c,List<Application> apps) throws SQLException {
        if(apps.isEmpty()) return java.util.Map.of();
        String params=String.join(",",java.util.Collections.nCopies(apps.size(),"?"));
        return query(c,"SELECT application_id,selection_kind,other_name,state_code,result_code FROM selection_step "
                +"WHERE application_id IN ("+params+") ORDER BY application_id,sort_no",
                r->new Stage(r.getLong(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5)),
                apps.stream().map(Application::id).toArray())
                .stream().collect(java.util.stream.Collectors.groupingBy(Stage::application));
    }

    public Detail detail(Connection c, long owner, long id) throws SQLException {
        var app = query(c, APPLICATION + " AND a.application_id=?", CareerDao::map, owner,owner,id)
                .stream().findFirst().orElseThrow(SecurityException::new);
        var steps = query(c, """
                SELECT d.selection_id,d.sort_no,d.selection_kind,d.other_name,d.starts_at,d.ends_at,d.schedule_note,
                       d.state_code,d.result_code,d.venue_code,d.venue_detail,d.row_version,b.room_id,r.room_name,
                       b.selection_id IS NOT NULL AND d.state_code='PLANNED' AND d.starts_at>CURRENT_TIMESTAMP(6)
                FROM selection_step d LEFT JOIN school_booking b USING(selection_id) LEFT JOIN room r USING(room_id)
                WHERE d.application_id=? ORDER BY d.sort_no
                """, r -> new Step(r.getLong(1),r.getLong(2),r.getString(3),r.getString(4),r.getString(5),r.getString(6),
                    r.getString(7),r.getString(8),r.getString(9),r.getString(10),r.getString(11),r.getLong(12),
                    r.getObject(13,Long.class),r.getString(14),r.getBoolean(15)),id);
        var questions = query(c, """
                SELECT q.qa_id,q.selection_id,q.sort_no,q.question_text,q.answer_text,q.row_version
                FROM selection_qa q JOIN selection_step d USING(selection_id) WHERE d.application_id=?
                ORDER BY q.selection_id,q.sort_no
                """, r -> new Question(r.getLong(1),r.getLong(2),r.getInt(3),r.getString(4),r.getString(5),r.getLong(6)),id);
        var history = query(c, """
                SELECT progress_code,recorded_at,selection_id FROM application_progress
                WHERE application_id=? ORDER BY sequence_no
                """, r -> new Progress(r.getString(1),r.getObject(2,java.time.LocalDateTime.class),
                        r.getObject(3,Long.class)),id);
        return new Detail(app,steps,questions,history);
    }

    public Companies companies(Connection c, long selected, String search) throws SQLException {
        var offices = query(c, """
                SELECT o.company_id,o.office_id,o.office_name,o.prefecture,o.address,o.row_version
                FROM company_office o JOIN company c USING(company_id)
                WHERE LOCATE(?,CONCAT(c.company_name,c.name_kana))>0 OR c.company_id=?
                ORDER BY o.company_id,o.prefecture,o.office_name,o.office_id
                """, r -> java.util.Map.entry(r.getLong(1),new Office(r.getLong(2),r.getString(3),r.getString(4),
                        r.getString(5),r.getLong(6))),search,selected).stream().collect(java.util.stream.Collectors.groupingBy(
                        java.util.Map.Entry::getKey,java.util.stream.Collectors.mapping(java.util.Map.Entry::getValue,
                                java.util.stream.Collectors.toList())));
        var companies = query(c, """
                SELECT company_id,company_name,name_kana,website,row_version FROM company
                WHERE LOCATE(?,CONCAT(company_name,name_kana))>0 OR company_id=? ORDER BY name_kana,company_id
                """, r -> new Company(r.getLong(1),r.getString(2),r.getString(3),r.getString(4),r.getLong(5),
                        offices.getOrDefault(r.getLong(1),List.of())),search,selected);
        var company = companies.stream().filter(row -> row.id()==selected).findFirst().orElse(null);
        return new Companies(companies,company,company==null ? List.of() : company.offices());
    }

    // 母集団は当日の在籍者。履歴のない案件は応募数に含めず、内々定→内定も案件1件として数える。
    public List<Counts> cohort(Connection c) throws SQLException {
        return query(c, """
                WITH activity AS (
                  SELECT a.student_id,a.application_id, MAX(p.progress_code IN ('OFFER','INFORMAL_OFFER')) offered,
                         MAX(p.sequence_no) latest
                  FROM job_application a JOIN application_progress p USING(application_id)
                  GROUP BY a.student_id,a.application_id
                ), totals AS (
                  SELECT x.student_id,COUNT(*) applications,SUM(p.progress_code IN ('OFFER','INFORMAL_OFFER')) current_offers,
                         SUM(x.offered) offers FROM activity x JOIN application_progress p
                    ON p.application_id=x.application_id AND p.sequence_no=x.latest GROUP BY x.student_id
                )
                SELECT s.student_id,CONCAT(s.student_number,' ',s.family_name,' ',s.given_name),
                       ac.course_id,ac.department_id,ac.class_id,ac.grade_level,
                       COALESCE(n.applications,0),COALESCE(n.current_offers,0),COALESCE(n.offers,0),
                       (SELECT h.staff_id FROM homeroom_assignment h
                        WHERE h.class_id=ac.class_id AND h.starts_on<=CURRENT_DATE
                        ORDER BY h.starts_on DESC LIMIT 1)
                FROM student_membership m JOIN school_term t USING(term_id)
                JOIN student s USING(student_id) JOIN term_curriculum tc ON m.term_curriculum_id=tc.term_curriculum_id
                JOIN annual_curriculum ac ON ac.curriculum_id=tc.curriculum_id
                LEFT JOIN student_exit e ON e.student_id=m.student_id LEFT JOIN totals n ON n.student_id=m.student_id
                WHERE CURRENT_DATE BETWEEN t.starts_on AND t.ends_on AND m.status_code='ENROLLED'
                  AND (e.exit_on IS NULL OR e.exit_on>CURRENT_DATE) ORDER BY s.student_number
                """, r -> new Counts(r.getLong(1),r.getString(2),r.getLong(3),r.getLong(4),r.getLong(5),r.getInt(6),
                    r.getInt(7),r.getInt(8),r.getInt(9),r.getLong(10)));
    }
}
