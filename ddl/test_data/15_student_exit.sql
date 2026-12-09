-- 卒業・退学（student_exit）
INSERT INTO student_exit (student_id, exit_on, exit_kind)
SELECT student_id,STR_TO_DATE(CONCAT(cohort+2,'-03-31'),'%Y-%m-%d'),
       IF(course_no=3 AND seat_no=49,'WITHDRAWN','GRADUATED')
FROM fixture_student WHERE cohort <= 2024;
