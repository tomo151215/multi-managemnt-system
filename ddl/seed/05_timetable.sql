-- 座席表（seat_plan）
INSERT INTO seat_plan (plan_id, room_id, class_id, plan_name)
SELECT @fixture_base+(c.class_id-@fixture_base-1)*2+b.n+1,
       @fixture_base+1+c.class_no+8*b.n, c.class_id,
       IF(b.n=0,'共通座席表','選択演習座席表')
FROM fixture_class AS c JOIN fixture_n AS b ON b.n<2;

-- 座席表版（seat_layout）
INSERT INTO seat_layout (layout_id, plan_id, room_id, valid_from, row_count, col_count)
SELECT p.plan_id,p.plan_id,p.room_id,STR_TO_DATE(CONCAT(c.year_no,'-04-01'),'%Y-%m-%d'),3,4
FROM seat_plan AS p JOIN annual_class AS c USING(class_id);

-- 2026年度1年A組は後期から4行3列。前期の位置・授業は旧版に残る。
INSERT INTO seat_layout (layout_id,plan_id,room_id,valid_from,row_count,col_count)
SELECT @fixture_base+10049,plan_id,room_id,'2026-10-01',4,3 FROM seat_plan WHERE plan_id=@fixture_base+49;

-- 座席位置（seat_position）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (layout_id, row_no, col_no, is_usable) AS (
SELECT l.layout_id,1+(n DIV l.col_count),1+MOD(n,l.col_count),IF(n>=10,0,1)
FROM seat_layout AS l JOIN fixture_n ON n<l.row_count*l.col_count
) SELECT * FROM source_rows;
INSERT INTO seat_position (layout_id, row_no, col_no, is_usable)
SELECT * FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;

-- 座席割当履歴（seat_assignment）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (layout_id, row_no, col_no, student_id, valid_from, valid_to) AS (
SELECT l.layout_id,1+(MOD(MOD(c.course_no,2)*5+s.seat_no+t.term_no-1,10) DIV l.col_count),1+MOD(MOD(MOD(c.course_no,2)*5+s.seat_no+t.term_no-1,10),l.col_count),s.student_id,
       t.starts_on,t.ends_on
FROM seat_layout AS l JOIN seat_plan AS p USING(plan_id)
JOIN fixture_curriculum AS c ON c.class_id=p.class_id
JOIN term_curriculum tc ON tc.curriculum_id=c.curriculum_id
JOIN student_membership m USING(term_curriculum_id)
JOIN fixture_student s USING(student_id)
JOIN school_term t ON t.term_id=m.term_id
WHERE l.valid_from=(SELECT MAX(v.valid_from) FROM seat_layout v WHERE v.plan_id=p.plan_id AND v.valid_from<=t.starts_on)
  AND m.status_code='ENROLLED' AND s.student_id<>@fixture_base+2
) SELECT * FROM source_rows;
INSERT INTO seat_assignment (layout_id, row_no, col_no, student_id, valid_from, valid_to)
SELECT * FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;

-- 週時間割版（weekly_template）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (template_id, term_curriculum_id, valid_from, valid_to) AS (
SELECT tc.term_curriculum_id,tc.term_curriculum_id,t.starts_on,t.ends_on
FROM term_curriculum AS tc JOIN school_term AS t USING(term_id)
) SELECT * FROM source_rows;
INSERT INTO weekly_template (template_id, term_curriculum_id, valid_from, valid_to)
SELECT * FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;

-- 週時間割配置（weekly_placement）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (placement_id, template_id, term_curriculum_id, weekday_no, period_id, offering_id, staff_id, room_id, layout_id) AS (
SELECT @fixture_base+(o.offering_id-@fixture_base-1)*5+w.n+1,tc.term_curriculum_id,tc.term_curriculum_id,
       w.n+1,IF(tc.term_curriculum_id=@fixture_base+50 AND w.n=0 AND o.subject_id=@fixture_base+6,
                @fixture_base+4,@fixture_base+LEAST(o.subject_id-@fixture_base,5)),o.offering_id,
       CASE
         WHEN o.subject_kind='HR' AND c.class_id=@fixture_base+25 AND t.term_no=2 THEN @fixture_base+1009
         WHEN tc.term_curriculum_id=@fixture_base+49 AND w.n=4 AND o.subject_id=@fixture_base+5 THEN @fixture_base+1001
         WHEN tc.term_curriculum_id=@fixture_base+50 AND w.n=0 AND o.subject_id=@fixture_base+6 THEN @fixture_base+1010
         ELSE @fixture_base+1001+c.class_no+LEAST(o.subject_id-@fixture_base-1,4)
       END,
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

-- 予測用授業週（forecast_week）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (template_id, week_start, is_teaching) AS (
SELECT t.template_id,d.day_date,IF(EXISTS(
    SELECT 1 FROM school_calendar w WHERE w.day_date BETWEEN d.day_date AND DATE_ADD(d.day_date,INTERVAL 4 DAY)
    AND w.day_kind='OPEN'),1,0)
FROM weekly_template AS t JOIN school_calendar AS d ON d.day_date>=t.valid_from
AND DATE_ADD(d.day_date,INTERVAL 6 DAY)<=t.valid_to AND WEEKDAY(d.day_date)=0
) SELECT * FROM source_rows;
INSERT INTO forecast_week (template_id, week_start, is_teaching)
SELECT * FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;

-- 課程別の時間割行事（lesson_event）
INSERT INTO lesson_event (event_id, day_date, term_curriculum_id, event_name)
SELECT tc.term_curriculum_id,MIN(d.day_date),tc.term_curriculum_id,'校内交流会'
FROM term_curriculum AS tc JOIN school_term AS t USING(term_id)
JOIN school_calendar AS d ON d.day_date BETWEEN t.starts_on AND t.ends_on
AND d.day_kind='OPEN' AND WEEKDAY(d.day_date)<5 AND MONTH(d.day_date) IN (6,11)
GROUP BY tc.term_curriculum_id;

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
JOIN school_calendar d ON d.day_date BETWEEN t.starts_on AND t.ends_on AND d.day_kind='OPEN'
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

-- 授業実施枠（lesson）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (lesson_id, day_date, term_curriculum_id, period_id, placement_id, offering_id, staff_id, room_id, layout_id, change_id, event_id, lesson_kind, starts_at, ends_at, subject_name, staff_name, room_name, period_name, event_name) AS (
SELECT @fixture_base+ROW_NUMBER() OVER(ORDER BY f.day_date,f.period_id,p.placement_id),f.day_date,
       p.term_curriculum_id,f.period_id,p.placement_id,p.offering_id,p.staff_id,p.room_id,p.layout_id,
       f.change_id,f.event_id,IF(f.display_kind='NORMAL' AND s.subject_kind='HR','HR',f.display_kind),
       pv.starts_at,pv.ends_at,s.subject_name,CONCAT(st.family_name,' ',st.given_name),r.room_name,pv.period_name,e.event_name
FROM (
    SELECT d.day_date,p.period_id,p.placement_id,NULL AS change_id,NULL AS event_id,'NORMAL' AS display_kind
    FROM school_calendar d JOIN weekly_template t ON d.day_date BETWEEN t.valid_from AND t.valid_to
    JOIN weekly_placement p ON p.template_id=t.template_id AND p.weekday_no=WEEKDAY(d.day_date)+1
    WHERE d.day_kind='OPEN' AND NOT EXISTS (
        SELECT 1 FROM day_change x WHERE x.day_date=d.day_date AND x.original_placement_id=p.placement_id)
    UNION ALL
    SELECT x.day_date,x.period_id,x.content_placement_id,x.change_id,x.event_id,x.display_kind
    FROM day_change x JOIN school_calendar d USING(day_date) WHERE x.action_code<>'CANCEL' AND d.day_kind='OPEN'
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
