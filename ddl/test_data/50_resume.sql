-- 履歴書（resume）
INSERT INTO resume (resume_id, student_id, title, written_on, full_name, name_kana, birth_date, address, phone, email, photo_id, motivation)
SELECT s.student_id,s.student_id,'応募用履歴書',
       IF(f.seat_no=0,NULL,MAKEDATE(LEAST(f.cohort+1,2026),145)),
       CONCAT(s.family_name,' ',s.given_name),CONCAT(s.family_name_kana,' ',s.given_name_kana),
       s.birth_date,IF(f.seat_no=0,NULL,'架空市一丁目'),IF(f.seat_no=0,NULL,'000-0000-0000'),
       a.school_email,p.photo_id,IF(f.seat_no=0,NULL,'学んだ技術を生かしたい。')
FROM fixture_student AS f JOIN student AS s USING(student_id) JOIN account AS a USING(account_id) LEFT JOIN resume_photo AS p USING(student_id);
