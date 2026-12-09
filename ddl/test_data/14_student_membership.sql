-- 生徒学期所属（student_membership）
INSERT INTO student_membership (student_id, term_id, term_curriculum_id, status_code)
SELECT s.student_id,tc.term_id,tc.term_curriculum_id,
       IF(s.seat_no=49 AND s.course_no=3 AND c.grade_level=2 AND t.term_no=2,'LEAVE','ENROLLED')
FROM fixture_student AS s JOIN fixture_curriculum AS c
  ON c.course_no=s.course_no AND c.year_no=s.cohort+c.grade_level-1
JOIN term_curriculum AS tc ON tc.curriculum_id=c.curriculum_id
JOIN school_term AS t ON t.term_id=tc.term_id;
