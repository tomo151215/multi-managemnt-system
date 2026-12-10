-- 要件の代表ケースがデータ縮小・再生成で消えていないことを、コミット前に確認する。
INSERT INTO fixture_check VALUES
('2–3 生徒100人、うち卒業・退学後の手動停止60人',
 (SELECT COUNT(*)=100 AND SUM(a.is_active=0)=60
    AND SUM(a.is_active<>(x.student_id IS NULL) OR s.is_active<>a.is_active)=0
  FROM student s JOIN account a USING(account_id) LEFT JOIN student_exit x USING(student_id))),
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
 (SELECT COUNT(DISTINCT c.year_no)=2 AND MAX(c.grade_level)=1 FROM student_membership m
  JOIN term_curriculum tc USING(term_curriculum_id) JOIN annual_curriculum c USING(curriculum_id) WHERE m.student_id=@fixture_base+22)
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
  JOIN school_term t USING(term_id) JOIN subject_offering o USING(offering_id) WHERE e.student_id=@fixture_base+21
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
('10.3 同一企業への再応募と応募案件0件の在籍者',
 (SELECT COUNT(*)=2 AND COUNT(DISTINCT company_id)=1 FROM job_application WHERE student_id=@fixture_base+23) AND
 EXISTS (SELECT 1 FROM student s WHERE s.student_id=@fixture_base+5 AND s.is_active=1 AND
  NOT EXISTS (SELECT 1 FROM job_application j WHERE j.student_id=s.student_id))),
('10.3 比較集団2人',
 (SELECT COUNT(*)=2 FROM student_membership WHERE term_curriculum_id=@fixture_base+56 AND status_code='ENROLLED')),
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
