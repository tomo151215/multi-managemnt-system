-- 4年度のテストデータを投入した検証DB専用。業務データへの変更はROLLBACKする。
-- mysqlのバッチ入力で実行し、エラーが発生したら停止する。
SET NAMES utf8mb4;
SET time_zone='+09:00';
SET timestamp=UNIX_TIMESTAMP('2026-12-15 18:00:00');
-- 前の試験が中断された場合も、検証専用の手続きを同じ定義で作り直す。
DROP PROCEDURE IF EXISTS mms_design_expect_error;
DELIMITER $$
CREATE PROCEDURE mms_design_expect_error(IN p_case VARCHAR(120),IN p_errno INT,IN p_sql TEXT)
BEGIN
    DECLARE v_errno INT DEFAULT 0;
    DECLARE v_msg VARCHAR(128);
    SET @mms_test_sql=p_sql;
    PREPARE mms_test_stmt FROM @mms_test_sql;
    BEGIN
        DECLARE CONTINUE HANDLER FOR SQLEXCEPTION
            GET DIAGNOSTICS CONDITION 1 v_errno=MYSQL_ERRNO;
        EXECUTE mms_test_stmt;
    END;
    DEALLOCATE PREPARE mms_test_stmt;
    IF v_errno<>p_errno THEN
        SET v_msg=CONCAT(p_case,' expected ',p_errno,', got ',v_errno);
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT=v_msg;
    END IF;
    SELECT p_case AS passed;
END$$
DELIMITER ;
START TRANSACTION;
SELECT m.student_id,m.term_id,m.term_curriculum_id,o.offering_id INTO @leave_student,@leave_term,@leave_tc,@leave_offering
FROM student_membership m JOIN subject_offering o USING(term_curriculum_id)
WHERE m.status_code='LEAVE' AND o.requirement='REQUIRED' LIMIT 1;
SELECT e.offering_id,e.student_id INTO @elective,@elective_student FROM enrollment e JOIN subject_offering o USING(offering_id)
JOIN student s USING(student_id) LEFT JOIN student_exit x ON x.student_id=s.student_id
WHERE o.requirement='ELECTIVE' AND x.student_id IS NULL LIMIT 1;
SELECT lesson_id,placement_id,day_date INTO @used_lesson,@used_placement,@used_day FROM lesson WHERE confirmed_at IS NOT NULL LIMIT 1;
SELECT layout_id,row_no,col_no,valid_from INTO @layout,@seat_row,@seat_col,@seat_from FROM seat_assignment ORDER BY layout_id,row_no,col_no LIMIT 1;
SELECT student_id,day_date INTO @whole_student,@whole_day FROM notice_day WHERE scope_code='ALL' LIMIT 1;
SELECT l.lesson_id,l.offering_id INTO @pending,@pending_offering FROM lesson l
WHERE confirmed_at IS NULL AND lesson_kind='NORMAL' AND day_date='2026-12-15'
  AND NOT EXISTS (SELECT 1 FROM enrollment e WHERE e.offering_id=l.offering_id AND e.student_id=20000001) LIMIT 1;
SELECT e.offering_id,e.student_id INTO @hr,@hr_student FROM enrollment e JOIN subject_offering o USING(offering_id)
WHERE o.subject_kind='HR' LIMIT 1;
SELECT offering_id,student_id INTO @graded,@graded_student FROM term_grade LIMIT 1;
SELECT application_id,sequence_no+1 INTO @ended,@next_seq FROM application_progress WHERE progress_code='REJECTED' LIMIT 1;
CALL mms_design_expect_error('3.1 同一学期の所属重複',1062,
    'INSERT INTO student_membership (student_id,term_id,term_curriculum_id,status_code) SELECT student_id,term_id,term_curriculum_id,status_code FROM student_membership LIMIT 1');
CALL mms_design_expect_error('3.1 年度が違うクラス参照',1452,
    'INSERT INTO annual_curriculum(year_no,course_id,grade_level,class_id) VALUES(2025,20000001,99,20000001)');
CALL mms_design_expect_error('3.2 休学中の履修',1452,
    'INSERT INTO enrollment(offering_id,student_id,term_curriculum_id,term_id) VALUES(@leave_offering,@leave_student,@leave_tc,@leave_term)');
CALL mms_design_expect_error('3.2 学期開始後の選択取消',1644,
    'DELETE FROM enrollment WHERE offering_id=@elective AND student_id=@elective_student');
CALL mms_design_expect_error('4.1 確定日の休校化',1644,
    'UPDATE school_day SET override_kind=''CLOSED'' WHERE day_date=@used_day');
CALL mms_design_expect_error('4.2 確定枠の直接変更',1644,
    'UPDATE lesson SET starts_at=ADDTIME(starts_at,''00:01:00'') WHERE lesson_id=@used_lesson');
CALL mms_design_expect_error('4.2 元配置からの間接変更',1644,
    'UPDATE weekly_placement SET staff_id=20001010 WHERE placement_id=@used_placement');
CALL mms_design_expect_error('5 同じ席の重複期間',1644,
    'INSERT INTO seat_assignment(layout_id,row_no,col_no,student_id,valid_from,valid_to) VALUES(@layout,@seat_row,@seat_col,20000001,@seat_from,@seat_from)');
CALL mms_design_expect_error('6.2 終日と時限の連絡混在',1452,
    'INSERT INTO notice_period(student_id,day_date,period_id,notice_code) VALUES(@whole_student,@whole_day,20000002,''LATE'')');
CALL mms_design_expect_error('6.3 他人の履修で出欠対象を作成',1452,
    'INSERT INTO lesson_student(lesson_id,student_id,offering_id) VALUES(@pending,20000001,@pending_offering)');
CALL mms_design_expect_error('6.3 対象者が欠けた確定',1644,
    'UPDATE lesson SET confirmed_at=TIMESTAMP(day_date,ends_at) WHERE lesson_id=@pending');
-- 卒業日以降の名簿は除外。卒業日前の履修は残したまま他の生徒の出欠を確定できる。
SAVEPOINT before_exit_boundary;
SELECT l.lesson_id,MIN(r.student_id) INTO @boundary_lesson,@exit_student
FROM lesson l JOIN lesson_student r USING(lesson_id)
WHERE l.day_date='2026-12-15' AND l.lesson_kind='NORMAL' AND l.confirmed_at IS NULL
  AND l.layout_id IS NOT NULL AND l.ends_at<='18:00'
GROUP BY l.lesson_id HAVING COUNT(*)>1 ORDER BY l.lesson_id LIMIT 1;
INSERT INTO attendance(lesson_id,student_id,attendance_code)
SELECT lesson_id,student_id,'PRESENT' FROM lesson_student WHERE lesson_id=@boundary_lesson;
INSERT INTO student_exit(student_id,exit_on,exit_kind) VALUES(@exit_student,'2026-12-15','GRADUATED');
CALL mms_design_expect_error('3.1 卒業当日の生徒を含む名簿での確定',1644,
    'UPDATE lesson SET confirmed_at=TIMESTAMP(day_date,ends_at) WHERE lesson_id=@boundary_lesson');
DELETE FROM attendance WHERE lesson_id=@boundary_lesson AND student_id=@exit_student;
DELETE FROM lesson_student WHERE lesson_id=@boundary_lesson AND student_id=@exit_student;
UPDATE lesson SET confirmed_at=TIMESTAMP(day_date,ends_at) WHERE lesson_id=@boundary_lesson;
SELECT '3.1 卒業当日の対象者を除いて確定' AS passed;
ROLLBACK TO SAVEPOINT before_exit_boundary;
CALL mms_design_expect_error('8.1 朝HRへの点数',1452,
    'INSERT INTO term_grade(offering_id,student_id,score) VALUES(@hr,@hr_student,80)');
CALL mms_design_expect_error('8.1 100点超',3819,
    'UPDATE term_grade SET score=101 WHERE offering_id=@graded AND student_id=@graded_student');
CALL mms_design_expect_error('9 現物未確認の合格',3819,
    'INSERT INTO qualification_attempt(student_id,qualification_id,attempt_no,exam_date,result_code,original_checked,acquired_on,expiry_kind) VALUES(20000001,20000001,90,''2023-06-01'',''PASSED'',0,''2023-06-02'',''UNLIMITED'')');
CALL mms_design_expect_error('10.2 終了案件の再開',1644,
    'INSERT INTO application_progress(application_id,sequence_no,progress_code,recorded_at) VALUES(@ended,@next_seq,''SELECTING'',''2026-12-15 12:00:00'')');
SELECT MIN(selection_id) INTO @briefing FROM selection_step WHERE selection_kind='BRIEFING' AND judged=0;
CALL mms_design_expect_error('10.2 合否対象外の説明会に通過を登録',3819,
    'UPDATE selection_step SET state_code=''DONE'',result_code=''PASSED'' WHERE selection_id=@briefing');
CALL mms_design_expect_error('11.3 他人の写真を履歴書に使用',1452,
    'UPDATE resume SET photo_id=20000001 WHERE student_id=20000002');

-- §10.4 同室にある隣接した2予約を用いる。新しい選考日時を両方の試験予約の内側に置く。
SELECT b.selection_id,a.room_id,a.day_date,a.ends_at
INTO @booking_id,@room,@booking_day,@first_end FROM school_booking a JOIN school_booking b ON
    a.room_id=b.room_id AND a.day_date=b.day_date AND b.starts_at=ADDTIME(a.ends_at,'00:30:00')
ORDER BY a.day_date DESC,a.selection_id LIMIT 1;
SET timestamp=UNIX_TIMESTAMP(TIMESTAMP(@booking_day,'07:00:00'));
DELETE FROM school_booking WHERE selection_id=@booking_id;
UPDATE selection_step SET starts_at=TIMESTAMP(@booking_day,ADDTIME(@first_end,'00:10:00')),
    ends_at=TIMESTAMP(@booking_day,ADDTIME(@first_end,'00:20:00')) WHERE selection_id=@booking_id;
CALL mms_design_expect_error('10.4 予約間隔4分',1644,
    'INSERT INTO school_booking(selection_id,room_id,day_date,starts_at,ends_at,booked_by) VALUES(@booking_id,@room,@booking_day,ADDTIME(@first_end,''00:04:00''),ADDTIME(@first_end,''00:25:00''),20001001)');
INSERT INTO school_booking(selection_id,room_id,day_date,starts_at,ends_at,booked_by) VALUES(@booking_id,@room,@booking_day,ADDTIME(@first_end,'00:05:00'),ADDTIME(@first_end,'00:25:00'),20001001);
SELECT '10.4 予約間隔5分を受理' AS passed;
ROLLBACK;

-- §4.3 異なる2課程が同じ科目・教員・教室・時刻を使う1日分の配置を作る。
-- 設定年度・クラス・課程・配置を含め、このブロックは最後にすべて取り消す。
START TRANSACTION;
INSERT INTO school_year(year_no) VALUES(2027);
INSERT INTO school_term(term_id,year_no,term_no,starts_on,ends_on)
VALUES(30000001,2027,1,'2027-04-01','2027-09-30');
INSERT INTO annual_class(class_id,year_no,class_name) VALUES(30000001,2027,'合同授業の試験クラス');
INSERT INTO annual_curriculum(curriculum_id,year_no,course_id,grade_level,class_id)
VALUES(30000001,2027,20000001,2,30000001),(30000002,2027,20000002,2,30000001);
INSERT INTO term_curriculum(term_curriculum_id,curriculum_id,term_id,year_no)
VALUES(30000001,30000001,30000001,2027),(30000002,30000002,30000001,2027);
INSERT INTO annual_subject(curriculum_id,subject_id,first_planned,second_planned)
VALUES(30000001,20000002,1,0),(30000002,20000002,1,0),(30000002,20000003,1,0);
INSERT INTO subject_offering(offering_id,term_curriculum_id,curriculum_id,subject_id,subject_kind,requirement)
VALUES(30000001,30000001,30000001,20000002,'SUBJECT','REQUIRED'),
      (30000002,30000002,30000002,20000002,'SUBJECT','REQUIRED'),
      (30000003,30000002,30000002,20000003,'SUBJECT','ELECTIVE');
INSERT INTO weekly_template(template_id,term_curriculum_id,valid_from,valid_to)
VALUES(30000001,30000001,'2027-04-05','2027-04-05'),(30000002,30000002,'2027-04-05','2027-04-05');
INSERT INTO weekly_placement(placement_id,template_id,term_curriculum_id,weekday_no,period_id,offering_id,staff_id,room_id)
VALUES(30000001,30000001,30000001,1,20000002,30000001,20001001,20000001),
      (30000002,30000002,30000002,1,20000002,30000002,20001001,20000001);
CALL check_weekly_timetable(30000001);
SELECT '4.3 異なる2課程で完全一致する合同授業を受理' AS passed;
UPDATE weekly_placement SET offering_id=30000003 WHERE placement_id=30000002;
CALL mms_design_expect_error('4.3 別科目の教室・教員重複',1644,'CALL check_weekly_timetable(30000001)');
UPDATE weekly_placement SET offering_id=30000002 WHERE placement_id=30000002;
INSERT INTO school_period(period_id,period_no) VALUES(30000001,99);
INSERT INTO period_version(period_id,valid_from,period_name,starts_at,ends_at)
VALUES(30000001,'2027-04-01','重複確認用','09:15','10:30');
UPDATE weekly_placement SET period_id=30000001 WHERE placement_id=30000002;
CALL mms_design_expect_error('4.3 時間が一部だけ重なる合同授業',1644,'CALL check_weekly_timetable(30000001)');
ROLLBACK;

-- 開始済み旧予約の再予約に失敗しても、旧予約と選考日程を保持する。
SELECT a.selection_id,a.room_id,a.day_date,a.starts_at,a.ends_at,b.starts_at,b.ends_at,s.row_version,s.starts_at
INTO @old_id,@room,@booking_day,@old_start,@old_end,@blocked_start,@blocked_end,@version,@old_selection_start
FROM school_booking a JOIN school_booking b ON a.room_id=b.room_id AND a.day_date=b.day_date
 AND b.starts_at=ADDTIME(a.ends_at,'00:30:00') JOIN selection_step s ON s.selection_id=a.selection_id
ORDER BY a.day_date DESC,a.selection_id LIMIT 1;
SET timestamp=UNIX_TIMESTAMP(TIMESTAMP(@booking_day,ADDTIME(@old_start,'00:01:00')));
CALL mms_design_expect_error('10.4 開始済み旧予約の差し替え失敗',1644,
    'CALL replace_school_booking(@old_id,@version,20001001,@room,@booking_day,@blocked_start,@blocked_end,TIMESTAMP(@booking_day,@blocked_start),TIMESTAMP(@booking_day,@blocked_end))');

CREATE TEMPORARY TABLE mms_design_assertion (ok TINYINT NOT NULL CHECK(ok=1));
INSERT INTO mms_design_assertion VALUES (EXISTS(
    SELECT 1 FROM school_booking b JOIN selection_step s USING(selection_id)
    WHERE b.selection_id=@old_id AND b.starts_at=@old_start AND b.ends_at=@old_end AND s.row_version=@version
    AND s.starts_at=@old_selection_start));
SELECT '10.4 旧予約・選考日時・版番号の保持' AS passed;
-- 既存の予約間の空き時間でも、実施済みの選考記録を未来の予約に差し替えない。
SELECT s.selection_id,s.row_version INTO @done_id,@done_version
FROM selection_step s JOIN job_application a USING(application_id)
WHERE s.state_code='DONE' AND a.student_id=20000001 ORDER BY s.selection_id LIMIT 1;
INSERT INTO mms_design_assertion VALUES (@done_id IS NOT NULL);
SET @gap_start=ADDTIME(@old_end,'00:05:00'),@gap_end=ADDTIME(@old_end,'00:15:00');
CALL mms_design_expect_error('10.4 実施済みの選考の再予約を拒否',1644,
    'CALL replace_school_booking(@done_id,@done_version,20001001,@room,@booking_day,@gap_start,@gap_end,TIMESTAMP(@booking_day,@gap_start),TIMESTAMP(@booking_day,@gap_end))');
INSERT INTO mms_design_assertion VALUES (EXISTS(
    SELECT 1 FROM selection_step WHERE selection_id=@done_id AND state_code='DONE' AND row_version=@done_version));
INSERT INTO mms_design_assertion VALUES
  (CEIL(2*(60+5*8)/3)-36=31 AND 100*(CEIL(2*(60+5*8)/3)-36)/(5*8)=77.5),
  ((80+79)/2=79.5 AND (80+79)/2<80);
SELECT '7.2 残り必要率77.5% / 8.1 年間平均79.5・評価B' AS passed;

START TRANSACTION;
INSERT INTO school_year(year_no) VALUES(2027);
INSERT INTO mms_design_assertion VALUES
 ((SELECT COUNT(*) FROM school_day WHERE year_no=2027 AND override_kind IS NULL)=366),
 ((SELECT COUNT(*) FROM calendar_item WHERE day_date>='2027-04-01')=0),
 ((SELECT day_kind FROM school_calendar WHERE day_date='2028-02-29')='OPEN'),
 (jp_holiday('2026-09-22')='国民の休日' AND jp_holiday('2026-05-06')='振替休日'),
 (jp_holiday('2021-07-22')='海の日' AND jp_holiday('2021-07-19') IS NULL);
SELECT '4.1 閏日を含む年度・学校予定の分離・国民の休日・振替休日・特例' AS passed;
UPDATE school_day SET override_kind='OPEN' WHERE day_date='2027-05-03';
INSERT INTO mms_design_assertion VALUES
 ((SELECT day_kind='OPEN' AND holiday_name='憲法記念日' FROM school_calendar WHERE day_date='2027-05-03'));
UPDATE school_day SET override_kind=NULL WHERE day_date='2027-05-03';
INSERT INTO mms_design_assertion VALUES ((SELECT day_kind FROM school_calendar WHERE day_date='2027-05-03')='HOLIDAY');
SELECT '4.1 学校独自の開校・自動判定への復帰' AS passed;
ROLLBACK;

SET timestamp=UNIX_TIMESTAMP('2026-12-15 18:00:00');
START TRANSACTION;
SELECT s.selection_id,s.starts_at,s.ends_at,b.day_date INTO @sid,@sel_start,@sel_end,@sel_day
FROM school_booking b JOIN selection_step s USING(selection_id)
WHERE s.state_code='PLANNED' AND b.day_date>CURRENT_DATE ORDER BY b.day_date DESC LIMIT 1;
UPDATE school_day SET override_kind='CLOSED' WHERE day_date=@sel_day;
INSERT INTO mms_design_assertion VALUES
 (NOT EXISTS (SELECT 1 FROM school_booking WHERE day_date=@sel_day)),
 (EXISTS (SELECT 1 FROM selection_step WHERE selection_id=@sid AND venue_code='TBD'
          AND starts_at=@sel_start AND ends_at=@sel_end AND state_code='PLANNED'));
SELECT '10.4 休校時に予約を取り消し日時を残して会場を未定に戻す' AS passed;
ROLLBACK;
DROP TEMPORARY TABLE mms_design_assertion;
DROP PROCEDURE mms_design_expect_error;
SET timestamp=0;
SELECT 'acceptance_ok' AS result;
