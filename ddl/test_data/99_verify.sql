-- すべて同じトランザクション内で検査する。制約違反はmysqlのバッチ入力を停止させる。
INSERT INTO fixture_check VALUES
('10年度・全学校日',(SELECT COUNT(*) FROM school_day WHERE year_no BETWEEN 2016 AND 2025)=3652),
('履修から全員を抽出',(SELECT COUNT(*) FROM lesson_student)=
 (SELECT COUNT(*) FROM lesson l JOIN enrollment e USING(offering_id))),
('出欠100万行以上',(SELECT COUNT(*) FROM attendance)>=1000000),
('全員確定の授業に出欠欠落なし',NOT EXISTS(
 SELECT 1 FROM lesson l JOIN lesson_student t USING(lesson_id) LEFT JOIN attendance a USING(lesson_id,student_id)
 WHERE l.confirmed_at IS NOT NULL AND a.student_id IS NULL)),
('成績対象外の朝HRなし',NOT EXISTS(SELECT 1 FROM term_grade g JOIN subject_offering o USING(offering_id) WHERE o.subject_kind='HR')),
('休学中の履修なし',NOT EXISTS(SELECT 1 FROM enrollment e JOIN student_membership m USING(student_id,term_id) WHERE m.status_code='LEAVE')),
('予約間隔5分以上',NOT EXISTS(SELECT 1 FROM school_booking a JOIN school_booking b ON b.room_id=a.room_id AND b.day_date=a.day_date
 AND a.selection_id<b.selection_id AND a.starts_at<ADDTIME(b.ends_at,'00:05:00') AND b.starts_at<ADDTIME(a.ends_at,'00:05:00'))),
('1年目と10年目の両方に予約あり',(SELECT COUNT(DISTINCT YEAR(day_date)) FROM school_booking)>=10);
-- 過年度の卒業者は教職員が停止済みというテスト状態を再現する。
UPDATE account AS a JOIN student AS s USING(account_id) JOIN student_exit AS x USING(student_id)
SET a.is_active=0 WHERE s.student_id BETWEEN @fixture_base+1 AND @fixture_base+704 AND x.exit_on<=@as_of;
SELECT y.year_no AS school_year, COUNT(DISTINCT l.lesson_id) AS lessons, COUNT(a.student_id) AS attendance_rows
FROM school_year y JOIN school_day d USING(year_no) JOIN lesson l USING(day_date)
LEFT JOIN attendance a USING(lesson_id) WHERE y.year_no BETWEEN 2016 AND 2025
GROUP BY y.year_no ORDER BY y.year_no;
SELECT COUNT(*) AS checks_passed FROM fixture_check;
COMMIT;
SET timestamp = 0;
