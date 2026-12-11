-- 既存のデモDBにも単独で再適用できる。通常のセットアップでは00〜99と同じトランザクション。
SET @si_base = 20000000;
CREATE TEMPORARY TABLE si_demo_student AS
SELECT s.student_id, CAST(s.student_id AS SIGNED)-@si_base-1 AS n,
       LPAD(CAST(s.student_id AS SIGNED)-@si_base,4,'0') AS serial_no
FROM student s JOIN account a USING(account_id)
WHERE s.student_id BETWEEN @si_base+1 AND @si_base+100 AND a.account_type='STUDENT'
  AND a.school_email=CONCAT('student',CAST(s.student_id AS SIGNED)-@si_base,'.demo@student.multi-m.ac.jp');

UPDATE student s JOIN si_demo_student d USING(student_id)
SET s.gender=COALESCE(NULLIF(s.gender,''),IF(MOD(d.n+d.n DIV 32,2)=0,'男性','女性')),
    s.phone=COALESCE(NULLIF(s.phone,''),CONCAT('000-0100-',d.serial_no)),
    s.contact_email=COALESCE(NULLIF(s.contact_email,''),CONCAT('student',d.serial_no,'@example.invalid')),
    s.postal_code=COALESCE(NULLIF(s.postal_code,''),CONCAT('000-',d.serial_no)),
    s.address=COALESCE(NULLIF(s.address,''),CONCAT('見本県あおば市学園町',1+d.n DIV 100,'丁目',1+MOD(d.n,100),'番地')),
    s.address_kana=COALESCE(NULLIF(s.address_kana,''),CONCAT('ミホンケン アオバシ ガクエンチョウ ',1+d.n DIV 100,'チョウメ ',1+MOD(d.n,100),'バンチ')),
    s.photo_key=COALESCE(NULLIF(s.photo_key,''),CONCAT('demo/',d.serial_no,'.jpg')),
    s.row_version=s.row_version+1
WHERE d.n<>19 AND (COALESCE(s.gender,'')='' OR COALESCE(s.phone,'')='' OR COALESCE(s.contact_email,'')=''
   OR COALESCE(s.postal_code,'')='' OR COALESCE(s.address,'')='' OR COALESCE(s.address_kana,'')=''
   OR COALESCE(s.photo_key,'')='');

-- 旧版のテスト資格に限って移行する。デモ以外の生徒に使われているマスタは変更しない。
UPDATE qualification q SET q.qualification_name='CompTIA Network+',q.row_version=q.row_version+1
WHERE q.qualification_id=@si_base+2 AND q.qualification_name='学内制作スタジオ利用認定'
  AND EXISTS (SELECT 1 FROM si_demo_student)
  AND NOT EXISTS (SELECT 1 FROM qualification_attempt qa JOIN student s USING(student_id)
    JOIN account a USING(account_id) WHERE qa.qualification_id=q.qualification_id
    AND (s.student_id NOT BETWEEN @si_base+1 AND @si_base+100
      OR a.school_email<>CONCAT('student',CAST(s.student_id AS SIGNED)-@si_base,'.demo@student.multi-m.ac.jp')));
UPDATE qualification_attempt qa JOIN si_demo_student d USING(student_id) JOIN qualification q USING(qualification_id)
SET qa.expires_on=DATE_ADD(qa.acquired_on,INTERVAL 3 YEAR),qa.row_version=qa.row_version+1
WHERE q.qualification_id=@si_base+2 AND q.qualification_name='CompTIA Network+' AND qa.attempt_no=2
  AND qa.row_version=0 AND qa.expiry_kind='LIMITED' AND qa.expires_on=DATE_ADD(qa.acquired_on,INTERVAL 2 YEAR);

INSERT INTO qualification (qualification_id,qualification_name)
SELECT @si_base+src.id,src.name FROM (
    SELECT 3 id,'日商簿記検定3級' name UNION ALL SELECT 4,'基本情報技術者試験'
) src WHERE EXISTS (SELECT 1 FROM si_demo_student)
  AND NOT EXISTS (SELECT 1 FROM qualification q WHERE q.qualification_id=@si_base+src.id);

-- 最後に在籍した学期の受験例。休学・退学後の受験を生成しない。
CREATE TEMPORARY TABLE si_exam AS
SELECT d.student_id,MOD(d.n,5) AS seat_no,
       IF(MOD(d.n,2)=0,'日商簿記検定3級','基本情報技術者試験') AS qualification_name,
       MAX(LEAST(DATE_ADD(t.starts_on,INTERVAL 35 DAY),t.ends_on,COALESCE(x.exit_on,t.ends_on),
                 DATE('2026-12-09'))) AS exam_date
FROM si_demo_student d JOIN student_membership m USING(student_id) JOIN school_term t USING(term_id)
LEFT JOIN student_exit x ON x.student_id=d.student_id
WHERE m.status_code='ENROLLED' AND t.starts_on<=LEAST(COALESCE(x.exit_on,'2026-12-09'),'2026-12-09')
  AND MOD(d.n,5) IN (0,1)
GROUP BY d.student_id,d.n;
INSERT INTO qualification_attempt
    (student_id,qualification_id,attempt_no,exam_date,result_code,original_checked,acquired_on,expiry_kind,remarks)
SELECT e.student_id,q.qualification_id,1,e.exam_date,
       CASE WHEN MOD(e.seat_no,3)=0 THEN IF(YEAR(e.exam_date)=2026,'PENDING','FAILED') ELSE 'PASSED' END,
       MOD(e.seat_no,3)<>0,IF(MOD(e.seat_no,3)<>0,e.exam_date,NULL),
       IF(MOD(e.seat_no,3)<>0,'UNLIMITED',NULL),
       CASE WHEN MOD(e.seat_no,3)<>0 THEN '合格証を確認済み'
            WHEN YEAR(e.exam_date)=2026 THEN '結果通知待ち' END
FROM si_exam e JOIN qualification q ON q.qualification_name=e.qualification_name
  AND q.qualification_id IN (@si_base+3,@si_base+4)
WHERE NOT EXISTS (SELECT 1 FROM qualification_attempt qa WHERE qa.student_id=e.student_id
  AND qa.qualification_id=q.qualification_id AND qa.attempt_no=1);
DROP TEMPORARY TABLE si_exam,si_demo_student;
