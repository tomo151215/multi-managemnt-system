-- 各クラスの担任は朝HRも担当する。
CREATE TEMPORARY TABLE fixture_rows AS
SELECT class_id,MAKEDATE(year_no,1) + INTERVAL 3 MONTH AS starts_on,
       @fixture_base+1001+MOD(class_id-@fixture_base-1,8) AS staff_id
FROM fixture_curriculum;
INSERT INTO homeroom_assignment (class_id, starts_on, staff_id)
SELECT class_id,starts_on,staff_id FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;

INSERT INTO homeroom_assignment (class_id,starts_on,staff_id)
VALUES (@fixture_base+25,'2026-10-01',@fixture_base+1009);
