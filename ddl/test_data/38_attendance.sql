-- 確定出欠（attendance）
SET timestamp = UNIX_TIMESTAMP(TIMESTAMP(@as_of,'18:00:00'));
INSERT INTO attendance (lesson_id, student_id, attendance_code)
SELECT r.lesson_id,r.student_id,COALESCE(d.whole_day_code,p.notice_code,CASE MOD(r.lesson_id+r.student_id,97)
    WHEN 0 THEN 'LATE' WHEN 1 THEN 'EARLY' WHEN 2 THEN 'ABSENT' ELSE 'PRESENT' END)
FROM lesson_student AS r JOIN lesson AS l USING(lesson_id)
LEFT JOIN notice_day d ON d.student_id=r.student_id AND d.day_date=l.day_date
LEFT JOIN notice_period p ON p.student_id=r.student_id AND p.day_date=l.day_date AND p.period_id=l.period_id
WHERE l.day_date < @as_of;
-- 基準日は未確定の比較用。授業と全員分を同一トランザクションで確定する。
UPDATE lesson SET confirmed_at=TIMESTAMP(day_date,ends_at), row_version=row_version+1
WHERE day_date < @as_of;
