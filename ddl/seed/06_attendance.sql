-- 生徒日別の事前連絡（notice_day）
INSERT INTO notice_day (student_id, day_date, scope_code, whole_day_code)
SELECT m.student_id,MIN(d.day_date),IF(MOD(m.student_id,2)=0,'ALL','PERIOD'),
       IF(MOD(m.student_id,2)=0,'EXCUSED',NULL)
FROM student_membership AS m JOIN school_term AS t USING(term_id)
JOIN school_calendar AS d ON d.day_date BETWEEN DATE_ADD(t.starts_on, INTERVAL MOD(m.student_id*13,60) DAY)
                                       AND LEAST(t.ends_on,@as_of) AND d.day_kind='OPEN'
WHERE m.status_code='ENROLLED' GROUP BY m.student_id,m.term_id;

-- 基準日・未来日の候補表示用。通常の連絡は各学期の初めに生成済み。
INSERT INTO notice_day (student_id,day_date,scope_code,whole_day_code) VALUES
(@fixture_base+1,@as_of,'ALL','ABSENT'),(@fixture_base+2,@as_of,'PERIOD',NULL),
(@fixture_base+1,DATE_ADD(@as_of,INTERVAL 1 DAY),'ALL','EXCUSED');

-- 時限別の事前連絡（notice_period）
INSERT INTO notice_period (student_id, day_date, period_id, notice_code)
SELECT student_id,day_date,@fixture_base+2,'LATE' FROM notice_day WHERE scope_code='PERIOD';

INSERT INTO notice_period (student_id,day_date,period_id,notice_code)
VALUES (@fixture_base+2,@as_of,@fixture_base+3,'EARLY');

-- 授業出欠対象者（lesson_student）
INSERT INTO lesson_student (lesson_id, student_id, offering_id, layout_id, row_no, col_no)
SELECT l.lesson_id,en.student_id,l.offering_id,sa.layout_id,sa.row_no,sa.col_no
FROM lesson AS l JOIN enrollment AS en ON en.offering_id=l.offering_id
LEFT JOIN seat_assignment AS sa ON sa.layout_id=l.layout_id AND sa.student_id=en.student_id
AND l.day_date BETWEEN sa.valid_from AND COALESCE(sa.valid_to,'9999-12-31');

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
      (l.day_date=@as_of AND l.term_curriculum_id IN (@fixture_base+50,@fixture_base+52) AND l.lesson_kind='HR'));
-- 基準日の1年A組は朝HRだけ確定。後続時限で事前連絡と継承の優先順を比較する。授業と全員分を同一トランザクションで確定する。
UPDATE lesson SET confirmed_at=TIMESTAMP(day_date,ends_at), row_version=row_version+1
WHERE (day_date < @as_of OR (day_date=@as_of AND term_curriculum_id IN (@fixture_base+50,@fixture_base+52) AND lesson_kind='HR'))
  AND layout_id IS NOT NULL
  AND EXISTS (SELECT 1 FROM lesson_student r WHERE r.lesson_id=lesson.lesson_id);

-- 学期評価点（term_grade）
INSERT INTO term_grade (offering_id, student_id, score, published_at)
SELECT e.offering_id,e.student_id,
       CASE WHEN t.year_no=2026 AND o.subject_id=@fixture_base+3 AND e.student_id=@fixture_base+4 THEN 0
            WHEN t.year_no=2025 AND o.subject_id=@fixture_base+3 AND e.student_id IN (@fixture_base+31,@fixture_base+32) THEN 100
            WHEN t.year_no=2025 AND o.subject_id=@fixture_base+3 THEN 60+MOD(e.student_id,39)
            WHEN o.subject_id=@fixture_base+5 AND t.year_no=2025 THEN 85
            WHEN e.student_id IN (@fixture_base+31,@fixture_base+32) AND o.subject_id=@fixture_base+2 THEN IF(t.term_no=1,80,79)
            WHEN MOD(e.student_id,89)=0 THEN 0 WHEN MOD(e.student_id,16)=1 THEN IF(t.term_no=1,80,79)
            ELSE 50+MOD(e.student_id+o.subject_id,101)/2 END,
       IF(MOD(e.student_id,13)=0 AND e.student_id<>@fixture_base+32,NULL,TIMESTAMP(t.ends_on,'16:00'))
FROM enrollment AS e JOIN subject_offering AS o USING(offering_id) JOIN school_term AS t ON t.term_id=e.term_id
WHERE o.subject_kind='SUBJECT' AND t.ends_on<@as_of AND MOD(e.student_id,53)<>0
  AND NOT (e.student_id=@fixture_base+5 AND o.subject_id=@fixture_base+3 AND t.year_no=2026);

-- 未入力・非公開の科目がある場合も、生徒本人が参照できる成績を1件は用意する。
CREATE TEMPORARY TABLE fixture_first_grade AS
SELECT e.student_id, MIN(e.offering_id) AS offering_id
FROM enrollment e JOIN subject_offering o USING(offering_id)
JOIN school_term t ON t.term_id=e.term_id
WHERE o.subject_kind='SUBJECT' AND t.ends_on<@as_of
  AND e.student_id BETWEEN @fixture_base+1 AND @fixture_base+60
  AND NOT EXISTS (SELECT 1 FROM term_grade g WHERE g.student_id=e.student_id AND g.published_at IS NOT NULL)
GROUP BY e.student_id;
INSERT INTO term_grade (student_id,offering_id,score,published_at)
SELECT f.student_id,f.offering_id,65+MOD(f.student_id,31),TIMESTAMP(t.ends_on,'16:00')
FROM fixture_first_grade f JOIN enrollment e USING(student_id,offering_id) JOIN school_term t USING(term_id)
ON DUPLICATE KEY UPDATE published_at=TIMESTAMP(t.ends_on,'16:00');
DROP TEMPORARY TABLE fixture_first_grade;
