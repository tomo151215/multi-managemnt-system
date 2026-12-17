-- 手動登録後の検証DB用。必要に応じて基準日・対象生徒・学年を変更する。
-- EXPLAIN ANALYZE の actual time は、当該DB・キャッシュ・並列度での実測値。
SET time_zone = '+09:00';
SET @as_of = CURRENT_DATE;
SET @year_no = YEAR(DATE_SUB(@as_of, INTERVAL 3 MONTH));
SET @student = (SELECT MIN(student_id) FROM student);
SET @grade = 1;

-- §6–7 本人の科目別コマ数。未確定授業・HR・試験を分母と分子の両方から除く。
EXPLAIN ANALYZE
SELECT o.subject_id, COUNT(*) AS total_periods,
       SUM(a.attendance_code IN ('PRESENT','EXCUSED')) AS credited_periods
FROM attendance a JOIN completed_lesson l USING(lesson_id)
JOIN subject_offering o ON o.offering_id=l.offering_id
WHERE a.student_id=@student AND l.day_date BETWEEN MAKEDATE(@year_no,1) + INTERVAL 3 MONTH AND @as_of
  AND l.counts_as_period=1
GROUP BY o.subject_id;

-- §8.2 生徒向け。母集団の順位・統計を計算してから本人分を抽出する。
EXPLAIN ANALYZE
WITH marks AS (
    SELECT e.term_id,o.subject_id,g.student_id,g.score,
           RANK() OVER cohort_rank AS standing,
           AVG(g.score) OVER cohort AS mu,STDDEV_POP(g.score) OVER cohort AS sigma
    FROM term_grade g JOIN enrollment e USING(offering_id,student_id)
    JOIN subject_offering o ON o.offering_id=g.offering_id JOIN school_term t ON t.term_id=e.term_id
    WHERE t.year_no=@year_no AND @as_of BETWEEN t.starts_on AND t.ends_on AND g.published_at IS NOT NULL
    WINDOW cohort AS (PARTITION BY e.term_id,o.subject_id),
           cohort_rank AS (cohort ORDER BY g.score DESC)
)
SELECT subject_id,score,standing,ROUND(mu,2) AS mean_score,
       ROUND(50+10*(score-mu)/NULLIF(sigma,0),2) AS deviation
FROM marks WHERE student_id=@student;

-- §10.3 対象年度の同学年（全学科）。応募0件の在籍者を含める。
EXPLAIN ANALYZE
WITH population AS (
    SELECT m.student_id FROM student_membership m JOIN school_term t USING(term_id)
    JOIN term_curriculum tc ON tc.term_curriculum_id=m.term_curriculum_id
    JOIN annual_curriculum c ON c.curriculum_id=tc.curriculum_id
    LEFT JOIN student_exit x ON x.student_id=m.student_id
    WHERE t.year_no=@year_no AND @as_of BETWEEN t.starts_on AND t.ends_on
      AND c.grade_level=@grade AND m.status_code='ENROLLED' AND (x.exit_on IS NULL OR x.exit_on>@as_of)
), history AS (
    SELECT p.*,ROW_NUMBER() OVER(PARTITION BY p.application_id ORDER BY p.sequence_no DESC) AS latest
    FROM application_progress p JOIN job_application j USING(application_id)
    JOIN population m ON m.student_id=j.student_id WHERE p.recorded_at<DATE_ADD(@as_of,INTERVAL 1 DAY)
), per_case AS (
    SELECT application_id,MAX(progress_code='APPLIED') AS applied,
           MAX(latest=1 AND progress_code IN ('OFFER','INFORMAL_OFFER')) AS current_offer,
           MAX(progress_code IN ('OFFER','INFORMAL_OFFER')) AS ever_offered
    FROM history GROUP BY application_id
), totals AS (
    SELECT m.student_id,COALESCE(SUM(p.applied),0) AS applications,
           COALESCE(SUM(p.current_offer),0) AS current_offers,COALESCE(SUM(p.ever_offered),0) AS total_offers
    FROM population m LEFT JOIN job_application j USING(student_id)
    LEFT JOIN per_case p USING(application_id) GROUP BY m.student_id
), ordered AS (
    SELECT totals.*,ROW_NUMBER() OVER(ORDER BY applications,student_id) AS r,
           COUNT(*) OVER() AS n FROM totals
)
SELECT COUNT(*) AS students,AVG(applications) AS mean_applications,
       AVG(CASE WHEN r IN ((n+1) DIV 2,(n+2) DIV 2) THEN applications END) AS median_applications,
       AVG(current_offers) AS mean_current_offers,AVG(total_offers) AS mean_all_offers
FROM ordered;
