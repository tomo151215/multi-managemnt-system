-- 共通のITリテラシーと専門2分野。校内認定の有効期間はこの検証校の設定。
INSERT INTO qualification (qualification_id,qualification_name)
SELECT @fixture_base+n+1,ELT(n+1,
    'ITパスポート試験','CompTIA Network+','日商簿記検定3級','基本情報技術者試験',
    '学内実習認定','情報セキュリティマネジメント試験','Javaプログラミング能力認定試験 3級',
    'C言語プログラミング能力認定試験 3級','ゲーム制作基礎認定（学内）',
    '色彩検定 3級','Photoshopクリエイター能力認定試験 スタンダード',
    'Webクリエイター能力認定試験 エキスパート','モバイルアプリ制作認定（学内）',
    'CGクリエイター検定 ベーシック','映像合成実技認定（学内）',
    'Illustratorクリエイター能力認定試験 スタンダード','デッサン実技認定（学内）')
FROM fixture_n WHERE n<17;

-- 各自に異なる3資格の取得実績。5人ごとに1人は専門科目を再受験して合格。
CREATE TEMPORARY TABLE fixture_exam AS
SELECT s.student_id,s.seat_no,k.n AS slot_no,
       CASE WHEN k.n=0 THEN 1
            WHEN k.n=1 THEN ELT(s.course_no+1,7,8,10,12,14,16)
            ELSE ELT(s.course_no+1,4,9,11,13,15,17) END + 0 AS code,
       MAKEDATE(GREATEST(2025,s.cohort),145+52*k.n+3*s.seat_no+MOD(s.course_no,3)) AS exam_day
FROM fixture_student s JOIN fixture_n k ON k.n<3;

INSERT INTO qualification_attempt
    (student_id,qualification_id,attempt_no,exam_date,result_code,original_checked,remarks)
SELECT student_id,@fixture_base+code,1,exam_day-INTERVAL 35 DAY,'FAILED',0,'講評で指摘された課題を補習し、再受験'
FROM fixture_exam WHERE seat_no=2 AND slot_no=1;

INSERT INTO qualification_attempt
    (student_id,qualification_id,attempt_no,exam_date,result_code,original_checked,
     acquired_on,expiry_kind,expires_on,remarks)
SELECT student_id,@fixture_base+code,1+(seat_no=2 AND slot_no=1),exam_day,'PASSED',1,
       exam_day+INTERVAL 10 DAY,IF(code IN (9,13,15,17),'LIMITED','UNLIMITED'),
       IF(code IN (9,13,15,17),exam_day+INTERVAL 10 DAY+INTERVAL 2 YEAR,NULL),
       IF(seat_no=2 AND slot_no=1,'再受験で合格。合格証を確認','合格証を確認')
FROM fixture_exam;

-- 期限当日、期限切れ、資格更新を確認できる追加の合格例。
INSERT INTO qualification_attempt
    (student_id,qualification_id,attempt_no,exam_date,result_code,original_checked,
     acquired_on,expiry_kind,expires_on,remarks)
SELECT student_id,@fixture_base+IF(course_no=0,2,5),1,'2026-06-04','PASSED',1,'2026-06-09','LIMITED',
       IF(course_no=0,'2029-06-09',DATE_ADD(@as_of,INTERVAL (seat_no-1) DAY)),
       IF(course_no=0,'認定証を確認','スタジオの安全講習を修了')
FROM fixture_student WHERE seat_no<=2 AND student_id>@fixture_base+30;

INSERT INTO qualification_attempt
    (student_id,qualification_id,attempt_no,exam_date,result_code,original_checked,remarks)
SELECT student_id,@fixture_base+IF(course_no IN (2,4,5),3,6),1,
       IF(seat_no=0,'2026-12-12','2026-11-15'),
       IF(seat_no=0,'PENDING','FAILED'),0,
       IF(seat_no=0,'結果通知待ち','苦手分野を確認し、次回の申込日を担任に相談')
FROM fixture_student WHERE seat_no IN (0,4);
