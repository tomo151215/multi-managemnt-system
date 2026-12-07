-- 年度教育課程（annual_curriculum）
INSERT INTO annual_curriculum (curriculum_id, year_no, course_id, grade_level, class_id)
SELECT curriculum_id,year_no,@fixture_base+1+course_no,grade_level,class_id FROM fixture_curriculum;
