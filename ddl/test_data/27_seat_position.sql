-- 座席位置（seat_position）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (layout_id, row_no, col_no, is_usable) AS (
SELECT l.layout_id,1+(n DIV 5),1+MOD(n,5),IF(n=19,0,1)
FROM seat_layout AS l JOIN fixture_n ON n<20
) SELECT * FROM source_rows;
INSERT INTO seat_position (layout_id, row_no, col_no, is_usable)
SELECT * FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;
