-- 確定出欠（attendance）
SET timestamp = UNIX_TIMESTAMP(TIMESTAMP(@as_of,'18:00:00'));
INSERT INTO attendance (lesson_id, student_id, attendance_code)
SELECT r.lesson_id,r.student_id,CASE WHEN l.day_date=@as_of THEN CASE r.student_id-@fixture_base
                     WHEN 3 THEN 'LATE' WHEN 4 THEN 'EARLY' WHEN 5 THEN 'EXCUSED' ELSE 'PRESENT' END
            WHEN r.student_id=@fixture_base+2 AND l.term_curriculum_id=@fixture_base+49
                 AND l.subject_name='前期応用演習' AND l.day_date<='2026-06-29'
            THEN IF(l.day_date<='2026-05-26','PRESENT','ABSENT')
            WHEN l.lesson_kind='EVENT' AND r.student_id=@fixture_base+1
            THEN IF(l.period_id=@fixture_base+4,'EARLY','PRESENT')
            WHEN r.student_id=@fixture_base+3 AND l.lesson_kind='NORMAL' THEN 'ABSENT'
            ELSE COALESCE(d.whole_day_code,p.notice_code,CASE MOD(r.lesson_id+r.student_id,97)
    WHEN 0 THEN 'LATE' WHEN 1 THEN 'EARLY' WHEN 2 THEN 'ABSENT' ELSE 'PRESENT' END) END
FROM lesson_student AS r JOIN lesson AS l USING(lesson_id)
LEFT JOIN notice_day d ON d.student_id=r.student_id AND d.day_date=l.day_date
LEFT JOIN notice_period p ON p.student_id=r.student_id AND p.day_date=l.day_date AND p.period_id=l.period_id
WHERE l.layout_id IS NOT NULL AND (l.day_date < @as_of OR
      (l.day_date=@as_of AND l.term_curriculum_id=@fixture_base+50 AND l.lesson_kind='HR'));
-- 基準日の1年A組は朝HRだけ確定。後続時限で事前連絡と継承の優先順を比較する。授業と全員分を同一トランザクションで確定する。
UPDATE lesson SET confirmed_at=TIMESTAMP(day_date,ends_at), row_version=row_version+1
WHERE (day_date < @as_of OR (day_date=@as_of AND term_curriculum_id=@fixture_base+50 AND lesson_kind='HR'))
  AND layout_id IS NOT NULL
  AND EXISTS (SELECT 1 FROM lesson_student r WHERE r.lesson_id=lesson.lesson_id);
