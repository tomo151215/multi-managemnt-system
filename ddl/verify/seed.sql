-- 出典：内閣府「国民の祝日」https://www8.cao.go.jp/chosei/shukujitsu/syukujitsu.csv
-- 公開CSVから2023～2026年度の該当行を抽出。名称「休日」には振替休日と国民の休日を含む。
CREATE TEMPORARY TABLE fixture_holiday (day_date DATE PRIMARY KEY, holiday_name VARCHAR(40) NOT NULL);
INSERT INTO fixture_holiday VALUES
    ('2023-04-29','昭和の日'),
    ('2023-05-03','憲法記念日'),
    ('2023-05-04','みどりの日'),
    ('2023-05-05','こどもの日'),
    ('2023-07-17','海の日'),
    ('2023-08-11','山の日'),
    ('2023-09-18','敬老の日'),
    ('2023-09-23','秋分の日'),
    ('2023-10-09','スポーツの日'),
    ('2023-11-03','文化の日'),
    ('2023-11-23','勤労感謝の日'),
    ('2024-01-01','元日'),
    ('2024-01-08','成人の日'),
    ('2024-02-11','建国記念の日'),
    ('2024-02-12','休日'),
    ('2024-02-23','天皇誕生日'),
    ('2024-03-20','春分の日'),
    ('2024-04-29','昭和の日'),
    ('2024-05-03','憲法記念日'),
    ('2024-05-04','みどりの日'),
    ('2024-05-05','こどもの日'),
    ('2024-05-06','休日'),
    ('2024-07-15','海の日'),
    ('2024-08-11','山の日'),
    ('2024-08-12','休日'),
    ('2024-09-16','敬老の日'),
    ('2024-09-22','秋分の日'),
    ('2024-09-23','休日'),
    ('2024-10-14','スポーツの日'),
    ('2024-11-03','文化の日'),
    ('2024-11-04','休日'),
    ('2024-11-23','勤労感謝の日'),
    ('2025-01-01','元日'),
    ('2025-01-13','成人の日'),
    ('2025-02-11','建国記念の日'),
    ('2025-02-23','天皇誕生日'),
    ('2025-02-24','休日'),
    ('2025-03-20','春分の日'),
    ('2025-04-29','昭和の日'),
    ('2025-05-03','憲法記念日'),
    ('2025-05-04','みどりの日'),
    ('2025-05-05','こどもの日'),
    ('2025-05-06','休日'),
    ('2025-07-21','海の日'),
    ('2025-08-11','山の日'),
    ('2025-09-15','敬老の日'),
    ('2025-09-23','秋分の日'),
    ('2025-10-13','スポーツの日'),
    ('2025-11-03','文化の日'),
    ('2025-11-23','勤労感謝の日'),
    ('2025-11-24','休日'),
    ('2026-01-01','元日'),
    ('2026-01-12','成人の日'),
    ('2026-02-11','建国記念の日'),
    ('2026-02-23','天皇誕生日'),
    ('2026-03-20','春分の日'),
    ('2026-04-29','昭和の日'),
    ('2026-05-03','憲法記念日'),
    ('2026-05-04','みどりの日'),
    ('2026-05-05','こどもの日'),
    ('2026-05-06','休日'),
    ('2026-07-20','海の日'),
    ('2026-08-11','山の日'),
    ('2026-09-21','敬老の日'),
    ('2026-09-22','休日'),
    ('2026-09-23','秋分の日'),
    ('2026-10-12','スポーツの日'),
    ('2026-11-03','文化の日'),
    ('2026-11-23','勤労感謝の日'),
    ('2027-01-01','元日'),
    ('2027-01-11','成人の日'),
    ('2027-02-11','建国記念の日'),
    ('2027-02-23','天皇誕生日'),
    ('2027-03-21','春分の日'),
    ('2027-03-22','休日');

-- 要件の代表ケースがデータ縮小・再生成で消えていないことを、コミット前に確認する。
INSERT INTO fixture_check VALUES
('生徒60人・教職員10人の全アカウントが有効',
 (SELECT COUNT(*)=70 AND SUM(is_active)=70 FROM account)
 AND (SELECT COUNT(*)=60 AND SUM(is_active)=60 FROM student)
 AND (SELECT COUNT(*)=10 AND SUM(is_active)=10 FROM staff)),
('3学科・各2コース。基準日の各コースは1年5人・2年5人',
 (SELECT COUNT(*)=3 FROM department) AND (SELECT COUNT(*)=6 FROM course)
 AND (SELECT COUNT(*)=3 FROM (SELECT department_id FROM course GROUP BY department_id HAVING COUNT(*)=2) AS depts)
 AND (SELECT COUNT(*)=6 FROM (
    SELECT a.course_id FROM student_membership m JOIN term_curriculum tc USING(term_curriculum_id)
    JOIN annual_curriculum a USING(curriculum_id) JOIN school_term t ON t.term_id=m.term_id
    WHERE @as_of BETWEEN t.starts_on AND t.ends_on AND m.status_code='ENROLLED'
    GROUP BY a.course_id HAVING COUNT(DISTINCT m.student_id)=10 AND SUM(a.grade_level=1)=5 AND SUM(a.grade_level=2)=5
 ) AS courses)),
('3.1 写真・連絡先未登録',
 EXISTS (SELECT 1 FROM student WHERE student_id=@fixture_base+20 AND photo_key IS NULL AND phone IS NULL AND address IS NULL)),
('3.1 後期の転コースと復学',
 (SELECT COUNT(DISTINCT c.course_id)=2 FROM student_membership m JOIN term_curriculum tc USING(term_curriculum_id)
  JOIN annual_curriculum c USING(curriculum_id) WHERE m.student_id=@fixture_base+11) AND
 EXISTS (SELECT 1 FROM student_membership a JOIN student_membership b USING(student_id)
  WHERE a.student_id=@fixture_base+39 AND a.status_code='LEAVE' AND b.status_code='ENROLLED' AND a.term_id<b.term_id)),
('4.2 並行する選択授業の片方だけ取消',
 (SELECT COUNT(*) FROM weekly_placement WHERE template_id=@fixture_base+50 AND weekday_no=1 AND period_id=@fixture_base+4)=2 AND
 (SELECT COUNT(*)=1 AND MIN(subject_name)='表現演習' FROM lesson WHERE term_curriculum_id=@fixture_base+50
  AND day_date='2026-12-14' AND period_id=@fixture_base+4)),
('4.2 土曜開校の日別追加',
 (SELECT COUNT(*)=1 AND MIN(x.action_code)='ADD' FROM lesson l JOIN day_change x USING(change_id) WHERE l.day_date='2026-12-12')),
('3.1 留年と担任交代の履歴',
 (SELECT COUNT(DISTINCT IF(c.grade_level=1,c.year_no,NULL))=2 FROM student_membership m
  JOIN term_curriculum tc USING(term_curriculum_id) JOIN annual_curriculum c USING(curriculum_id) WHERE m.student_id=@fixture_base+32)
 AND (SELECT COUNT(DISTINCT staff_id)=2 FROM homeroom_assignment WHERE class_id=@fixture_base+25)),
('5 旧版・新版を使用した授業の保持',
 (SELECT COUNT(DISTINCT l.layout_id)=2 FROM lesson l JOIN seat_layout sl USING(layout_id)
  WHERE sl.plan_id=@fixture_base+49 AND l.confirmed_at IS NOT NULL)),
('5 座席未割当の履修者と座席表未設定の授業',
 EXISTS (SELECT 1 FROM lesson_student r JOIN lesson l USING(lesson_id) WHERE r.student_id=@fixture_base+2
         AND r.layout_id IS NULL AND l.layout_id IS NOT NULL AND l.confirmed_at IS NOT NULL)
 AND EXISTS (SELECT 1 FROM lesson WHERE layout_id IS NULL AND confirmed_at IS NULL)),
('6.2 終日連絡と異なる2時限の連絡・未来日は実績なし',
 (SELECT COUNT(*) FROM notice_period WHERE student_id=@fixture_base+2 AND day_date=@as_of)=2 AND
 EXISTS (SELECT 1 FROM notice_day WHERE student_id=@fixture_base+1 AND scope_code='ALL' AND day_date>@as_of) AND
 NOT EXISTS (SELECT 1 FROM attendance a JOIN lesson l USING(lesson_id) WHERE l.day_date>@as_of)),
('6.2 基準日の朝HRから遅刻・早退・公欠を継承可能',
 (SELECT COUNT(DISTINCT a.attendance_code)=3 FROM attendance a JOIN completed_lesson l USING(lesson_id)
  WHERE l.day_date=@as_of AND l.lesson_kind='HR' AND a.student_id BETWEEN @fixture_base+3 AND @fixture_base+5)),
('6–7 行事3コマ中2コマ認定・全5区分',
 (SELECT COUNT(*)=3 AND SUM(a.attendance_code IN ('PRESENT','EXCUSED'))=2 AND SUM(a.attendance_code='EARLY')=1
  FROM attendance a JOIN completed_lesson l USING(lesson_id) WHERE a.student_id=@fixture_base+1
  AND l.day_date='2026-06-01' AND l.lesson_kind='EVENT' AND l.counts_as_period=1) AND
 (SELECT COUNT(DISTINCT attendance_code)=5 FROM attendance)),
('8.1 未入力・0点・非公開を区別',
 EXISTS (SELECT 1 FROM term_grade WHERE student_id=@fixture_base+4 AND score=0 AND published_at IS NOT NULL) AND
 EXISTS (SELECT 1 FROM term_grade WHERE published_at IS NULL) AND EXISTS (
   SELECT 1 FROM enrollment e JOIN subject_offering o USING(offering_id) JOIN school_term t USING(term_id)
   LEFT JOIN term_grade g USING(student_id,offering_id) WHERE e.student_id=@fixture_base+5 AND o.subject_id=@fixture_base+3
   AND t.year_no=2026 AND t.term_no=1 AND g.student_id IS NULL)),
('8.1 年間79.5点・評価B',
 (SELECT COUNT(*)=2 AND AVG(score)=79.5 FROM term_grade g JOIN enrollment e USING(offering_id,student_id)
  JOIN school_term t USING(term_id) JOIN subject_offering o USING(offering_id) WHERE e.student_id=@fixture_base+31
  AND o.subject_id=@fixture_base+2 AND t.year_no=2025 AND g.published_at IS NOT NULL)),
('8.2 全員同点の母標準偏差0',
 (SELECT COUNT(*)>1 AND STDDEV_POP(score)=0 FROM term_grade g JOIN enrollment e USING(offering_id,student_id)
  JOIN school_term t USING(term_id) JOIN subject_offering o USING(offering_id)
  WHERE o.subject_id=@fixture_base+5 AND t.year_no=2025 AND t.term_no=1 AND g.published_at IS NOT NULL)),
('8.2 公開点の競技順位は1位・1位・3位',
 (SELECT SUM(standing=1)=2 AND MIN(CASE WHEN standing>1 THEN standing END)=3 FROM (
   SELECT RANK() OVER(ORDER BY g.score DESC) AS standing FROM term_grade g
   JOIN enrollment e USING(offering_id,student_id) JOIN school_term t USING(term_id) JOIN subject_offering o USING(offering_id)
   WHERE t.year_no=2025 AND t.term_no=1 AND o.subject_id=@fixture_base+3 AND g.published_at IS NOT NULL
 ) AS ranked)),
('9 資格の期限当日・期限翌日',
 (SELECT COUNT(DISTINCT expires_on)=2 FROM qualification_attempt WHERE qualification_id=@fixture_base+5
  AND result_code='PASSED' AND expires_on BETWEEN DATE_SUB(@as_of,INTERVAL 1 DAY) AND @as_of)),
('10.1 選考全11種・全4結果・全5会場',
 (SELECT COUNT(DISTINCT selection_kind)=11 AND COUNT(DISTINCT result_code)=4 AND COUNT(DISTINCT venue_code)=5 FROM selection_step)),
('10.2 応募全体の全8状態（履歴なしを含む）',
 (SELECT COUNT(DISTINCT COALESCE(p.progress_code,'CONSIDERING'))=8 FROM job_application j
  LEFT JOIN application_progress p ON p.application_id=j.application_id AND p.sequence_no=(
   SELECT MAX(sequence_no) FROM application_progress WHERE application_id=j.application_id))),
('全員に4社以上の応募先と3社以上の実応募・複数の選考段階',
 (SELECT COUNT(*)=60 FROM (
   SELECT j.student_id FROM job_application j
   JOIN (SELECT application_id,COUNT(*) AS steps FROM selection_step GROUP BY application_id) s USING(application_id)
   LEFT JOIN application_progress p ON p.application_id=j.application_id AND p.sequence_no=1
   GROUP BY j.student_id HAVING COUNT(DISTINCT company_id)>=4
    AND COUNT(DISTINCT IF(p.progress_code='APPLIED',company_id,NULL))>=3 AND SUM(steps>=3)>=2
 ) AS applicants)),
('同一企業への再応募は別案件',
 (SELECT COUNT(*)=5 AND COUNT(DISTINCT company_id)=4 FROM job_application WHERE student_id=@fixture_base+33)),
('内定通知・辞退・不合格に対応する実績',
 EXISTS(SELECT 1 FROM application_progress p JOIN application_progress i USING(application_id)
   JOIN application_progress w USING(application_id) WHERE i.progress_code='INFORMAL_OFFER'
   AND p.progress_code='OFFER' AND w.progress_code='WITHDRAWN'
   AND i.recorded_at<p.recorded_at AND p.recorded_at<w.recorded_at)
 AND NOT EXISTS(SELECT 1 FROM application_progress p LEFT JOIN selection_step s USING(selection_id)
    WHERE p.progress_code='REJECTED' AND (s.selection_id IS NULL OR s.result_code<>'FAILED'))),
('選考日・通知日と実施状態に矛盾なし',
 NOT EXISTS (SELECT 1 FROM selection_step s JOIN job_application j USING(application_id)
     WHERE DATE(s.starts_at)<j.opened_on OR (state_code='DONE' AND (s.ends_at IS NULL OR s.ends_at>NOW()))
        OR (state_code='PLANNED' AND s.starts_at<=NOW()))
 AND NOT EXISTS (SELECT 1 FROM application_progress p LEFT JOIN selection_step s USING(selection_id)
     WHERE p.recorded_at>NOW() OR p.recorded_at<s.ends_at)
 AND NOT EXISTS (SELECT 1 FROM selection_step a JOIN selection_step b USING(application_id)
     WHERE a.sort_no<b.sort_no AND a.ends_at>b.starts_at)),
('全応募の最新進捗と検討中の区別',
 NOT EXISTS(SELECT 1 FROM fixture_case f LEFT JOIN application_progress p
   ON p.application_id=f.application_id AND p.sequence_no=(
      SELECT MAX(x.sequence_no) FROM application_progress x WHERE x.application_id=f.application_id)
   WHERE f.phase<>COALESCE(p.progress_code,'CONSIDERING'))),
('同じ生徒の選考時間に重複なし', NOT EXISTS(
 SELECT 1 FROM job_application x JOIN job_application y ON x.student_id=y.student_id
 JOIN selection_step a ON x.application_id=a.application_id
 JOIN selection_step b ON y.application_id=b.application_id AND a.selection_id<b.selection_id
 WHERE a.starts_at<b.ends_at AND b.starts_at<a.ends_at)),
('面接回答、作品審査、結果待ち、日時未定の予定',
 EXISTS (SELECT 1 FROM selection_qa GROUP BY selection_id HAVING COUNT(*)>1)
 AND EXISTS (SELECT 1 FROM selection_step WHERE selection_kind='OTHER' AND other_name IS NOT NULL)
 AND EXISTS (SELECT 1 FROM selection_step WHERE state_code='DONE' AND judged=1 AND result_code='UNKNOWN')
 AND EXISTS (SELECT 1 FROM selection_step WHERE state_code='PLANNED' AND starts_at IS NULL)),
('確定した学校会場の全選考に対応する予約',
 NOT EXISTS (SELECT 1 FROM selection_step s LEFT JOIN school_booking b USING(selection_id)
   WHERE s.venue_code='SCHOOL' AND s.starts_at IS NOT NULL AND s.ends_at IS NOT NULL
    AND (b.selection_id IS NULL OR TIMESTAMP(b.day_date,b.starts_at)>s.starts_at OR TIMESTAMP(b.day_date,b.ends_at)<s.ends_at))),
('10.4 本人予約・代理予約',
 (SELECT COUNT(DISTINCT a.account_type)=2 FROM school_booking b JOIN account a ON a.account_id=b.booked_by WHERE b.day_date>@as_of)),
('11 履歴書の途中保存・写真付き完成例・証明書担当者',
 EXISTS (SELECT 1 FROM resume WHERE written_on IS NULL AND phone IS NULL) AND
 EXISTS (SELECT 1 FROM resume r JOIN resume_photo p USING(photo_id,student_id) JOIN resume_entry e USING(resume_id)
         WHERE r.written_on IS NOT NULL AND r.phone IS NOT NULL AND p.media_type='image/jpeg') AND
 EXISTS (SELECT 1 FROM school_setting s JOIN staff f ON f.staff_id=s.certificate_staff_id JOIN account a USING(account_id)
         WHERE a.is_active=1 AND a.school_email<>''));

-- 6月29日終了時点の2番の前期応用演習。今週・端数週を除いた登録済みの授業週を使用する。
INSERT INTO fixture_check
WITH actual AS (
 SELECT COUNT(*) AS total,SUM(a.attendance_code IN ('PRESENT','EXCUSED')) AS credited
 FROM attendance a JOIN completed_lesson l USING(lesson_id) JOIN subject_offering o USING(offering_id)
 WHERE a.student_id=@fixture_base+2 AND o.term_curriculum_id=@fixture_base+49 AND o.subject_id=@fixture_base+5
   AND l.counts_as_period=1 AND l.day_date<='2026-06-29'
), plan AS (
 SELECT (SELECT COUNT(*) FROM weekly_placement p JOIN subject_offering o USING(offering_id)
         WHERE p.template_id=@fixture_base+49 AND o.subject_id=@fixture_base+5) AS periods,
        (SELECT SUM(is_teaching) FROM forecast_week WHERE template_id=@fixture_base+49 AND week_start>='2026-07-06') AS weeks_left
)
SELECT '7.2 実績60・認定36・残り40・必要31・必要率77.5%',
       total=60 AND credited=36 AND periods=5 AND weeks_left=8 AND
       100*(CEIL(2*(total+periods*weeks_left)/3)-credited)/(periods*weeks_left)=77.5 FROM actual CROSS JOIN plan;

-- 条件に合わない場合はCHECK制約で停止し、投入全体をロールバックする。
INSERT INTO fixture_check VALUES
('宮崎市の天気予報キャッシュの初期行',
 (SELECT COUNT(*)=1 FROM miyazaki_weather_cache WHERE city_id='450010')),
('生徒60人・番号付きアカウント',
 (SELECT COUNT(*) FROM student s JOIN account a USING(account_id)
  WHERE s.student_id BETWEEN @fixture_base+1 AND @fixture_base+60
    AND a.school_email=CONCAT('student',s.student_id-@fixture_base,'.demo@student.multi-m.ac.jp') AND a.account_type='STUDENT')=60),
('任意項目未登録の20番を除く59人の顔写真・基本情報',
 (SELECT COUNT(*)=59 AND COUNT(DISTINCT photo_key)=59 FROM student
  WHERE student_id BETWEEN @fixture_base+1 AND @fixture_base+60
    AND photo_key=CONCAT('demo/',LPAD(student_id-@fixture_base,4,'0'),'.jpg')
    AND gender<>'' AND phone<>'' AND postal_code<>'' AND address<>'' AND address_kana<>'' AND contact_email<>'')),
('全員に有効な資格3種類以上、再受験・結果待ち・不合格が混在',
 (SELECT COUNT(*)=60 FROM (
    SELECT student_id FROM qualification_attempt WHERE result_code='PASSED' AND original_checked=1
    AND acquired_on<=@as_of AND (expires_on IS NULL OR expires_on>=@as_of)
    GROUP BY student_id HAVING COUNT(DISTINCT qualification_id)>=3
 ) AS qualified)
 AND EXISTS (SELECT 1 FROM qualification_attempt WHERE result_code='PENDING')
 AND EXISTS (SELECT 1 FROM qualification_attempt a JOIN qualification_attempt b USING(student_id,qualification_id)
     WHERE a.result_code='FAILED' AND b.result_code='PASSED' AND a.attempt_no<b.attempt_no AND a.exam_date<b.exam_date)),
('デモ生徒と教職員に同一姓名なし',NOT EXISTS (
 SELECT 1 FROM staff f JOIN student s ON s.family_name=f.family_name AND s.given_name=f.given_name
 WHERE f.staff_id BETWEEN @fixture_base+1001 AND @fixture_base+1010
   AND s.student_id BETWEEN @fixture_base+1 AND @fixture_base+60)),
('教師10人・有効な番号付きアカウント',
 (SELECT COUNT(*) FROM staff s JOIN account a USING(account_id)
  WHERE s.staff_id BETWEEN @fixture_base+1001 AND @fixture_base+1010
    AND a.school_email=CONCAT('staff',s.staff_id-@fixture_base-1000,'.demo@teacher.multi-m.ac.jp') AND a.is_active=1)=10),
('アカウント・個別ハッシュ件数',
 (SELECT COUNT(*)=70 AND COUNT(DISTINCT password_hash)=70 FROM account)),
('全生徒に学期所属あり',NOT EXISTS (
 SELECT 1 FROM student s WHERE NOT EXISTS (SELECT 1 FROM student_membership m WHERE m.student_id=s.student_id))),
('全教師に授業あり',NOT EXISTS (
 SELECT 1 FROM staff s WHERE NOT EXISTS (SELECT 1 FROM lesson l WHERE l.staff_id=s.staff_id))),
('4年度の全学校日・8学期',
 (SELECT COUNT(*) FROM school_calendar WHERE day_date BETWEEN '2023-04-01' AND '2027-03-31')=1461 AND
 (SELECT COUNT(*) FROM school_term WHERE year_no BETWEEN 2023 AND 2026)=8),
('国民の祝日・休日75日',
 (SELECT COUNT(*) FROM fixture_holiday h JOIN school_calendar d USING(day_date)
  WHERE d.day_kind='HOLIDAY' AND d.holiday_name IS NOT NULL)=75 AND
 (SELECT COUNT(*) FROM school_calendar WHERE holiday_name IS NOT NULL)=75 AND
 NOT EXISTS(SELECT 1 FROM calendar_item WHERE item_kind='祝休日')),
('非開校日に授業なし・土曜開校は日別追加のみ',NOT EXISTS (
 SELECT 1 FROM lesson l JOIN school_calendar d USING(day_date) WHERE d.day_kind<>'OPEN' OR (WEEKDAY(d.day_date)>=5 AND l.change_id IS NULL))),
('基準日は1年A組の朝HRだけ確定、未来日は未確定',NOT EXISTS (
 SELECT 1 FROM lesson WHERE confirmed_at IS NOT NULL AND (day_date>@as_of OR
   (day_date=@as_of AND (term_curriculum_id NOT IN (@fixture_base+50,@fixture_base+52) OR lesson_kind<>'HR'))))),
('履修から全員を抽出',(SELECT COUNT(*) FROM lesson_student)=
 (SELECT COUNT(*) FROM lesson l JOIN enrollment e USING(offering_id))),
('確定出欠を在籍のある3年度に収録',(SELECT COUNT(DISTINCT d.year_no) FROM lesson l JOIN school_calendar d USING(day_date) WHERE l.confirmed_at IS NOT NULL)=3),
('全員確定の授業に出欠欠落なし',NOT EXISTS(
 SELECT 1 FROM lesson l JOIN lesson_student t USING(lesson_id) LEFT JOIN attendance a USING(lesson_id,student_id)
 WHERE l.confirmed_at IS NOT NULL AND a.student_id IS NULL)),
('成績対象外の朝HRなし',NOT EXISTS(SELECT 1 FROM term_grade g JOIN subject_offering o USING(offering_id) WHERE o.subject_kind='HR')),
('休学中の履修なし',NOT EXISTS(SELECT 1 FROM enrollment e JOIN student_membership m USING(student_id,term_id) WHERE m.status_code='LEAVE')),
('予約間隔5分以上',NOT EXISTS(SELECT 1 FROM school_booking a JOIN school_booking b ON b.room_id=a.room_id AND b.day_date=a.day_date
 AND a.selection_id<b.selection_id AND a.starts_at<ADDTIME(b.ends_at,'00:05:00') AND b.starts_at<ADDTIME(a.ends_at,'00:05:00'))),
('4室すべてに開校日の予約あり',
 (SELECT COUNT(DISTINCT room_id)=4 AND SUM(day_kind<>'OPEN' OR WEEKDAY(day_date)>=5)=0
  FROM school_booking JOIN school_calendar USING(day_date))),
('全ての教職員・生徒のハッシュはbcryptコスト12',
 (SELECT COUNT(*)=70 FROM account WHERE CHAR_LENGTH(password_hash)=60 AND SUBSTRING(password_hash,5,2)='12')),
('テーブル・ビュー・トリガー・ルーチンが揃っている',
 (SELECT COUNT(*)=52 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_type='BASE TABLE')
 AND (SELECT COUNT(*)=2 FROM information_schema.views WHERE table_schema=DATABASE())
 AND (SELECT COUNT(*)=54 FROM information_schema.triggers WHERE trigger_schema=DATABASE())
 AND (SELECT COUNT(*)=18 FROM information_schema.routines WHERE routine_schema=DATABASE()));
SELECT test_name AS failed_check FROM fixture_check WHERE NOT (ok <=> 1);
CREATE TEMPORARY TABLE fixture_assertion (passed TINYINT NOT NULL CHECK(passed=1));
INSERT INTO fixture_assertion SELECT COUNT(*)=0 FROM fixture_check WHERE NOT (ok <=> 1);
SELECT d.year_no AS school_year, COUNT(DISTINCT l.lesson_id) AS lessons, COUNT(a.student_id) AS attendance_rows
FROM school_calendar d JOIN lesson l USING(day_date) LEFT JOIN attendance a USING(lesson_id)
GROUP BY d.year_no ORDER BY d.year_no;
SELECT CONCAT('checks_passed=',COUNT(*)) AS checks_passed FROM fixture_check;
COMMIT;
SET timestamp = 0;
