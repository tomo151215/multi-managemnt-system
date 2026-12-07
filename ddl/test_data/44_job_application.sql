-- 応募案件（job_application）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (application_id, student_id, company_id, request_token, opened_on, memo) AS (
SELECT @fixture_base+(s.student_id-@fixture_base-1)*2+a.n+1,
       s.student_id,@fixture_base+MOD(s.student_id,40)+1,
       UNHEX(MD5(CONCAT('fixture-application-',s.student_id,'-',a.n))),
       MAKEDATE(LEAST(s.cohort+1,2025),130+a.n*90),'企業説明と応募書類を確認'
FROM fixture_student AS s JOIN fixture_n AS a ON a.n<2
WHERE s.seat_no<12 AND (a.n=0 OR s.seat_no IN (2,3,6))
) SELECT * FROM source_rows;
INSERT INTO job_application (application_id, student_id, company_id, request_token, opened_on, memo)
SELECT * FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;
