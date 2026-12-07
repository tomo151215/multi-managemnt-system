-- 確定出欠（attendance）
SET timestamp = UNIX_TIMESTAMP('2026-03-31 18:00:00');
INSERT INTO attendance (lesson_id, student_id, attendance_code)
SELECT r.lesson_id,r.student_id,CASE MOD(r.lesson_id+r.student_id,37)
    WHEN 0 THEN 'LATE' WHEN 1 THEN 'EARLY' WHEN 2 THEN 'ABSENT' WHEN 3 THEN 'EXCUSED' ELSE 'PRESENT' END
FROM lesson_student AS r JOIN lesson AS l USING(lesson_id)
WHERE l.day_date < '2026-03-31';
-- 3月31日は未確定の比較用。授業と全員分を同一トランザクションで確定する。
UPDATE lesson SET confirmed_at=TIMESTAMP(day_date,ends_at), row_version=row_version+1
WHERE day_date < '2026-03-31';
