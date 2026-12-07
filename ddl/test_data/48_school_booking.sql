-- 校内会場予約（school_booking）
-- 予約当時の未来判定を再現する。既存デモの操作者・予約は使用しない。
SET timestamp = UNIX_TIMESTAMP('2016-04-01 08:00:00');
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (selection_id, room_id, day_date, starts_at, ends_at, booked_by) AS (
SELECT s.selection_id,@fixture_base+17+fs.course_no,DATE(s.starts_at),TIME(s.starts_at),TIME(s.ends_at),
       IF(fs.seat_no=2,a.student_id,@fixture_base+1001+fs.course_no)
FROM selection_step AS s JOIN job_application AS a USING(application_id)
JOIN fixture_student AS fs USING(student_id)
WHERE s.venue_code='SCHOOL'
  AND fs.cohort<2025
) SELECT * FROM source_rows;
INSERT INTO school_booking (selection_id, room_id, day_date, starts_at, ends_at, booked_by)
SELECT * FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;
SET timestamp = UNIX_TIMESTAMP('2026-03-31 18:00:00');
