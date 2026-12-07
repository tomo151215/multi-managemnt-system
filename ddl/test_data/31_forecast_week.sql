-- 予測用授業週（forecast_week）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (template_id, week_start, is_teaching) AS (
SELECT t.template_id,d.day_date,IF(EXISTS(
    SELECT 1 FROM school_day w WHERE w.day_date BETWEEN d.day_date AND DATE_ADD(d.day_date,INTERVAL 4 DAY)
    AND w.day_kind='OPEN'),1,0)
FROM weekly_template AS t JOIN school_day AS d ON d.day_date>=t.valid_from
AND DATE_ADD(d.day_date,INTERVAL 6 DAY)<=t.valid_to AND WEEKDAY(d.day_date)=0
) SELECT * FROM source_rows;
INSERT INTO forecast_week (template_id, week_start, is_teaching)
SELECT * FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;
