-- 授業実施枠（lesson）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (lesson_id, day_date, term_curriculum_id, period_id, placement_id, offering_id, staff_id, room_id, layout_id, change_id, event_id, lesson_kind, starts_at, ends_at, subject_name, staff_name, room_name, period_name, event_name) AS (
SELECT @fixture_base+ROW_NUMBER() OVER(ORDER BY f.day_date,f.period_id,p.placement_id),f.day_date,
       p.term_curriculum_id,f.period_id,p.placement_id,p.offering_id,p.staff_id,p.room_id,p.layout_id,
       f.change_id,f.event_id,IF(f.display_kind='NORMAL' AND s.subject_kind='HR','HR',f.display_kind),
       pv.starts_at,pv.ends_at,s.subject_name,CONCAT(st.family_name,' ',st.given_name),r.room_name,pv.period_name,e.event_name
FROM (
    SELECT d.day_date,p.period_id,p.placement_id,NULL AS change_id,NULL AS event_id,'NORMAL' AS display_kind
    FROM school_day d JOIN weekly_template t ON d.day_date BETWEEN t.valid_from AND t.valid_to
    JOIN weekly_placement p ON p.template_id=t.template_id AND p.weekday_no=WEEKDAY(d.day_date)+1
    WHERE d.day_kind='OPEN' AND NOT EXISTS (
        SELECT 1 FROM day_change x WHERE x.day_date=d.day_date AND x.original_placement_id=p.placement_id)
    UNION ALL
    SELECT x.day_date,x.period_id,x.content_placement_id,x.change_id,x.event_id,x.display_kind
    FROM day_change x JOIN school_day d USING(day_date) WHERE x.action_code<>'CANCEL' AND d.day_kind='OPEN'
) AS f JOIN weekly_placement p ON p.placement_id=f.placement_id
JOIN subject_offering AS o ON o.offering_id=p.offering_id JOIN subject AS s USING(subject_id)
JOIN staff AS st ON st.staff_id=p.staff_id JOIN room AS r ON r.room_id=p.room_id
JOIN period_version AS pv ON pv.period_id=f.period_id AND pv.valid_from=(
    SELECT MAX(v.valid_from) FROM period_version v WHERE v.period_id=f.period_id AND v.valid_from<=f.day_date)
LEFT JOIN lesson_event AS e ON e.event_id=f.event_id
) SELECT * FROM source_rows;
INSERT INTO lesson (lesson_id, day_date, term_curriculum_id, period_id, placement_id, offering_id, staff_id, room_id, layout_id, change_id, event_id, lesson_kind, starts_at, ends_at, subject_name, staff_name, room_name, period_name, event_name)
SELECT * FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;
