-- 学期開講科目（subject_offering）
INSERT INTO subject_offering (offering_id, term_curriculum_id, curriculum_id, subject_id, subject_kind, requirement)
SELECT @fixture_base+(tc.term_curriculum_id-@fixture_base-1)*5+LEAST(s.subject_id-@fixture_base,5),
       tc.term_curriculum_id,tc.curriculum_id,s.subject_id,s.subject_kind,
       IF(s.subject_id-@fixture_base<=3,'REQUIRED','ELECTIVE')
FROM term_curriculum AS tc JOIN annual_subject AS a ON a.curriculum_id=tc.curriculum_id
JOIN subject AS s ON s.subject_id=a.subject_id JOIN school_term t ON t.term_id=tc.term_id
WHERE IF(t.term_no=1,a.first_planned,a.second_planned)=1;
