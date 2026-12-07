-- 生徒（student）
INSERT INTO student (student_id, account_id, student_number, family_name, given_name, family_name_kana, given_name_kana, birth_date)
SELECT student_id, student_id, CONCAT('LOAD-', student_id),
       ELT(course_no + 1,'青木','石田','上野','近藤'), CONCAT('生徒',seat_no+1),
       ELT(course_no + 1,'アオキ','イシダ','ウエノ','コンドウ'), 'セイト',
       DATE_ADD(MAKEDATE(cohort-19,105),INTERVAL seat_no DAY)
FROM fixture_student;
