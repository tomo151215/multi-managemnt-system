-- 年度クラス（annual_class）
INSERT INTO annual_class (class_id, year_no, class_name)
SELECT class_id,year_no,CONCAT(grade_level,'年',CHAR(65+course_no),'組') FROM fixture_curriculum;
