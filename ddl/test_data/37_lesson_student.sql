-- 授業出欠対象者（lesson_student）
INSERT INTO lesson_student (lesson_id, student_id, offering_id, layout_id, row_no, col_no)
SELECT l.lesson_id,en.student_id,l.offering_id,sa.layout_id,sa.row_no,sa.col_no
FROM lesson AS l JOIN enrollment AS en ON en.offering_id=l.offering_id
LEFT JOIN seat_assignment AS sa ON sa.layout_id=l.layout_id AND sa.student_id=en.student_id
AND l.day_date BETWEEN sa.valid_from AND COALESCE(sa.valid_to,'9999-12-31');
