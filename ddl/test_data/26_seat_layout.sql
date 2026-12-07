-- 座席表版（seat_layout）
INSERT INTO seat_layout (layout_id, plan_id, room_id, valid_from, row_count, col_count)
SELECT p.plan_id,p.plan_id,p.room_id,STR_TO_DATE(CONCAT(c.year_no,'-04-01'),'%Y-%m-%d'),4,5
FROM seat_plan AS p JOIN annual_class AS c USING(class_id);
