-- 週時間割版（weekly_template）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (template_id, term_curriculum_id, valid_from, valid_to) AS (
SELECT tc.term_curriculum_id,tc.term_curriculum_id,t.starts_on,t.ends_on
FROM term_curriculum AS tc JOIN school_term AS t USING(term_id)
) SELECT * FROM source_rows;
INSERT INTO weekly_template (template_id, term_curriculum_id, valid_from, valid_to)
SELECT * FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;
