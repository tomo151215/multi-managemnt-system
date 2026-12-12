-- 条件に合わない場合はCHECK制約で停止し、投入全体をロールバックする。
INSERT INTO fixture_check VALUES
('宮崎市の天気予報キャッシュの初期行',
 (SELECT COUNT(*)=1 FROM miyazaki_weather_cache WHERE city_id='450010')),
('生徒100人・番号付きアカウント',
 (SELECT COUNT(*) FROM student s JOIN account a USING(account_id)
  WHERE s.student_id BETWEEN @fixture_base+1 AND @fixture_base+100
    AND a.school_email=CONCAT('student',s.student_id-@fixture_base,'.demo@student.multi-m.ac.jp') AND a.account_type='STUDENT')=100),
('任意項目未登録の20番を除く99人の顔写真・基本情報',
 (SELECT COUNT(*)=99 AND COUNT(DISTINCT photo_key)=99 FROM student
  WHERE student_id BETWEEN @fixture_base+1 AND @fixture_base+100
    AND photo_key=CONCAT('demo/',LPAD(student_id-@fixture_base,4,'0'),'.jpg')
    AND gender<>'' AND phone<>'' AND postal_code<>'' AND address<>'' AND address_kana<>'' AND contact_email<>'')),
('資格の結果待ち・合格未取得・会計の受験例',
 EXISTS (SELECT 1 FROM qualification_attempt WHERE result_code='PENDING') AND EXISTS
 (SELECT 1 FROM student s WHERE NOT EXISTS (SELECT 1 FROM qualification_attempt a
    WHERE a.student_id=s.student_id AND a.result_code='PASSED')) AND EXISTS
 (SELECT 1 FROM qualification_attempt a JOIN qualification q USING(qualification_id) WHERE q.qualification_name='日商簿記検定3級')),
('デモ生徒と教職員に同一姓名なし',NOT EXISTS (
 SELECT 1 FROM staff f JOIN student s ON s.family_name=f.family_name AND s.given_name=f.given_name
 WHERE f.staff_id BETWEEN @fixture_base+1001 AND @fixture_base+1010
   AND s.student_id BETWEEN @fixture_base+1 AND @fixture_base+100)),
('教師10人・有効な番号付きアカウント',
 (SELECT COUNT(*) FROM staff s JOIN account a USING(account_id)
  WHERE s.staff_id BETWEEN @fixture_base+1001 AND @fixture_base+1010
    AND a.school_email=CONCAT('staff',s.staff_id-@fixture_base-1000,'.demo@teacher.multi-m.ac.jp') AND a.is_active=1)=10),
('アカウント・個別ハッシュ件数',
 (SELECT COUNT(*)=110 AND COUNT(DISTINCT password_hash)=110 FROM account)),
('全生徒に学期所属あり',NOT EXISTS (
 SELECT 1 FROM student s WHERE NOT EXISTS (SELECT 1 FROM student_membership m WHERE m.student_id=s.student_id))),
('全教師に授業あり',NOT EXISTS (
 SELECT 1 FROM staff s WHERE NOT EXISTS (SELECT 1 FROM lesson l WHERE l.staff_id=s.staff_id))),
('4年度の全学校日・8学期',
 (SELECT COUNT(*) FROM school_day WHERE day_date BETWEEN '2023-04-01' AND '2027-03-31')=1461 AND
 (SELECT COUNT(*) FROM school_term WHERE year_no BETWEEN 2023 AND 2026)=8),
('国民の祝日・休日75日',
 (SELECT COUNT(*) FROM fixture_holiday h JOIN school_day d USING(day_date)
  WHERE d.day_kind='HOLIDAY')=75),
('非開校日に授業なし・土曜開校は日別追加のみ',NOT EXISTS (
 SELECT 1 FROM lesson l JOIN school_day d USING(day_date) WHERE d.day_kind<>'OPEN' OR (WEEKDAY(d.day_date)>=5 AND l.change_id IS NULL))),
('基準日は1年A組の朝HRだけ確定、未来日は未確定',NOT EXISTS (
 SELECT 1 FROM lesson WHERE confirmed_at IS NOT NULL AND (day_date>@as_of OR
   (day_date=@as_of AND (term_curriculum_id<>@fixture_base+50 OR lesson_kind<>'HR'))))),
('履修から全員を抽出',(SELECT COUNT(*) FROM lesson_student)=
 (SELECT COUNT(*) FROM lesson l JOIN enrollment e USING(offering_id))),
('確定出欠を全年度に収録',(SELECT COUNT(DISTINCT d.year_no) FROM lesson l JOIN school_day d USING(day_date) WHERE l.confirmed_at IS NOT NULL)=4),
('全員確定の授業に出欠欠落なし',NOT EXISTS(
 SELECT 1 FROM lesson l JOIN lesson_student t USING(lesson_id) LEFT JOIN attendance a USING(lesson_id,student_id)
 WHERE l.confirmed_at IS NOT NULL AND a.student_id IS NULL)),
('成績対象外の朝HRなし',NOT EXISTS(SELECT 1 FROM term_grade g JOIN subject_offering o USING(offering_id) WHERE o.subject_kind='HR')),
('休学中の履修なし',NOT EXISTS(SELECT 1 FROM enrollment e JOIN student_membership m USING(student_id,term_id) WHERE m.status_code='LEAVE')),
('予約間隔5分以上',NOT EXISTS(SELECT 1 FROM school_booking a JOIN school_booking b ON b.room_id=a.room_id AND b.day_date=a.day_date
 AND a.selection_id<b.selection_id AND a.starts_at<ADDTIME(b.ends_at,'00:05:00') AND b.starts_at<ADDTIME(a.ends_at,'00:05:00'))),
('全年度に校内予約あり',(SELECT COUNT(DISTINCT d.year_no) FROM school_booking b JOIN school_day d USING(day_date))=4);
SELECT d.year_no AS school_year, COUNT(DISTINCT l.lesson_id) AS lessons, COUNT(a.student_id) AS attendance_rows
FROM school_day d JOIN lesson l USING(day_date) LEFT JOIN attendance a USING(lesson_id)
GROUP BY d.year_no ORDER BY d.year_no;
SELECT COUNT(*) AS checks_passed FROM fixture_check;
COMMIT;
SET timestamp = 0;
