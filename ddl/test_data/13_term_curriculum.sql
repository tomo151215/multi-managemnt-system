-- 学期教育課程（term_curriculum）
INSERT INTO term_curriculum (term_curriculum_id, curriculum_id, term_id, year_no, enrollment_ready, timetable_ready)
SELECT @fixture_base+(c.curriculum_id-@fixture_base-1)*2+t.term_no,c.curriculum_id,
       t.term_id,c.year_no,1,1 FROM fixture_curriculum AS c JOIN school_term AS t ON t.year_no=c.year_no;
