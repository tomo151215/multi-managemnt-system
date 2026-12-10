-- 日別時間割変更（day_change）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (change_id, day_date, term_curriculum_id, period_id, action_code, original_placement_id, content_placement_id, display_kind, event_id) AS (
SELECT @fixture_base+ROW_NUMBER() OVER(ORDER BY e.event_id,p.placement_id),e.day_date,e.term_curriculum_id,
       p.period_id,'REPLACE',p.placement_id,p.placement_id,'EVENT',e.event_id
FROM lesson_event AS e JOIN weekly_placement AS p ON p.template_id=e.term_curriculum_id
AND p.weekday_no=WEEKDAY(e.day_date)+1 AND p.period_id>@fixture_base+1
UNION ALL
SELECT @fixture_base+10000+(tc.term_curriculum_id-@fixture_base)*4+k.n,d.day_date,
       tc.term_curriculum_id,CASE k.n WHEN 0 THEN @fixture_base+5 WHEN 2 THEN @fixture_base+3 ELSE @fixture_base+2 END,
       CASE k.n WHEN 0 THEN 'ADD' WHEN 2 THEN 'CANCEL' ELSE 'REPLACE' END,
       IF(k.n=0,NULL,p.placement_id),CASE k.n WHEN 2 THEN NULL WHEN 3 THEN dest.placement_id ELSE p.placement_id END,
       CASE k.n WHEN 1 THEN 'EXAM' WHEN 2 THEN NULL ELSE 'NORMAL' END,NULL
FROM term_curriculum tc JOIN school_term t USING(term_id) JOIN fixture_n k ON k.n<4
JOIN school_day d ON d.day_date BETWEEN t.starts_on AND t.ends_on AND d.day_kind='OPEN'
  AND MONTH(d.day_date)=IF(t.term_no=1,5,11) AND DAY(d.day_date) BETWEEN IF(k.n=0,15,8) AND IF(k.n=0,21,14)
  AND WEEKDAY(d.day_date)=ELT(k.n+1,4,2,3,1)
JOIN weekly_placement p ON p.template_id=tc.term_curriculum_id
  AND p.weekday_no=IF(k.n=0,1,WEEKDAY(d.day_date)+1) AND p.period_id=IF(k.n=2,@fixture_base+3,@fixture_base+2)
JOIN weekly_placement dest ON dest.template_id=p.template_id AND dest.weekday_no=p.weekday_no AND dest.period_id=@fixture_base+3
WHERE NOT (k.n=0 AND tc.term_curriculum_id=@fixture_base+49) -- この金曜4限は配置済み。
) SELECT * FROM source_rows;
INSERT INTO day_change (change_id, day_date, term_curriculum_id, period_id, action_code, original_placement_id, content_placement_id, display_kind, event_id)
SELECT * FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;

-- 1年A組。土曜は1限だけ追加。月曜3限は二つの選択授業のうち後期応用演習だけを取り消す。
INSERT INTO day_change (day_date,term_curriculum_id,period_id,action_code,original_placement_id,content_placement_id,display_kind)
SELECT '2026-12-12',p.term_curriculum_id,p.period_id,'ADD',NULL,p.placement_id,'NORMAL'
FROM weekly_placement p WHERE p.template_id=@fixture_base+50 AND p.weekday_no=1 AND p.period_id=@fixture_base+2
UNION ALL
SELECT '2026-12-14',p.term_curriculum_id,p.period_id,'CANCEL',p.placement_id,NULL,NULL
FROM weekly_placement p JOIN subject_offering o USING(offering_id)
WHERE p.template_id=@fixture_base+50 AND p.weekday_no=1 AND o.subject_id=@fixture_base+6;
