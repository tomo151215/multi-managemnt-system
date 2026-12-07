-- 生徒日別の事前連絡（notice_day）
INSERT INTO notice_day (student_id, day_date, scope_code, whole_day_code)
SELECT m.student_id,MIN(d.day_date),IF(MOD(m.student_id,2)=0,'ALL','PERIOD'),
       IF(MOD(m.student_id,2)=0,'EXCUSED',NULL)
FROM student_membership AS m JOIN school_term AS t USING(term_id)
JOIN school_day AS d ON d.day_date BETWEEN t.starts_on AND t.ends_on AND d.day_kind='OPEN'
WHERE m.status_code='ENROLLED' GROUP BY m.student_id,m.term_id;
