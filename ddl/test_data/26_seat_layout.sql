-- 座席表版（seat_layout）
INSERT INTO seat_layout (layout_id, plan_id, room_id, valid_from, row_count, col_count)
SELECT p.plan_id,p.plan_id,p.room_id,STR_TO_DATE(CONCAT(c.year_no,'-04-01'),'%Y-%m-%d'),2,3
FROM seat_plan AS p JOIN annual_class AS c USING(class_id);

-- 2026年度1年A組は後期から3行2列。前期の位置・授業は旧版に残る。
INSERT INTO seat_layout (layout_id,plan_id,room_id,valid_from,row_count,col_count)
SELECT @fixture_base+10049,plan_id,room_id,'2026-10-01',3,2 FROM seat_plan WHERE plan_id=@fixture_base+49;
