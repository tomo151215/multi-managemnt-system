-- 座席割当履歴（seat_assignment）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (layout_id, row_no, col_no, student_id, valid_from, valid_to) AS (
SELECT l.layout_id,1+(MOD(s.seat_no+term.n,50) DIV 6),1+MOD(MOD(s.seat_no+term.n,50),6),s.student_id,
       DATE_ADD(l.valid_from,INTERVAL (term.n*6) MONTH),
       DATE_SUB(DATE_ADD(l.valid_from,INTERVAL ((term.n+1)*6) MONTH),INTERVAL 1 DAY)
FROM seat_layout AS l JOIN seat_plan AS p USING(plan_id)
JOIN fixture_curriculum AS c ON c.class_id=p.class_id
JOIN fixture_student AS s ON s.course_no=c.course_no AND s.cohort=c.year_no-c.grade_level+1
JOIN fixture_n AS term ON term.n<2
WHERE NOT (s.seat_no=49 AND s.course_no=3 AND c.grade_level=2 AND term.n=1)
) SELECT * FROM source_rows;
INSERT INTO seat_assignment (layout_id, row_no, col_no, student_id, valid_from, valid_to)
SELECT * FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;
