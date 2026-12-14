-- 学校年度（school_year）
INSERT INTO school_year (year_no)
SELECT 2023+n FROM fixture_n WHERE n < 4;

-- 学期（school_term）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (term_id, year_no, term_no, starts_on, ends_on) AS (
SELECT @fixture_base + n + 1, 2023 + (n DIV 2), 1 + MOD(n,2),
       DATE_ADD('2023-04-01',INTERVAL (n*6) MONTH),
       DATE_SUB(DATE_ADD('2023-04-01',INTERVAL ((n+1)*6) MONTH),INTERVAL 1 DAY)
FROM fixture_n WHERE n < 8
) SELECT * FROM source_rows;
INSERT INTO school_term (term_id, year_no, term_no, starts_on, ends_on)
SELECT * FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;

INSERT INTO department (department_id,department_name) VALUES
    (@fixture_base+1,'ITビジネス科'),
    (@fixture_base+2,'WEBクリエイター科'),
    (@fixture_base+3,'CGデザインコース');

INSERT INTO course (course_id,department_id,course_name)
SELECT @fixture_base+1+n,@fixture_base+1+n DIV 2,
       ELT(1+n,'ITプログラマコース','ゲームプログラマコース','動画・グラフィックデザインコース',
               'アプリエンジニアコース','3DCG・VFXコース','アニメ・イラストコース')
FROM fixture_n WHERE n<6;

CREATE TEMPORARY TABLE fixture_class AS
SELECT DISTINCT class_id,year_no,grade_level,class_no FROM fixture_curriculum;
INSERT INTO annual_class (class_id,year_no,class_name)
SELECT class_id,year_no,CONCAT(grade_level,'年',CHAR(65+MOD(class_no,3)),'組') FROM fixture_class;

-- 同一学科の合同朝HRを担任が担当。1年A組のみ後期から担任を交代。
INSERT INTO homeroom_assignment (class_id,starts_on,staff_id)
SELECT class_id,MAKEDATE(year_no,1)+INTERVAL 3 MONTH,@fixture_base+1001+class_no
FROM fixture_class;
INSERT INTO homeroom_assignment (class_id,starts_on,staff_id)
VALUES (@fixture_base+25,'2026-10-01',@fixture_base+1009);

-- 年度教育課程（annual_curriculum）
INSERT INTO annual_curriculum (curriculum_id, year_no, course_id, grade_level, class_id)
SELECT curriculum_id,year_no,@fixture_base+1+course_no,grade_level,class_id FROM fixture_curriculum;

-- 学期教育課程（term_curriculum）
INSERT INTO term_curriculum (term_curriculum_id, curriculum_id, term_id, year_no, enrollment_ready, timetable_ready)
SELECT @fixture_base+(c.curriculum_id-@fixture_base-1)*2+t.term_no,c.curriculum_id,
       t.term_id,c.year_no,1,NOT(c.year_no=2026 AND c.course_no=3 AND c.grade_level=1 AND t.term_no=2) FROM fixture_curriculum AS c JOIN school_term AS t ON t.year_no=c.year_no;

-- 前期には11番・16番の所属が逆。32番は再履修、39番は休学後に復学。
INSERT INTO student_membership (student_id,term_id,term_curriculum_id,status_code)
SELECT s.student_id,t.term_id,tc.term_curriculum_id,
       IF(t.term_no=2 AND ((t.year_no=2024 AND s.student_id=@fixture_base+32)
                       OR (t.year_no=2025 AND s.student_id=@fixture_base+39)),'LEAVE','ENROLLED')
FROM fixture_student s JOIN school_term t ON t.year_no>=s.cohort
JOIN fixture_curriculum c ON c.year_no=t.year_no AND c.grade_level=IF(t.year_no=2026 AND s.cohort<=2025,2,1)
  AND c.course_no=CASE WHEN t.term_no=1 AND s.student_id=@fixture_base+11 THEN 3
                       WHEN t.term_no=1 AND s.student_id=@fixture_base+16 THEN 2 ELSE s.course_no END
JOIN term_curriculum tc ON tc.curriculum_id=c.curriculum_id AND tc.term_id=t.term_id;

-- 科目（subject）
INSERT INTO subject (subject_id, subject_name, subject_kind)
SELECT @fixture_base+1+n, ELT(n+1,'朝HR','情報基礎','実習','表現演習','前期応用演習','後期応用演習'),
       IF(n=0,'HR','SUBJECT') FROM fixture_n WHERE n<6;

-- 年度課程別科目（annual_subject）
INSERT INTO annual_subject (curriculum_id, subject_id, first_planned, second_planned)
SELECT c.curriculum_id,s.subject_id,s.subject_id<>@fixture_base+6,s.subject_id<>@fixture_base+5 FROM fixture_curriculum AS c
CROSS JOIN subject AS s WHERE s.subject_id BETWEEN @fixture_base+1 AND @fixture_base+6;

-- 学期開講科目（subject_offering）
INSERT INTO subject_offering (offering_id, term_curriculum_id, curriculum_id, subject_id, subject_kind, requirement)
SELECT @fixture_base+(tc.term_curriculum_id-@fixture_base-1)*5+LEAST(s.subject_id-@fixture_base,5),
       tc.term_curriculum_id,tc.curriculum_id,s.subject_id,s.subject_kind,
       IF(s.subject_id-@fixture_base<=3,'REQUIRED','ELECTIVE')
FROM term_curriculum AS tc JOIN annual_subject AS a ON a.curriculum_id=tc.curriculum_id
JOIN subject AS s ON s.subject_id=a.subject_id JOIN school_term t ON t.term_id=tc.term_id
WHERE IF(t.term_no=1,a.first_planned,a.second_planned)=1;

-- 学期履修（enrollment）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (offering_id, student_id, term_curriculum_id, term_id) AS (
SELECT o.offering_id,m.student_id,m.term_curriculum_id,m.term_id
FROM student_membership AS m JOIN subject_offering AS o USING (term_curriculum_id)
JOIN fixture_student AS s ON s.student_id=m.student_id
WHERE m.status_code='ENROLLED' AND
      (o.requirement='REQUIRED' OR LEAST(o.subject_id-@fixture_base,5)=4+MOD(s.seat_no,2))
) SELECT * FROM source_rows;
INSERT INTO enrollment (offering_id, student_id, term_curriculum_id, term_id)
SELECT * FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;
