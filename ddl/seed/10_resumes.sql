-- 帳票用に所有者と同じ同梱JPEGを参照する。byte_size は実ファイルのサイズ。
INSERT INTO resume_photo (photo_id, student_id, storage_key, media_type, byte_size) VALUES
(@fixture_base+1,@fixture_base+1,'demo/0001.jpg','image/jpeg',6612),
(@fixture_base+5,@fixture_base+5,'demo/0005.jpg','image/jpeg',6886),
(@fixture_base+21,@fixture_base+21,'demo/0021.jpg','image/jpeg',7359);

-- 履歴書（resume）
INSERT INTO resume (resume_id, student_id, title, written_on, full_name, name_kana, birth_date, address, phone, email, photo_id, motivation)
SELECT s.student_id,s.student_id,'応募用履歴書',
       IF(f.seat_no=0,NULL,MAKEDATE(LEAST(f.cohort+1,2026),145)),
       CONCAT(s.family_name,' ',s.given_name),CONCAT(s.family_name_kana,' ',s.given_name_kana),
       s.birth_date,IF(f.seat_no=0,NULL,s.address),IF(f.seat_no=0,NULL,s.phone),
       a.school_email,p.photo_id,IF(f.seat_no=0,NULL,CONCAT(c.task_name,'に関心を持ち、',c.role_name,'を志望しました。'))
FROM fixture_student AS f JOIN student AS s USING(student_id) JOIN account AS a USING(account_id) LEFT JOIN resume_photo AS p USING(student_id)
JOIN fixture_case c ON c.student_id=f.student_id AND c.round_no=1;

-- 履歴書経歴明細（resume_entry）
INSERT INTO resume_entry (resume_id, sort_no, entry_kind, entry_year, entry_month, entry_text)
SELECT student_id,1,'EDUCATION',cohort,4,'専門学校入学' FROM fixture_student WHERE seat_no<>0;
