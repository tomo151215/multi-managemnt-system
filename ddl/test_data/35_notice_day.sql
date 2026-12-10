-- 生徒日別の事前連絡（notice_day）
INSERT INTO notice_day (student_id, day_date, scope_code, whole_day_code)
SELECT m.student_id,MIN(d.day_date),IF(MOD(m.student_id,2)=0,'ALL','PERIOD'),
       IF(MOD(m.student_id,2)=0,'EXCUSED',NULL)
FROM student_membership AS m JOIN school_term AS t USING(term_id)
JOIN school_day AS d ON d.day_date BETWEEN DATE_ADD(t.starts_on, INTERVAL MOD(m.student_id*13,60) DAY)
                                       AND LEAST(t.ends_on,@as_of) AND d.day_kind='OPEN'
WHERE m.status_code='ENROLLED' GROUP BY m.student_id,m.term_id;

-- 基準日・未来日の候補表示用。通常の連絡は各学期の初めに生成済み。
INSERT INTO notice_day (student_id,day_date,scope_code,whole_day_code) VALUES
(@fixture_base+1,@as_of,'ALL','ABSENT'),(@fixture_base+2,@as_of,'PERIOD',NULL),
(@fixture_base+1,DATE_ADD(@as_of,INTERVAL 1 DAY),'ALL','EXCUSED');
