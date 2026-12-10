-- 11番と16番は後期に転コース。39番は休学後に復学。2026年度後期の1年D組は在籍2人。
INSERT INTO student_membership (student_id, term_id, term_curriculum_id, status_code)
SELECT s.student_id,t.term_id,tc.term_curriculum_id,
       IF(t.term_no=2 AND ((s.seat_no=4 AND s.course_no=3 AND c.grade_level=2)
          OR (c.grade_level=1 AND s.student_id-@fixture_base IN (17,18,20,39))), 'LEAVE','ENROLLED')
FROM fixture_student s JOIN school_term t ON t.year_no BETWEEN s.cohort AND s.cohort+1
JOIN fixture_curriculum c ON c.year_no=t.year_no AND t.year_no=s.cohort+c.grade_level-1
    + IF(s.student_id=@fixture_base+22 AND t.year_no=2026,1,0) -- 22番は1年を再履修
  AND c.course_no=CASE WHEN t.term_no=2 AND s.student_id=@fixture_base+11 THEN 3
                       WHEN t.term_no=2 AND s.student_id=@fixture_base+16 THEN 2 ELSE s.course_no END
JOIN term_curriculum tc ON tc.curriculum_id=c.curriculum_id AND tc.term_id=t.term_id;
