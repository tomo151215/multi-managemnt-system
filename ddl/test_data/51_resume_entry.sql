-- 履歴書経歴明細（resume_entry）
INSERT INTO resume_entry (resume_id, sort_no, entry_kind, entry_year, entry_month, entry_text)
SELECT student_id,1,'EDUCATION',cohort,4,'専門学校入学' FROM fixture_student WHERE seat_no<>0;
