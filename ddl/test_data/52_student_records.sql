-- 未入力・非公開の科目がある場合も、生徒本人が参照できる成績を1件は用意する。
CREATE TEMPORARY TABLE fixture_first_grade AS
SELECT e.student_id, MIN(e.offering_id) AS offering_id
FROM enrollment e JOIN subject_offering o USING(offering_id)
JOIN school_term t ON t.term_id=e.term_id
WHERE o.subject_kind='SUBJECT' AND t.ends_on<@as_of
  AND e.student_id BETWEEN @fixture_base+1 AND @fixture_base+100
  AND NOT EXISTS (SELECT 1 FROM term_grade g WHERE g.student_id=e.student_id AND g.published_at IS NOT NULL)
GROUP BY e.student_id;
INSERT INTO term_grade (student_id,offering_id,score,published_at)
SELECT f.student_id,f.offering_id,65+MOD(f.student_id,31),TIMESTAMP(t.ends_on,'16:00')
FROM fixture_first_grade f JOIN enrollment e USING(student_id,offering_id) JOIN school_term t USING(term_id)
ON DUPLICATE KEY UPDATE published_at=TIMESTAMP(t.ends_on,'16:00');
DROP TEMPORARY TABLE fixture_first_grade;

-- 通常の選考案件がない生徒には、在学中の最初の前期にインターンシップ応募を設定する。
CREATE TEMPORARY TABLE fixture_internship AS
SELECT m.student_id,@fixture_base+3000+(m.student_id-@fixture_base) AS application_id,
       DATE_ADD(MIN(t.starts_on),INTERVAL (40+MOD(m.student_id,32)) DAY) AS opened_on
FROM student_membership m JOIN school_term t USING(term_id)
WHERE m.student_id BETWEEN @fixture_base+1 AND @fixture_base+100 AND m.status_code='ENROLLED'
  AND MOD(m.student_id,5)<>0 -- 応募案件自体が0件の在籍者も残す。
  AND NOT EXISTS (SELECT 1 FROM job_application j WHERE j.student_id=m.student_id)
GROUP BY m.student_id;
INSERT INTO job_application (application_id,student_id,company_id,request_token,opened_on,memo)
SELECT application_id,student_id,@fixture_base+1+MOD(student_id,40),
       UNHEX(LPAD(HEX(application_id),32,'0')),opened_on,'夏季インターンシップに応募'
FROM fixture_internship;
INSERT INTO application_progress (application_id,sequence_no,progress_code,recorded_at)
SELECT application_id,1,'APPLIED',TIMESTAMP(opened_on,'16:00') FROM fixture_internship;
DROP TEMPORARY TABLE fixture_internship;
