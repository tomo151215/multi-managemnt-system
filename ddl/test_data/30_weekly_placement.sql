-- 週時間割配置（weekly_placement）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (placement_id, template_id, term_curriculum_id, weekday_no, period_id, offering_id, staff_id, room_id, layout_id) AS (
SELECT @fixture_base+(o.offering_id-@fixture_base-1)*5+w.n+1,tc.term_curriculum_id,tc.term_curriculum_id,
       w.n+1,@fixture_base+LEAST(o.subject_id-@fixture_base,5),o.offering_id,
       @fixture_base+1001+MOD(MOD(c.curriculum_id-@fixture_base-1,8) + 2*(o.subject_id-@fixture_base-1),10),
       p.room_id,p.plan_id
FROM subject_offering AS o JOIN term_curriculum AS tc USING(term_curriculum_id)
JOIN fixture_curriculum AS c ON c.curriculum_id=tc.curriculum_id
JOIN seat_plan AS p ON p.plan_id=@fixture_base+(c.class_id-@fixture_base-1)*2+1+IF(o.subject_id>=@fixture_base+5,1,0)
JOIN fixture_n AS w ON w.n<5
WHERE w.n<>4 OR o.subject_id<@fixture_base+5
) SELECT * FROM source_rows;
INSERT INTO weekly_placement (placement_id, template_id, term_curriculum_id, weekday_no, period_id, offering_id, staff_id, room_id, layout_id)
SELECT * FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;
