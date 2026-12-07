-- 資格受験・取得（qualification_attempt）
INSERT INTO qualification_attempt (student_id, qualification_id, attempt_no, exam_date, result_code, original_checked, acquired_on, expiry_kind, expires_on)
SELECT s.student_id,@fixture_base+1+MOD(s.course_no,2),a.n+1,
       DATE_ADD(MAKEDATE(GREATEST(s.cohort,2016),180),INTERVAL (a.n*60) DAY),
       IF(a.n=1,'PASSED',IF(MOD(s.seat_no,3)=0,'PENDING','FAILED')),a.n,
       IF(a.n=1,MAKEDATE(GREATEST(s.cohort,2016),252),NULL),
       IF(a.n=1,IF(MOD(s.seat_no,2)=0,'LIMITED','UNLIMITED'),NULL),
       IF(a.n=1 AND MOD(s.seat_no,2)=0,MAKEDATE(GREATEST(s.cohort,2016)+2,252),NULL)
FROM fixture_student AS s JOIN fixture_n AS a ON a.n<2
WHERE a.n=0 OR MOD(s.seat_no,3)<>0;
