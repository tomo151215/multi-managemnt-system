-- 年度課程別科目（annual_subject）
INSERT INTO annual_subject (curriculum_id, subject_id, first_planned, second_planned)
SELECT c.curriculum_id,s.subject_id,s.subject_id<>@fixture_base+6,s.subject_id<>@fixture_base+5 FROM fixture_curriculum AS c
CROSS JOIN subject AS s WHERE s.subject_id BETWEEN @fixture_base+1 AND @fixture_base+6;
