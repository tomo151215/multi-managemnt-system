-- 週時間割配置（weekly_placement）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (placement_id, template_id, term_curriculum_id, weekday_no, period_id, offering_id, staff_id, room_id, layout_id) AS (
SELECT @fixture_base+(o.offering_id-@fixture_base-1)*5+w.n+1,tc.term_curriculum_id,tc.term_curriculum_id,
       w.n+1,IF(tc.term_curriculum_id=@fixture_base+50 AND w.n=0 AND o.subject_id=@fixture_base+6,
                @fixture_base+4,@fixture_base+LEAST(o.subject_id-@fixture_base,5)),o.offering_id,
       CASE WHEN tc.term_curriculum_id=@fixture_base+49 AND w.n=4 AND o.subject_id=@fixture_base+5 THEN @fixture_base+1001
            WHEN tc.term_curriculum_id=@fixture_base+50 AND w.n=0 AND o.subject_id=@fixture_base+6 THEN @fixture_base+1005
            WHEN c.class_id=@fixture_base+25 AND MOD(tc.term_curriculum_id-@fixture_base,2)=0 AND o.subject_id=@fixture_base+1 THEN
          @fixture_base+1009 ELSE @fixture_base+1001+MOD(MOD(c.curriculum_id-@fixture_base-1,8) + 2*(o.subject_id-@fixture_base-1),10) END,
       p.room_id,IF(tc.timetable_ready=0 AND w.n=4 AND o.subject_id=@fixture_base+4,NULL,l.layout_id)
FROM subject_offering AS o JOIN term_curriculum AS tc USING(term_curriculum_id)
JOIN fixture_curriculum AS c ON c.curriculum_id=tc.curriculum_id
JOIN seat_plan AS p ON p.plan_id=@fixture_base+(c.class_id-@fixture_base-1)*2+1+IF(o.subject_id>=@fixture_base+5,1,0)
JOIN school_term t ON t.term_id=tc.term_id
JOIN seat_layout l ON l.plan_id=p.plan_id AND l.valid_from=(
    SELECT MAX(v.valid_from) FROM seat_layout v WHERE v.plan_id=p.plan_id AND v.valid_from<=t.starts_on)
JOIN fixture_n AS w ON w.n<5
-- 1年A組の2026年度前期応用演習は週5コマ（要件7.2の数値例）。
WHERE w.n<>4 OR o.subject_id<@fixture_base+5 OR tc.term_curriculum_id=@fixture_base+49
) SELECT * FROM source_rows;
INSERT INTO weekly_placement (placement_id, template_id, term_curriculum_id, weekday_no, period_id, offering_id, staff_id, room_id, layout_id)
SELECT * FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;
