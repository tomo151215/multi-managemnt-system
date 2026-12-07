-- 担任割当履歴（homeroom_assignment）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (class_id, starts_on, staff_id) AS (
SELECT class_id, STR_TO_DATE(CONCAT(year_no,IF(n=0,'-04-01','-10-01')),'%Y-%m-%d'),
       @fixture_base+1001+8*n+MOD(curriculum_id-@fixture_base-1,8)
FROM fixture_curriculum JOIN fixture_n ON n<2
) SELECT * FROM source_rows;
INSERT INTO homeroom_assignment (class_id, starts_on, staff_id)
SELECT * FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;
