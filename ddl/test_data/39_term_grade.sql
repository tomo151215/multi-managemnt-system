-- 学期評価点（term_grade）
INSERT INTO term_grade (offering_id, student_id, score, published_at)
SELECT e.offering_id,e.student_id,
       CASE WHEN t.year_no=2026 AND o.subject_id=@fixture_base+3 AND e.student_id=@fixture_base+4 THEN 0
            WHEN t.year_no=2025 AND o.subject_id=@fixture_base+3 AND e.student_id IN (@fixture_base+21,@fixture_base+22) THEN 100
            WHEN t.year_no=2025 AND o.subject_id=@fixture_base+3 THEN 60+MOD(e.student_id,39)
            WHEN o.subject_id=@fixture_base+5 AND t.year_no=2025 THEN 85
            WHEN e.student_id IN (@fixture_base+21,@fixture_base+22) AND o.subject_id=@fixture_base+2 THEN IF(t.term_no=1,80,79)
            WHEN MOD(e.student_id,89)=0 THEN 0 WHEN MOD(e.student_id,16)=1 THEN IF(t.term_no=1,80,79)
            ELSE 50+MOD(e.student_id+o.subject_id,101)/2 END,
       IF(MOD(e.student_id,13)=0,NULL,TIMESTAMP(t.ends_on,'16:00'))
FROM enrollment AS e JOIN subject_offering AS o USING(offering_id) JOIN school_term AS t ON t.term_id=e.term_id
WHERE o.subject_kind='SUBJECT' AND t.ends_on<@as_of AND MOD(e.student_id,53)<>0
  AND NOT (e.student_id=@fixture_base+5 AND o.subject_id=@fixture_base+3 AND t.year_no=2026);
