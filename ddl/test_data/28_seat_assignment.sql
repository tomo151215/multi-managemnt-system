-- 座席割当履歴（seat_assignment）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (layout_id, row_no, col_no, student_id, valid_from, valid_to) AS (
SELECT l.layout_id,1+(MOD(s.seat_no+(t.term_no-1),5) DIV l.col_count),1+MOD(MOD(s.seat_no+(t.term_no-1),5),l.col_count),s.student_id,
       t.starts_on,t.ends_on
FROM seat_layout AS l JOIN seat_plan AS p USING(plan_id)
JOIN fixture_curriculum AS c ON c.class_id=p.class_id
JOIN term_curriculum tc ON tc.curriculum_id=c.curriculum_id
JOIN student_membership m USING(term_curriculum_id)
JOIN fixture_student s USING(student_id)
JOIN school_term t ON t.term_id=m.term_id
WHERE l.valid_from=(SELECT MAX(v.valid_from) FROM seat_layout v WHERE v.plan_id=p.plan_id AND v.valid_from<=t.starts_on)
  AND m.status_code='ENROLLED' AND s.student_id<>@fixture_base+2
) SELECT * FROM source_rows;
INSERT INTO seat_assignment (layout_id, row_no, col_no, student_id, valid_from, valid_to)
SELECT * FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;
