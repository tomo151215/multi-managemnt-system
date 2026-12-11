-- 選考予定・実績（selection_step）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (selection_id, application_id, sort_no, selection_kind, starts_at, ends_at, schedule_note, state_code, judged, result_code, venue_code) AS (
SELECT a.application_id,a.application_id,1,
       CASE WHEN s.seat_no=0 THEN 'CONSIDER' WHEN s.seat_no=1 THEN 'BRIEFING' ELSE 'INTERVIEW_1' END,
       IF(s.seat_no IN (0,1),NULL,TIMESTAMP(d.day_date,MAKETIME(9+MOD(s.seat_no,6),0,0))),
       IF(s.seat_no IN (0,1),NULL,TIMESTAMP(d.day_date,MAKETIME(9+MOD(s.seat_no,6),30,0))),
       IF(s.seat_no=1,'午後の予定。時刻調整中',NULL),
       IF(s.seat_no IN (0,1) OR d.day_date>=@as_of,'PLANNED','DONE'),IF(s.seat_no IN (0,1),0,1),
       CASE WHEN s.seat_no IN (0,1) OR d.day_date>=@as_of THEN 'UNKNOWN'
            WHEN (s.seat_no=4 AND s.course_no=3) OR (s.student_id=@fixture_base+23 AND a.application_id=@fixture_base+45) THEN 'FAILED' ELSE 'PASSED' END,
       CASE WHEN s.seat_no IN (2,3) THEN 'SCHOOL' WHEN s.seat_no=0 THEN 'TBD' ELSE 'COMPANY' END
FROM job_application AS a JOIN fixture_student AS s USING(student_id)
JOIN school_day AS d ON d.day_date=(
    SELECT MIN(x.day_date) FROM school_day AS x
    WHERE x.day_date>=DATE_ADD(a.opened_on,INTERVAL (10+MOD(s.course_no,4)*3) DAY)
      AND x.day_kind='OPEN' AND WEEKDAY(x.day_date)<5
)
) SELECT * FROM source_rows;
INSERT INTO selection_step (selection_id, application_id, sort_no, selection_kind, starts_at, ends_at, schedule_note, state_code, judged, result_code, venue_code)
SELECT * FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;

-- 実際に応募した25番の案件に、順序と会場が異なる選考を追加する。
INSERT INTO selection_step (application_id,sort_no,selection_kind,other_name,starts_at,ends_at,
                            state_code,judged,result_code,venue_code,venue_detail)
SELECT @fixture_base+49,2+n,ELT(n+1,'BRIEFING','DOCUMENT','WEB_TEST','WRITTEN','INTERVIEW_2','INTERVIEW_3','INTERVIEW_4','FINAL','OTHER'),
       IF(n=8,'作品発表',NULL),TIMESTAMP('2026-06-01 13:00')+INTERVAL n DAY,
       TIMESTAMP('2026-06-01 13:30')+INTERVAL n DAY,'DONE',n<>0,IF(n=0,'NA','PASSED'),
       CASE n WHEN 2 THEN 'HOME' WHEN 8 THEN 'OTHER' ELSE 'COMPANY' END,IF(n=8,'展示会場',NULL)
FROM fixture_n WHERE n<9;
