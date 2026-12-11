package jp.m.multi.dao.academic;

/** 成績と出席予測で、片学期履修・休学・設定漏れを同じ条件で判別する。 */
final class StudentCourseSql {
    private StudentCourseSql() { }

    private static final String TERMS_AND_SUBJECTS = """
            WITH terms AS (
                SELECT n.term_no,t.term_id,t.starts_on,t.ends_on FROM (SELECT 1 term_no UNION ALL SELECT 2) n
                LEFT JOIN school_term t ON t.term_no=n.term_no AND t.year_no=?
            ), my_subjects AS (
                SELECT DISTINCT o.subject_id FROM enrollment e JOIN subject_offering o USING(offering_id)
                JOIN terms t ON t.term_id=e.term_id WHERE e.student_id=? AND o.subject_kind='SUBJECT'
            )
            """;
    private static final String SLOTS = """
            , slots AS (
                SELECT p.student_id,p.subject_id,t.term_no,t.starts_on,t.ends_on,m.term_curriculum_id,
                       tc.timetable_ready,m.status_code,ac.subject_name,o.requirement,
                       e.offering_id AS enrolled,
                       CASE WHEN g.published_at IS NOT NULL THEN g.score END AS public_score,
                       CASE WHEN g.offering_id IS NULL THEN 'MISSING'
                            WHEN g.published_at IS NULL THEN 'PRIVATE' ELSE 'PUBLIC' END AS state,
                       CASE WHEN x.exit_on < t.starts_on OR m.status_code='LEAVE' THEN 1
                            WHEN t.term_id IS NULL OR m.student_id IS NULL OR tc.enrollment_ready=0 THEN 0
                            WHEN ac.subject_id IS NULL THEN 1
                            WHEN IF(t.term_no=1,ac.first_planned,ac.second_planned) IS NULL THEN 0
                            WHEN IF(t.term_no=1,ac.first_planned,ac.second_planned)=1
                                 AND (o.offering_id IS NULL OR (o.requirement='REQUIRED' AND e.offering_id IS NULL)) THEN 0
                            ELSE 1 END AS ready
                FROM participants p CROSS JOIN terms t
                LEFT JOIN student_exit x ON x.student_id=p.student_id
                LEFT JOIN student_membership m ON m.student_id=p.student_id AND m.term_id=t.term_id
                LEFT JOIN term_curriculum tc ON tc.term_curriculum_id=m.term_curriculum_id
                LEFT JOIN annual_subject ac ON ac.curriculum_id=tc.curriculum_id AND ac.subject_id=p.subject_id
                LEFT JOIN subject_offering o ON o.term_curriculum_id=m.term_curriculum_id AND o.subject_id=p.subject_id
                LEFT JOIN enrollment e ON e.offering_id=o.offering_id AND e.student_id=p.student_id
                LEFT JOIN term_grade g ON g.offering_id=e.offering_id AND g.student_id=e.student_id
            )
            """;

    static final String FOR_COHORT = TERMS_AND_SUBJECTS + """
            , participants AS (
                SELECT DISTINCT e.student_id,o.subject_id FROM enrollment e
                JOIN subject_offering o USING(offering_id) JOIN my_subjects mine USING(subject_id)
                JOIN terms t ON t.term_id=e.term_id
            )
            """ + SLOTS;

    static final String FOR_STUDENT = TERMS_AND_SUBJECTS + """
            , participants AS (SELECT ? AS student_id,subject_id FROM my_subjects)
            """ + SLOTS;
}
