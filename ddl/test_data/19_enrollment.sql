-- 学期履修（enrollment）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (offering_id, student_id, term_curriculum_id, term_id) AS (
SELECT o.offering_id,m.student_id,m.term_curriculum_id,m.term_id
FROM student_membership AS m JOIN subject_offering AS o USING (term_curriculum_id)
LEFT JOIN fixture_student AS s ON s.student_id=m.student_id
WHERE m.status_code='ENROLLED' AND
      (o.requirement='REQUIRED' OR LEAST(o.subject_id-@fixture_base,5)=4+MOD(COALESCE(s.seat_no,0),2))
) SELECT * FROM source_rows;
INSERT INTO enrollment (offering_id, student_id, term_curriculum_id, term_id)
SELECT * FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;
