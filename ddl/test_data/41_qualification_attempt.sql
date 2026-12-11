-- 資格受験・取得（qualification_attempt）
INSERT INTO qualification_attempt (student_id, qualification_id, attempt_no, exam_date, result_code, original_checked, acquired_on, expiry_kind, expires_on)
SELECT s.student_id,@fixture_base+1+(s.course_no DIV 2),a.n+1,
       DATE_ADD(MAKEDATE(GREATEST(s.cohort,2023),180),INTERVAL (a.n*60) DAY),
       IF(a.n=1,'PASSED','FAILED'),a.n,
       IF(a.n=1,MAKEDATE(GREATEST(s.cohort,2023),252),NULL),
       IF(a.n=1,IF(s.course_no>=2,'LIMITED','UNLIMITED'),NULL),
       IF(a.n=1 AND s.course_no>=2,DATE_ADD(MAKEDATE(GREATEST(s.cohort,2023),252), INTERVAL 3 YEAR),NULL)
FROM fixture_student AS s JOIN fixture_n AS a ON a.n<2
WHERE a.n=0 OR MOD(s.seat_no,3)<>0;

-- 同じ基準日で「期限当日」「前日が期限」を比較できる短期認定。
INSERT INTO qualification (qualification_id,qualification_name) VALUES (@fixture_base+5,'学内実習認定');
INSERT INTO qualification_attempt (student_id,qualification_id,attempt_no,exam_date,result_code,original_checked,acquired_on,expiry_kind,expires_on)
VALUES (@fixture_base+1,@fixture_base+5,1,'2026-06-04','PASSED',1,'2026-06-09','LIMITED',@as_of),
       (@fixture_base+2,@fixture_base+5,1,'2026-06-03','PASSED',1,'2026-06-08','LIMITED',DATE_SUB(@as_of,INTERVAL 1 DAY));
