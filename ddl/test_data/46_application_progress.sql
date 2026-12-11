-- 応募進捗履歴（application_progress）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (application_id, sequence_no, progress_code, recorded_at, selection_id) AS (
SELECT a.application_id,n.n+1,
       CASE WHEN n.n=0 THEN 'APPLIED' WHEN n.n=1 THEN 'SELECTING'
            WHEN n.n=2 AND ((s.seat_no=4 AND s.course_no=3) OR (s.student_id=@fixture_base+23 AND a.application_id=@fixture_base+45)) THEN 'REJECTED'
            WHEN n.n=2 AND s.seat_no=4 AND s.course_no=2 THEN 'CANCELLED'
            WHEN n.n=2 THEN 'INFORMAL_OFFER' WHEN n.n=3 THEN 'OFFER' ELSE 'WITHDRAWN' END,
       TIMESTAMP(DATE_ADD(a.opened_on,INTERVAL (CASE n.n WHEN 0 THEN 1 WHEN 1 THEN 2 ELSE 40+n.n END) DAY),'12:00'),
       IF(n.n=2 AND ((s.seat_no=4 AND s.course_no=3) OR (s.student_id=@fixture_base+23 AND a.application_id=@fixture_base+45)),a.application_id,NULL)
FROM job_application AS a JOIN fixture_student AS s USING(student_id) JOIN fixture_n AS n
ON n.n < CASE WHEN s.student_id=@fixture_base+23 AND a.application_id=@fixture_base+45 THEN 3
              WHEN s.seat_no=0 THEN 0 WHEN s.seat_no=1 THEN 1 WHEN s.seat_no<4 THEN 2
              WHEN s.seat_no=4 AND s.course_no=3 THEN 3 WHEN s.course_no=1 THEN 5 WHEN s.student_id=@fixture_base+25 THEN 3 WHEN s.course_no=0 THEN 4 ELSE 3 END
ORDER BY a.application_id,n.n
) SELECT * FROM source_rows;
INSERT INTO application_progress (application_id, sequence_no, progress_code, recorded_at, selection_id)
SELECT * FROM fixture_rows ORDER BY application_id,sequence_no;
DROP TEMPORARY TABLE fixture_rows;
