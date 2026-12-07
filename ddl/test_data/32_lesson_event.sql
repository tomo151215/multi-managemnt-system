-- 課程別の時間割行事（lesson_event）
INSERT INTO lesson_event (event_id, day_date, term_curriculum_id, event_name)
SELECT tc.term_curriculum_id,MIN(d.day_date),tc.term_curriculum_id,'校内交流会'
FROM term_curriculum AS tc JOIN school_term AS t USING(term_id)
JOIN school_day AS d ON d.day_date BETWEEN t.starts_on AND t.ends_on
AND d.day_kind='OPEN' AND WEEKDAY(d.day_date)<5 AND MONTH(d.day_date) IN (6,11)
GROUP BY tc.term_curriculum_id;
