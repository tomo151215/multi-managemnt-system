-- MySQL 8.0 / InnoDB。全テーブルの作成後に1回だけ適用する。
-- 期間の両端は含む。授業・予約の時間帯は [開始, 終了) として比較する。
-- 共有する親行を先にロックし、競合照会はロッキングリードで最新の確定内容を読む。
SET NAMES utf8mb4;
SET time_zone = '+09:00';
DELIMITER $$

CREATE PROCEDURE check_school_term(
IN p_id BIGINT UNSIGNED, IN p_year SMALLINT UNSIGNED, IN p_no TINYINT UNSIGNED,
IN p_start DATE, IN p_end DATE
)
BEGIN
    DECLARE v_lock INT;
    SELECT year_no INTO v_lock FROM school_year WHERE year_no=p_year FOR UPDATE;
    IF EXISTS (SELECT 1 FROM school_term WHERE year_no=p_year AND term_id<>p_id AND
        ((term_no<p_no AND ends_on>=p_start) OR (term_no>p_no AND starts_on<=p_end)) FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='学期の期間・前後期の順序が矛盾します';
    END IF;
END$$

CREATE TRIGGER tr_school_term_bi BEFORE INSERT ON school_term
FOR EACH ROW
BEGIN
    CALL check_school_term(0,NEW.year_no,NEW.term_no,NEW.starts_on,NEW.ends_on);
END$$

CREATE TRIGGER tr_school_term_bu BEFORE UPDATE ON school_term
FOR EACH ROW
BEGIN
    CALL check_school_term(OLD.term_id,NEW.year_no,NEW.term_no,NEW.starts_on,NEW.ends_on);
    IF (NEW.starts_on<>OLD.starts_on OR NEW.ends_on<>OLD.ends_on OR NEW.term_no<>OLD.term_no) AND
       EXISTS (SELECT 1 FROM term_curriculum tc JOIN weekly_template t USING(term_curriculum_id)
               WHERE tc.term_id=OLD.term_id AND (t.valid_from<NEW.starts_on OR t.valid_to>NEW.ends_on OR NEW.term_no<>OLD.term_no) FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='設定済みの時間割版を学期外に変更できません';
    END IF;
END$$

CREATE PROCEDURE check_template_period(
IN p_id BIGINT UNSIGNED, IN p_tc BIGINT UNSIGNED, IN p_from DATE, IN p_to DATE
)
BEGIN
    DECLARE v_from DATE;
    DECLARE v_to DATE;
    SELECT t.starts_on,t.ends_on INTO v_from,v_to FROM term_curriculum tc
    JOIN school_term t USING(term_id) WHERE tc.term_curriculum_id=p_tc FOR UPDATE;
    IF p_from<v_from OR p_to>v_to OR EXISTS (SELECT 1 FROM weekly_template
        WHERE term_curriculum_id=p_tc AND template_id<>p_id AND valid_from<=p_to AND p_from<=valid_to FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='週時間割の適用期間が学期外または重複です';
    END IF;
END$$

CREATE TRIGGER tr_weekly_template_bi BEFORE INSERT ON weekly_template
FOR EACH ROW
BEGIN
    CALL check_template_period(0,NEW.term_curriculum_id,NEW.valid_from,NEW.valid_to);
END$$

CREATE TRIGGER tr_weekly_template_bu BEFORE UPDATE ON weekly_template
FOR EACH ROW
BEGIN
    CALL check_template_period(OLD.template_id,NEW.term_curriculum_id,NEW.valid_from,NEW.valid_to);
    IF (OLD.valid_from<>NEW.valid_from OR OLD.valid_to<>NEW.valid_to OR OLD.term_curriculum_id<>NEW.term_curriculum_id)
       AND EXISTS (SELECT 1 FROM weekly_placement p JOIN lesson l ON l.placement_id=p.placement_id
                   WHERE p.template_id=OLD.template_id AND (l.day_date<NEW.valid_from OR l.day_date>NEW.valid_to) FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='生成済みの授業が時間割版の範囲外になります';
    END IF;
END$$

CREATE TRIGGER tr_forecast_week_bi BEFORE INSERT ON forecast_week
FOR EACH ROW
BEGIN
    IF NOT EXISTS (SELECT 1 FROM weekly_template WHERE template_id=NEW.template_id AND
       valid_from<=NEW.week_start AND DATE_ADD(NEW.week_start,INTERVAL 6 DAY)<=valid_to FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='予測週は時間割版内の完全な週を指定してください';
    END IF;
END$$

CREATE TRIGGER tr_homeroom_assignment_bi BEFORE INSERT ON homeroom_assignment
FOR EACH ROW
BEGIN
    IF NOT EXISTS (SELECT 1 FROM annual_class WHERE class_id=NEW.class_id
        AND year_no=YEAR(DATE_SUB(NEW.starts_on,INTERVAL 3 MONTH)) FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='担任交代日は当該クラスの年度内に指定してください';
    END IF;
END$$

CREATE TRIGGER tr_seat_position_bi BEFORE INSERT ON seat_position
FOR EACH ROW
BEGIN
    IF NOT EXISTS (SELECT 1 FROM seat_layout WHERE layout_id=NEW.layout_id AND
        NEW.row_no<=row_count AND NEW.col_no<=col_count FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='座席の行または列が座席表の範囲外です';
    END IF;
END$$

CREATE TRIGGER tr_forecast_week_bu BEFORE UPDATE ON forecast_week
FOR EACH ROW
BEGIN
    IF NOT EXISTS (SELECT 1 FROM weekly_template WHERE template_id=NEW.template_id AND
       valid_from<=NEW.week_start AND DATE_ADD(NEW.week_start,INTERVAL 6 DAY)<=valid_to FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='予測週は時間割版内の完全な週を指定してください';
    END IF;
END$$

CREATE TRIGGER tr_homeroom_assignment_bu BEFORE UPDATE ON homeroom_assignment
FOR EACH ROW
BEGIN
    IF NOT EXISTS (SELECT 1 FROM annual_class WHERE class_id=NEW.class_id
        AND year_no=YEAR(DATE_SUB(NEW.starts_on,INTERVAL 3 MONTH)) FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='担任交代日は当該クラスの年度内に指定してください';
    END IF;
END$$

CREATE TRIGGER tr_seat_position_bu BEFORE UPDATE ON seat_position
FOR EACH ROW
BEGIN
    IF NOT EXISTS (SELECT 1 FROM seat_layout WHERE layout_id=NEW.layout_id AND
        NEW.row_no<=row_count AND NEW.col_no<=col_count FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='座席の行または列が座席表の範囲外です';
    END IF;
END$$

CREATE PROCEDURE check_seat_assignment(
IN p_id BIGINT UNSIGNED, IN p_layout BIGINT UNSIGNED, IN p_row INT, IN p_col INT,
IN p_student BIGINT UNSIGNED, IN p_from DATE, IN p_to DATE
)
BEGIN
    DECLARE v_from DATE;
    SELECT valid_from INTO v_from FROM seat_layout WHERE layout_id=p_layout FOR UPDATE;
    IF p_from<v_from OR EXISTS (SELECT 1 FROM seat_assignment
        WHERE layout_id=p_layout AND assignment_id<>p_id
          AND ((row_no=p_row AND col_no=p_col) OR student_id=p_student)
          AND valid_from<=COALESCE(p_to,'9999-12-31') AND p_from<=COALESCE(valid_to,'9999-12-31') FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='同じ席または生徒の座席割当期間が不正です';
    END IF;
END$$

CREATE TRIGGER tr_seat_assignment_bi BEFORE INSERT ON seat_assignment
FOR EACH ROW
BEGIN
    CALL check_seat_assignment(0,NEW.layout_id,NEW.row_no,NEW.col_no,NEW.student_id,NEW.valid_from,NEW.valid_to);
END$$

CREATE TRIGGER tr_seat_assignment_bu BEFORE UPDATE ON seat_assignment
FOR EACH ROW
BEGIN
    CALL check_seat_assignment(OLD.assignment_id,NEW.layout_id,NEW.row_no,NEW.col_no,NEW.student_id,NEW.valid_from,NEW.valid_to);
END$$

CREATE PROCEDURE check_enrollment_deadline(
IN p_offering BIGINT UNSIGNED
)
BEGIN
    DECLARE v_start DATE;
    DECLARE v_kind VARCHAR(24);
    SELECT t.starts_on,o.requirement INTO v_start,v_kind FROM subject_offering o
    JOIN term_curriculum tc USING(term_curriculum_id) JOIN school_term t USING(term_id)
    WHERE o.offering_id=p_offering FOR SHARE;
    IF v_kind='ELECTIVE' AND CURRENT_DATE>=v_start THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='選択履修の登録・変更・取消は学期開始前に限ります';
    END IF;
END$$

CREATE TRIGGER tr_enrollment_bi BEFORE INSERT ON enrollment
FOR EACH ROW
BEGIN
    CALL check_enrollment_deadline(NEW.offering_id);
END$$

CREATE TRIGGER tr_enrollment_bu BEFORE UPDATE ON enrollment
FOR EACH ROW
BEGIN
    CALL check_enrollment_deadline(OLD.offering_id);
    CALL check_enrollment_deadline(NEW.offering_id);
END$$

CREATE TRIGGER tr_enrollment_bd BEFORE DELETE ON enrollment
FOR EACH ROW
BEGIN
    -- 卒業・退学後の承認済み個人記録削除は、関連する個人実績を先に整理する。
    IF NOT EXISTS (SELECT 1 FROM student_exit WHERE student_id=OLD.student_id AND exit_on<=CURRENT_DATE FOR SHARE) THEN
        CALL check_enrollment_deadline(OLD.offering_id);
    END IF;
END$$

CREATE PROCEDURE check_offering_plan(
IN p_curr BIGINT UNSIGNED, IN p_tc BIGINT UNSIGNED, IN p_subject BIGINT UNSIGNED
)
BEGIN
    IF NOT EXISTS (SELECT 1 FROM annual_subject a JOIN term_curriculum tc ON tc.curriculum_id=a.curriculum_id
        JOIN school_term t USING(term_id) WHERE tc.term_curriculum_id=p_tc AND a.curriculum_id=p_curr
        AND a.subject_id=p_subject AND IF(t.term_no=1,a.first_planned,a.second_planned)=1 FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='年度計画で当該学期の開講を設定してください';
    END IF;
END$$

CREATE TRIGGER tr_subject_offering_bi BEFORE INSERT ON subject_offering
FOR EACH ROW
BEGIN
    CALL check_offering_plan(NEW.curriculum_id,NEW.term_curriculum_id,NEW.subject_id);
END$$

CREATE TRIGGER tr_subject_offering_bu BEFORE UPDATE ON subject_offering
FOR EACH ROW
BEGIN
    CALL check_offering_plan(NEW.curriculum_id,NEW.term_curriculum_id,NEW.subject_id);
    IF OLD.requirement<>NEW.requirement AND EXISTS (SELECT 1 FROM enrollment WHERE offering_id=OLD.offering_id FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='履修登録済みの必選区分を変更できません';
    END IF;
END$$

CREATE TRIGGER tr_annual_subject_bu BEFORE UPDATE ON annual_subject
FOR EACH ROW
BEGIN
    IF BINARY NEW.subject_name<>BINARY OLD.subject_name THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '年度の科目名は過年度帳票のため保持します';
    END IF;
    IF EXISTS (SELECT 1 FROM subject_offering o JOIN term_curriculum tc USING(term_curriculum_id)
        JOIN school_term t USING(term_id) WHERE o.curriculum_id=OLD.curriculum_id AND o.subject_id=OLD.subject_id
        AND COALESCE(IF(t.term_no=1,NEW.first_planned,NEW.second_planned),0)<>1 FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='開講済み学期と年度計画が矛盾します';
    END IF;
END$$

CREATE TRIGGER tr_qualification_attempt_bi BEFORE INSERT ON qualification_attempt
FOR EACH ROW
BEGIN
    IF NEW.exam_date>CURRENT_DATE OR NEW.acquired_on>CURRENT_DATE THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '受験前・取得前の実績は保存できません';
    END IF;
END$$

CREATE TRIGGER tr_qualification_attempt_bu BEFORE UPDATE ON qualification_attempt
FOR EACH ROW
BEGIN
    IF NEW.exam_date>CURRENT_DATE OR NEW.acquired_on>CURRENT_DATE THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '受験前・取得前の実績は保存できません';
    END IF;
END$$

CREATE PROCEDURE check_career_membership(
IN p_student BIGINT UNSIGNED, IN p_date DATE
)
BEGIN
    IF EXISTS (SELECT 1 FROM student_membership m JOIN school_term t USING(term_id)
        WHERE m.student_id=p_student AND m.status_code='LEAVE' AND p_date BETWEEN t.starts_on AND t.ends_on FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='休学期間に新規の就職活動を登録できません';
    END IF;
END$$

CREATE TRIGGER tr_job_application_bi BEFORE INSERT ON job_application
FOR EACH ROW
BEGIN
    CALL check_career_membership(NEW.student_id,NEW.opened_on);
END$$

CREATE TRIGGER tr_job_application_bu BEFORE UPDATE ON job_application
FOR EACH ROW
BEGIN
    IF NEW.student_id<>OLD.student_id OR NEW.company_id<>OLD.company_id OR NEW.opened_on<>OLD.opened_on OR NEW.request_token<>OLD.request_token THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '応募の所有者・企業・作成事実は変更できません';
    END IF;
END$$

CREATE PROCEDURE check_selection_activity(
IN p_app BIGINT UNSIGNED, IN p_date DATE
)
BEGIN
    DECLARE v_student BIGINT UNSIGNED;
    DECLARE v_code VARCHAR(24) DEFAULT NULL;
    SELECT student_id INTO v_student FROM job_application WHERE application_id=p_app FOR UPDATE;
    SELECT progress_code INTO v_code FROM application_progress WHERE application_id=p_app ORDER BY sequence_no DESC LIMIT 1 FOR SHARE;
    IF v_code IN ('REJECTED','WITHDRAWN','CANCELLED') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='終了案件に新たな選考を追加できません';
    END IF;
    CALL check_career_membership(v_student,p_date);
END$$

CREATE TRIGGER tr_selection_step_bi BEFORE INSERT ON selection_step
FOR EACH ROW
BEGIN
    CALL check_selection_activity(NEW.application_id,COALESCE(DATE(NEW.starts_at),CURRENT_DATE));
END$$

CREATE TRIGGER tr_selection_step_bu BEFORE UPDATE ON selection_step
FOR EACH ROW
BEGIN
    IF OLD.application_id<>NEW.application_id THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='選考を別の応募案件に付け替えられません';
    END IF;
    IF OLD.state_code='PLANNED' AND NEW.state_code='DONE' THEN
        CALL check_selection_activity(NEW.application_id,COALESCE(DATE(NEW.starts_at),CURRENT_DATE));
    END IF;
    IF EXISTS (SELECT 1 FROM school_booking b WHERE b.selection_id=OLD.selection_id AND (
       NEW.venue_code<>'SCHOOL' OR NEW.starts_at IS NULL OR NEW.ends_at IS NULL OR
       NEW.starts_at<TIMESTAMP(b.day_date,b.starts_at) OR NEW.ends_at>TIMESTAMP(b.day_date,b.ends_at)) FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='既存予約を含めて選考日程・会場を変更してください';
    END IF;
END$$

CREATE TRIGGER tr_application_progress_bi BEFORE INSERT ON application_progress
FOR EACH ROW
BEGIN
    DECLARE v_seq INT UNSIGNED DEFAULT 0;
    DECLARE v_code VARCHAR(24) DEFAULT NULL;
    DECLARE v_student BIGINT UNSIGNED;
    DECLARE v_last DATETIME(6);
    DECLARE v_opened DATE;
    SELECT student_id,opened_on INTO v_student,v_opened FROM job_application WHERE application_id=NEW.application_id FOR UPDATE;
    SELECT sequence_no,progress_code,recorded_at INTO v_seq,v_code,v_last FROM application_progress
    WHERE application_id=NEW.application_id ORDER BY sequence_no DESC LIMIT 1 FOR SHARE;
    CALL check_career_membership(v_student,DATE(NEW.recorded_at));
    IF NEW.selection_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM selection_step WHERE selection_id=NEW.selection_id
        AND application_id=NEW.application_id AND state_code='DONE' FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='進捗履歴の根拠選考には実施済みの選考を指定してください';
    END IF;
    IF NEW.sequence_no<>v_seq+1 OR DATE(NEW.recorded_at)<v_opened OR NEW.recorded_at<v_last OR
       (v_seq=0 AND NEW.progress_code<>'APPLIED') OR
       (v_seq>0 AND (NEW.progress_code='APPLIED' OR NEW.progress_code=v_code OR v_code IN ('REJECTED','WITHDRAWN','CANCELLED'))) OR
       (v_code='OFFER' AND NEW.progress_code NOT IN ('WITHDRAWN','CANCELLED')) OR
       (v_code='INFORMAL_OFFER' AND NEW.progress_code NOT IN ('OFFER','WITHDRAWN','CANCELLED')) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='応募進捗の記録順または状態遷移が不正です';
    END IF;
    IF NEW.progress_code='REJECTED' AND (NEW.selection_id IS NULL OR NOT EXISTS
       (SELECT 1 FROM selection_step WHERE selection_id=NEW.selection_id AND application_id=NEW.application_id
        AND state_code='DONE' AND result_code='FAILED' FOR SHARE)) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='不合格終了の根拠となる選考結果を指定してください';
    END IF;
END$$

CREATE TRIGGER tr_application_progress_ai AFTER INSERT ON application_progress
FOR EACH ROW
BEGIN
    IF NEW.progress_code IN ('REJECTED','WITHDRAWN','CANCELLED') THEN
        DELETE FROM selection_step WHERE application_id=NEW.application_id AND state_code='PLANNED';
    END IF;
END$$

CREATE TRIGGER tr_application_progress_bu BEFORE UPDATE ON application_progress
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '進捗履歴は業務操作に応じて追記してください';
END$$

CREATE PROCEDURE check_placement_scope(
IN p_layout BIGINT UNSIGNED, IN p_tc BIGINT UNSIGNED, IN p_offering BIGINT UNSIGNED
)
BEGIN
    IF p_layout IS NOT NULL AND NOT EXISTS (SELECT 1 FROM seat_layout l JOIN seat_plan p USING(plan_id)
        JOIN term_curriculum t ON t.term_curriculum_id=p_tc JOIN annual_curriculum c ON c.curriculum_id=t.curriculum_id
        JOIN subject_offering o ON o.offering_id=p_offering
        WHERE l.layout_id=p_layout AND p.class_id=c.class_id
          AND (p.curriculum_id IS NULL OR p.curriculum_id=c.curriculum_id)
          AND (p.offering_id IS NULL OR p.offering_id=p_offering)
          AND (o.subject_kind<>'HR' OR (p.curriculum_id IS NULL AND p.offering_id IS NULL)) FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='適用座席表の対象クラス・課程・科目が一致しません';
    END IF;
END$$

CREATE TRIGGER tr_weekly_placement_bi BEFORE INSERT ON weekly_placement
FOR EACH ROW
BEGIN
    IF EXISTS (SELECT 1 FROM weekly_placement p JOIN lesson l ON l.placement_id=p.placement_id
       WHERE p.template_id=NEW.template_id AND l.confirmed_at IS NOT NULL FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='確定授業がある週時間割は将来の版に配置を登録してください';
    END IF;
    CALL check_placement_scope(NEW.layout_id,NEW.term_curriculum_id,NEW.offering_id);
END$$

CREATE TRIGGER tr_weekly_placement_bu BEFORE UPDATE ON weekly_placement
FOR EACH ROW
BEGIN
    IF EXISTS (SELECT 1 FROM lesson WHERE placement_id=OLD.placement_id FOR SHARE) OR
       EXISTS (SELECT 1 FROM day_change c JOIN lesson l USING(change_id) WHERE c.original_placement_id=OLD.placement_id FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='生成済みの配置は未確定枠を整理するか将来版で変更してください';
    END IF;
    IF EXISTS (SELECT 1 FROM weekly_placement p JOIN lesson l ON l.placement_id=p.placement_id
       WHERE p.template_id=NEW.template_id AND l.confirmed_at IS NOT NULL FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='確定授業がある週時間割は将来の版に配置を登録してください';
    END IF;
    CALL check_placement_scope(NEW.layout_id,NEW.term_curriculum_id,NEW.offering_id);
END$$

CREATE PROCEDURE check_day_change(
IN p_day DATE, IN p_tc BIGINT UNSIGNED, IN p_period BIGINT UNSIGNED,
IN p_original BIGINT UNSIGNED, IN p_action VARCHAR(24)
)
BEGIN
    DECLARE v_day VARCHAR(24);
    SELECT day_kind INTO v_day FROM school_day WHERE day_date=p_day FOR UPDATE;
    IF v_day<>'OPEN' OR NOT EXISTS (SELECT 1 FROM term_curriculum tc JOIN school_term t USING(term_id)
        WHERE tc.term_curriculum_id=p_tc AND p_day BETWEEN t.starts_on AND t.ends_on FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='開校日かつ同じ学期の日を指定してください';
    END IF;
    IF p_original IS NOT NULL AND NOT EXISTS (SELECT 1 FROM weekly_placement p JOIN weekly_template t USING(template_id)
        WHERE p.placement_id=p_original AND t.term_curriculum_id=p_tc AND p.weekday_no=WEEKDAY(p_day)+1
        AND p_day BETWEEN t.valid_from AND t.valid_to AND p.period_id=p_period FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='変更元は当日・対象時限に有効な配置を指定してください';
    END IF;
    IF p_action='ADD' AND EXISTS (SELECT 1 FROM weekly_template t JOIN weekly_placement p USING(template_id)
        WHERE t.term_curriculum_id=p_tc AND p_day BETWEEN t.valid_from AND t.valid_to
          AND p.weekday_no=WEEKDAY(p_day)+1 AND p.period_id=p_period FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='日別追加は元時間割の空欄時限に限ります';
    END IF;
    IF p_original IS NOT NULL AND EXISTS (SELECT 1 FROM lesson l WHERE l.day_date=p_day AND l.placement_id=p_original
       AND (l.confirmed_at IS NOT NULL OR EXISTS (SELECT 1 FROM attendance a WHERE a.lesson_id=l.lesson_id)) FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='確定出欠のある授業は変更できません';
    END IF;
END$$

CREATE TRIGGER tr_day_change_bi BEFORE INSERT ON day_change
FOR EACH ROW
BEGIN
    CALL check_day_change(NEW.day_date,NEW.term_curriculum_id,NEW.period_id,NEW.original_placement_id,NEW.action_code);
END$$

CREATE TRIGGER tr_day_change_bu BEFORE UPDATE ON day_change
FOR EACH ROW
BEGIN
    IF EXISTS (SELECT 1 FROM lesson WHERE change_id=OLD.change_id FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='変更前に未確定の生成済み授業を整理してください';
    END IF;
    CALL check_day_change(NEW.day_date,NEW.term_curriculum_id,NEW.period_id,NEW.original_placement_id,NEW.action_code);
END$$

CREATE TRIGGER tr_lesson_bi BEFORE INSERT ON lesson
FOR EACH ROW
BEGIN
    DECLARE v_day VARCHAR(24);
    DECLARE v_weekday INT;
    DECLARE v_period BIGINT UNSIGNED;
    DECLARE v_layout BIGINT UNSIGNED;
    DECLARE v_from DATE;
    DECLARE v_to DATE;
    DECLARE v_subject BIGINT UNSIGNED;
    DECLARE v_subject_kind VARCHAR(24);
    DECLARE v_kind VARCHAR(24) DEFAULT 'NORMAL';
    DECLARE v_event BIGINT UNSIGNED DEFAULT NULL;
    DECLARE v_start TIME;
    DECLARE v_end TIME;
    DECLARE v_period_name VARCHAR(80);
    DECLARE v_subject_name VARCHAR(150);
    DECLARE v_staff_name VARCHAR(201);
    DECLARE v_room_name VARCHAR(120);
    DECLARE v_event_name VARCHAR(180) DEFAULT NULL;
    SELECT day_kind INTO v_day FROM school_day WHERE day_date=NEW.day_date FOR UPDATE;
    SELECT p.weekday_no,p.period_id,p.layout_id,t.valid_from,t.valid_to,o.subject_id,o.subject_kind,
           s.subject_name,CONCAT(st.family_name,' ',st.given_name),r.room_name
    INTO v_weekday,v_period,v_layout,v_from,v_to,v_subject,v_subject_kind,v_subject_name,v_staff_name,v_room_name
    FROM weekly_placement p JOIN weekly_template t USING(template_id) JOIN subject_offering o USING(offering_id)
    JOIN subject s USING(subject_id) JOIN staff st ON st.staff_id=p.staff_id JOIN room r ON r.room_id=p.room_id
    WHERE p.placement_id=NEW.placement_id FOR SHARE;
    IF v_day<>'OPEN' OR NEW.confirmed_at IS NOT NULL OR NOT(NEW.layout_id <=> v_layout) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='開校日・採用配置の座席表・未確定状態を確認してください';
    END IF;
    IF NEW.change_id IS NULL THEN
        IF NEW.day_date NOT BETWEEN v_from AND v_to OR v_weekday<>WEEKDAY(NEW.day_date)+1 OR NEW.period_id<>v_period OR
           EXISTS (SELECT 1 FROM day_change WHERE day_date=NEW.day_date AND original_placement_id=NEW.placement_id FOR SHARE) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='当日の有効な元配置または日別変更を指定してください';
        END IF;
    ELSE
        SELECT display_kind,event_id INTO v_kind,v_event FROM day_change WHERE change_id=NEW.change_id FOR SHARE;
    END IF;
    IF v_kind='NORMAL' AND v_subject_kind='HR' THEN SET v_kind='HR'; END IF;
    IF NEW.lesson_kind<>v_kind OR NOT(NEW.event_id <=> v_event) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='日別変更の授業区分・行事が一致しません';
    END IF;
    IF NEW.layout_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM seat_layout l WHERE l.layout_id=NEW.layout_id
        AND l.valid_from<=NEW.day_date AND NOT EXISTS (SELECT 1 FROM seat_layout n WHERE n.plan_id=l.plan_id
        AND n.valid_from>l.valid_from AND n.valid_from<=NEW.day_date) FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='授業日に適用する座席表版を指定してください';
    END IF;
    SELECT starts_at,ends_at,period_name INTO v_start,v_end,v_period_name FROM period_version
    WHERE period_id=NEW.period_id AND valid_from<=NEW.day_date ORDER BY valid_from DESC LIMIT 1 FOR SHARE;
    IF v_start IS NULL THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='当日の時限版が未設定です'; END IF;
    SET NEW.starts_at=v_start, NEW.ends_at=v_end, NEW.period_name=v_period_name,
        NEW.subject_name=v_subject_name, NEW.staff_name=v_staff_name, NEW.room_name=v_room_name;
    IF v_event IS NOT NULL THEN SELECT event_name INTO v_event_name FROM lesson_event WHERE event_id=v_event FOR SHARE; END IF;
    SET NEW.event_name=v_event_name;
    IF EXISTS (SELECT 1 FROM lesson l JOIN subject_offering o USING(offering_id)
        WHERE l.day_date=NEW.day_date AND l.starts_at<v_end AND v_start<l.ends_at
        AND (l.staff_id=NEW.staff_id OR l.room_id=NEW.room_id)
        AND NOT (l.term_curriculum_id<>NEW.term_curriculum_id AND o.subject_id=v_subject
            AND l.staff_id=NEW.staff_id AND l.room_id=NEW.room_id AND l.starts_at=v_start AND l.ends_at=v_end) FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='教員・教室の時間重複です。合同授業の一致条件を確認してください';
    END IF;
END$$

CREATE PROCEDURE check_lesson_day(
IN p_day DATE
)
BEGIN
    DECLARE v_lock DATE;
    SELECT day_date INTO v_lock FROM school_day WHERE day_date=p_day FOR UPDATE;
    IF EXISTS (SELECT 1 FROM lesson a JOIN lesson b ON b.day_date=a.day_date AND a.lesson_id<b.lesson_id
        AND a.starts_at<b.ends_at AND b.starts_at<a.ends_at
        JOIN enrollment ea ON ea.offering_id=a.offering_id
        JOIN enrollment eb ON eb.offering_id=b.offering_id AND eb.student_id=ea.student_id
        WHERE a.day_date=p_day FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='生徒の授業時間が重複しています';
    END IF;
    IF EXISTS (SELECT 1 FROM lesson a JOIN lesson b ON b.day_date=a.day_date AND a.lesson_id<b.lesson_id
        AND a.room_id=b.room_id AND a.starts_at<b.ends_at AND b.starts_at<a.ends_at
        JOIN lesson_student ra ON ra.lesson_id=a.lesson_id JOIN lesson_student rb ON rb.lesson_id=b.lesson_id
        AND ra.row_no=rb.row_no AND ra.col_no=rb.col_no WHERE a.day_date=p_day FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='合同授業で同じ座席が割り当てられています';
    END IF;
END$$

CREATE TRIGGER tr_lesson_bu BEFORE UPDATE ON lesson
FOR EACH ROW
BEGIN
    DECLARE v_target INT UNSIGNED;
    DECLARE v_marks INT UNSIGNED;
    DECLARE v_expected INT UNSIGNED;
    IF NEW.lesson_id<>OLD.lesson_id OR NEW.day_date<>OLD.day_date OR NEW.term_curriculum_id<>OLD.term_curriculum_id
       OR NEW.period_id<>OLD.period_id OR NEW.placement_id<>OLD.placement_id OR NEW.offering_id<>OLD.offering_id
       OR NEW.staff_id<>OLD.staff_id OR NEW.room_id<>OLD.room_id OR NOT(NEW.layout_id <=> OLD.layout_id)
       OR NOT(NEW.change_id <=> OLD.change_id) OR NOT(NEW.event_id <=> OLD.event_id) OR NEW.lesson_kind<>OLD.lesson_kind
       OR NEW.starts_at<>OLD.starts_at OR NEW.ends_at<>OLD.ends_at OR BINARY NEW.subject_name<>BINARY OLD.subject_name
       OR BINARY NEW.staff_name<>BINARY OLD.staff_name OR BINARY NEW.room_name<>BINARY OLD.room_name
       OR BINARY NEW.period_name<>BINARY OLD.period_name OR NOT(BINARY NEW.event_name <=> BINARY OLD.event_name) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='授業内容の変更は未確定枠の再生成で行ってください';
    END IF;
    IF OLD.confirmed_at IS NOT NULL AND NOT(OLD.confirmed_at <=> NEW.confirmed_at) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='確定した授業の確定日時は変更できません';
    END IF;
    IF OLD.confirmed_at IS NULL AND NEW.confirmed_at IS NOT NULL THEN
        IF NEW.layout_id IS NULL OR DATE(NEW.confirmed_at)<NEW.day_date OR NEW.confirmed_at>NOW(6)
           OR (NEW.lesson_kind<>'EVENT' AND NEW.confirmed_at<TIMESTAMP(NEW.day_date,NEW.starts_at)) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='座席表または確定日時が不正です';
        END IF;
        SELECT COUNT(*) INTO v_expected FROM enrollment e
        WHERE e.offering_id=NEW.offering_id AND NOT EXISTS
          (SELECT 1 FROM student_exit x WHERE x.student_id=e.student_id AND x.exit_on<NEW.day_date) FOR SHARE;
        SELECT COUNT(*),COUNT(a.student_id) INTO v_target,v_marks FROM lesson_student r
        LEFT JOIN attendance a USING(lesson_id,student_id) WHERE r.lesson_id=NEW.lesson_id FOR SHARE;
        IF v_target=0 OR v_target<>v_marks OR v_target<>v_expected OR EXISTS (
           SELECT 1 FROM lesson_student r JOIN student_exit x USING(student_id)
           WHERE r.lesson_id=NEW.lesson_id AND x.exit_on<NEW.day_date FOR SHARE) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='対象者・本人の履修・全員分の出欠を照合できません';
        END IF;
    END IF;
END$$

CREATE TRIGGER tr_lesson_bd BEFORE DELETE ON lesson
FOR EACH ROW
BEGIN
    IF OLD.confirmed_at IS NOT NULL OR EXISTS (SELECT 1 FROM attendance WHERE lesson_id=OLD.lesson_id FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '確定出欠のある授業は削除できません';
    END IF;
END$$

CREATE TRIGGER tr_lesson_student_bu BEFORE UPDATE ON lesson_student
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '対象者や当時の席の変更は未確定枠の再生成で行ってください';
END$$

CREATE TRIGGER tr_lesson_student_bd BEFORE DELETE ON lesson_student
FOR EACH ROW
BEGIN
    IF EXISTS (SELECT 1 FROM lesson WHERE lesson_id=OLD.lesson_id AND confirmed_at IS NOT NULL FOR SHARE) AND
       NOT EXISTS (SELECT 1 FROM student_exit WHERE student_id=OLD.student_id AND exit_on<=CURRENT_DATE FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='確定出欠は区分を訂正してください。個人削除は卒業・退学後に限ります';
    END IF;
END$$

CREATE TRIGGER tr_attendance_bd BEFORE DELETE ON attendance
FOR EACH ROW
BEGIN
    IF EXISTS (SELECT 1 FROM lesson WHERE lesson_id=OLD.lesson_id AND confirmed_at IS NOT NULL FOR SHARE) AND
       NOT EXISTS (SELECT 1 FROM student_exit WHERE student_id=OLD.student_id AND exit_on<=CURRENT_DATE FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='確定出欠は区分を訂正してください。個人削除は卒業・退学後に限ります';
    END IF;
END$$

CREATE TRIGGER tr_lesson_student_bi BEFORE INSERT ON lesson_student
FOR EACH ROW
BEGIN
    IF EXISTS (SELECT 1 FROM lesson WHERE lesson_id=NEW.lesson_id AND confirmed_at IS NOT NULL FOR SHARE) OR
       EXISTS (SELECT 1 FROM attendance WHERE lesson_id=NEW.lesson_id FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='確定済み授業には対象者を追加できません';
    END IF;
END$$

CREATE TRIGGER tr_attendance_bu BEFORE UPDATE ON attendance
FOR EACH ROW
BEGIN
    IF NEW.lesson_id<>OLD.lesson_id OR NEW.student_id<>OLD.student_id THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '出欠の授業・生徒を付け替えられません';
    END IF;
END$$

CREATE TRIGGER tr_attendance_bi BEFORE INSERT ON attendance
FOR EACH ROW
BEGIN
    DECLARE v_day DATE;
    DECLARE v_start TIME;
    DECLARE v_kind VARCHAR(24);
    DECLARE v_layout BIGINT UNSIGNED;
    SELECT day_date,starts_at,lesson_kind,layout_id INTO v_day,v_start,v_kind,v_layout
    FROM lesson WHERE lesson_id=NEW.lesson_id FOR SHARE;
    IF v_layout IS NULL OR v_day>CURRENT_DATE OR
       (v_day=CURRENT_DATE AND v_start>CURRENT_TIME AND v_kind<>'EVENT') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='座席表設定済みの実施授業、または当日の行事だけを確定できます';
    END IF;
END$$

CREATE TRIGGER tr_school_day_bu BEFORE UPDATE ON school_day
FOR EACH ROW
BEGIN
    IF NEW.day_kind<>'OPEN' AND OLD.day_kind='OPEN' THEN
        IF EXISTS (SELECT 1 FROM lesson l WHERE l.day_date=OLD.day_date AND (l.confirmed_at IS NOT NULL OR
           EXISTS (SELECT 1 FROM attendance a WHERE a.lesson_id=l.lesson_id)) FOR SHARE) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='確定出欠のある学校日を閉じられません';
        END IF;
        DELETE t FROM lesson_student t JOIN lesson l USING(lesson_id) WHERE l.day_date=OLD.day_date;
        DELETE FROM lesson WHERE day_date=OLD.day_date;
        UPDATE selection_step s JOIN school_booking b ON b.selection_id=s.selection_id
        SET s.row_version=s.row_version+1 WHERE b.day_date=OLD.day_date AND TIMESTAMP(b.day_date,b.starts_at)>NOW(6);
        DELETE FROM school_booking WHERE day_date=OLD.day_date AND TIMESTAMP(day_date,starts_at)>NOW(6);
    END IF;
END$$

CREATE PROCEDURE confirm_attendance(
IN p_lessons JSON, IN p_allow_overwrite BOOLEAN
)
BEGIN
    -- 配列の各要素は lesson_id, row_version, marks:[{student_id, code}]。一括行事も1回で渡す。
    DECLARE v_end BOOLEAN DEFAULT FALSE;
    DECLARE v_id BIGINT UNSIGNED;
    DECLARE v_expected BIGINT UNSIGNED;
    DECLARE v_actual BIGINT UNSIGNED;
    DECLARE v_confirmed DATETIME(6);
    DECLARE v_marks JSON;
    DECLARE v_rows INT;
    DECLARE v_people INT;
    DECLARE v_day DATE;
    DECLARE lessons CURSOR FOR SELECT j.lesson_id,j.ver,j.marks FROM JSON_TABLE(p_lessons,'$[*]' COLUMNS (
        lesson_id BIGINT UNSIGNED PATH '$.lesson_id' ERROR ON EMPTY, ver BIGINT UNSIGNED PATH '$.row_version' ERROR ON EMPTY,
        marks JSON PATH '$.marks' ERROR ON EMPTY)) AS j ORDER BY j.lesson_id;
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_end=TRUE;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
    START TRANSACTION;
    IF p_lessons IS NULL OR JSON_TYPE(p_lessons)<>'ARRAY' OR JSON_LENGTH(p_lessons)=0 OR p_allow_overwrite IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='確定対象の授業と上書き意思を指定してください';
    END IF;
    IF JSON_LENGTH(p_lessons)<>(SELECT COUNT(DISTINCT j.lesson_id) FROM JSON_TABLE(p_lessons,'$[*]'
        COLUMNS(lesson_id BIGINT UNSIGNED PATH '$.lesson_id' ERROR ON EMPTY)) j) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='対象授業が重複しています';
    END IF;
    OPEN lessons;
    confirm_loop: LOOP
        FETCH lessons INTO v_id,v_expected,v_marks;
        IF v_end THEN LEAVE confirm_loop; END IF;
        SET v_actual=NULL;
        SELECT row_version,confirmed_at,day_date INTO v_actual,v_confirmed,v_day FROM lesson WHERE lesson_id=v_id FOR UPDATE;
        IF v_actual IS NULL OR v_expected IS NULL OR v_actual<>v_expected OR (v_confirmed IS NOT NULL AND NOT p_allow_overwrite) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='授業が更新済み、または上書き確認が必要です';
        END IF;
        CALL check_lesson_day(v_day);
        SELECT COUNT(*), COUNT(DISTINCT m.student_id) INTO v_rows,v_people FROM JSON_TABLE(v_marks,'$[*]' COLUMNS (
            student_id BIGINT UNSIGNED PATH '$.student_id' ERROR ON EMPTY)) m;
        IF JSON_TYPE(v_marks)<>'ARRAY' OR v_rows=0 OR v_people<>v_rows OR v_people<>(
           SELECT COUNT(*) FROM lesson_student WHERE lesson_id=v_id) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='対象者全員の出欠を1件ずつ指定してください';
        END IF;
        INSERT INTO attendance (lesson_id,student_id,attendance_code)
        SELECT v_id,m.student_id,m.code FROM JSON_TABLE(v_marks,'$[*]' COLUMNS (
            student_id BIGINT UNSIGNED PATH '$.student_id' ERROR ON EMPTY,
            code VARCHAR(24) PATH '$.code' ERROR ON EMPTY)) m
        ON DUPLICATE KEY UPDATE attendance_code=m.code,row_version=attendance.row_version+1;
        UPDATE lesson SET confirmed_at=COALESCE(confirmed_at,NOW(6)),row_version=row_version+1 WHERE lesson_id=v_id;
    END LOOP;
    CLOSE lessons;
    COMMIT;
END$$

CREATE TRIGGER tr_school_setting_bu BEFORE UPDATE ON school_setting
FOR EACH ROW
BEGIN
    IF (NEW.opens_at>OLD.opens_at OR NEW.closes_at<OLD.closes_at) AND EXISTS (
        SELECT 1 FROM school_booking b WHERE TIMESTAMP(b.day_date,b.starts_at)>NOW(6)
          AND (b.starts_at<NEW.opens_at OR b.ends_at>NEW.closes_at) FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='新しい開校時間外に未来の予約があります';
    END IF;
END$$

CREATE TRIGGER tr_school_booking_bi BEFORE INSERT ON school_booking
FOR EACH ROW
BEGIN
    DECLARE v_open TIME;
    DECLARE v_close TIME;
    DECLARE v_day VARCHAR(24);
    DECLARE v_room BIGINT UNSIGNED;
    DECLARE v_owner BIGINT UNSIGNED;
    DECLARE v_student BIGINT UNSIGNED;
    DECLARE v_start DATETIME(6);
    DECLARE v_end DATETIME(6);
    SELECT opens_at,closes_at INTO v_open,v_close FROM school_setting WHERE setting_id=1 FOR SHARE;
    SELECT day_kind INTO v_day FROM school_day WHERE day_date=NEW.day_date FOR SHARE;
    SELECT room_id INTO v_room FROM room WHERE room_id=NEW.room_id FOR UPDATE;
    SELECT a.student_id,st.account_id,s.starts_at,s.ends_at INTO v_student,v_owner,v_start,v_end
    FROM selection_step s JOIN job_application a USING(application_id) JOIN student st USING(student_id)
    WHERE s.selection_id=NEW.selection_id FOR SHARE;
    IF v_open IS NULL OR v_day<>'OPEN' OR NEW.starts_at<v_open OR NEW.ends_at>v_close OR
       TIMESTAMP(NEW.day_date,NEW.starts_at)<=NOW(6) OR v_start IS NULL OR v_end IS NULL OR
       v_start<TIMESTAMP(NEW.day_date,NEW.starts_at) OR v_end>TIMESTAMP(NEW.day_date,NEW.ends_at) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='開校時間・未来の開始・選考時間全体の包含を確認してください';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM account a WHERE a.account_id=NEW.booked_by AND a.is_active=1 AND
       ((a.account_type='STAFF' AND EXISTS(SELECT 1 FROM staff st WHERE st.account_id=a.account_id AND st.is_active=1)) OR
        (a.account_id=v_owner AND EXISTS(SELECT 1 FROM student st WHERE st.account_id=a.account_id AND st.is_active=1))) FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='本人または有効な教職員の代理予約に限ります';
    END IF;
    CALL check_career_membership(v_student,NEW.day_date);
    IF EXISTS (SELECT 1 FROM school_booking b WHERE b.room_id=NEW.room_id AND b.day_date=NEW.day_date
        AND NEW.starts_at<ADDTIME(b.ends_at,'00:05:00') AND b.starts_at<ADDTIME(NEW.ends_at,'00:05:00') FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='同室の予約との間を5分以上空けてください';
    END IF;
END$$

CREATE TRIGGER tr_school_booking_bu BEFORE UPDATE ON school_booking
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '予約の変更は旧予約削除・新予約登録を同一取引で行ってください';
END$$

CREATE PROCEDURE replace_school_booking(
IN p_selection BIGINT UNSIGNED, IN p_expected_version BIGINT UNSIGNED, IN p_actor BIGINT UNSIGNED,
IN p_room BIGINT UNSIGNED, IN p_day DATE, IN p_start TIME, IN p_end TIME,
IN p_selection_start DATETIME(6), IN p_selection_end DATETIME(6)
)
BEGIN
    -- 新しい選考日時には画面で確認した値を渡す。未定部分は予約範囲から補う。日付NULLは取消。
    DECLARE v_version BIGINT UNSIGNED DEFAULT NULL;
    DECLARE v_owner BIGINT UNSIGNED;
    DECLARE v_start DATETIME(6);
    DECLARE v_end DATETIME(6);
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
    START TRANSACTION;
    SELECT s.row_version,st.account_id,s.starts_at,s.ends_at INTO v_version,v_owner,v_start,v_end
    FROM selection_step s JOIN job_application a USING(application_id) JOIN student st USING(student_id)
    WHERE s.selection_id=p_selection FOR UPDATE;
    IF v_version IS NULL OR p_expected_version IS NULL OR v_version<>p_expected_version THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='選考または予約が更新されています';
    END IF;
    IF NOT EXISTS(SELECT 1 FROM account a WHERE a.account_id=p_actor AND a.is_active=1 AND
        ((a.account_id=v_owner AND EXISTS(SELECT 1 FROM student st WHERE st.account_id=a.account_id AND st.is_active=1)) OR
         (a.account_type='STAFF' AND EXISTS(SELECT 1 FROM staff st WHERE st.account_id=a.account_id AND st.is_active=1))) FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='予約操作の権限がありません';
    END IF;
    DELETE FROM school_booking WHERE selection_id=p_selection;
    IF p_day IS NOT NULL THEN
        UPDATE selection_step SET starts_at=COALESCE(p_selection_start,v_start,TIMESTAMP(p_day,p_start)),
            ends_at=COALESCE(p_selection_end,v_end,TIMESTAMP(p_day,p_end)),venue_code='SCHOOL',row_version=row_version+1
        WHERE selection_id=p_selection;
        INSERT INTO school_booking(selection_id,room_id,day_date,starts_at,ends_at,booked_by)
        VALUES(p_selection,p_room,p_day,p_start,p_end,p_actor);
    ELSE
        UPDATE selection_step SET row_version=row_version+1 WHERE selection_id=p_selection;
    END IF;
    COMMIT;
END$$

CREATE TRIGGER tr_period_version_bi BEFORE INSERT ON period_version
FOR EACH ROW
BEGIN
    IF EXISTS (SELECT 1 FROM lesson l WHERE l.period_id=NEW.period_id AND l.day_date>=NEW.valid_from AND NOT EXISTS (SELECT 1 FROM period_version pv WHERE pv.period_id=NEW.period_id AND pv.valid_from>NEW.valid_from AND pv.valid_from<=l.day_date) FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '当時の時限版は保持し、将来適用分を新規登録してください';
    END IF;
END$$

CREATE TRIGGER tr_period_version_bu BEFORE UPDATE ON period_version
FOR EACH ROW
BEGIN
    IF NEW.period_id<>OLD.period_id OR NEW.valid_from<>OLD.valid_from THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '時限版の識別子を変更できません';
    END IF;
    IF EXISTS (SELECT 1 FROM lesson l WHERE l.period_id=NEW.period_id AND l.day_date>=NEW.valid_from AND NOT EXISTS (SELECT 1 FROM period_version pv WHERE pv.period_id=NEW.period_id AND pv.valid_from>NEW.valid_from AND pv.valid_from<=l.day_date) FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '当時の時限版は保持し、将来適用分を新規登録してください';
    END IF;
END$$

CREATE TRIGGER tr_period_version_bd BEFORE DELETE ON period_version
FOR EACH ROW
BEGIN
    IF EXISTS (SELECT 1 FROM lesson l WHERE l.period_id=OLD.period_id AND l.day_date>=OLD.valid_from AND NOT EXISTS (SELECT 1 FROM period_version pv WHERE pv.period_id=OLD.period_id AND pv.valid_from>OLD.valid_from AND pv.valid_from<=l.day_date) FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '当時の時限版は保持し、将来適用分を新規登録してください';
    END IF;
END$$

CREATE TRIGGER tr_seat_layout_bu BEFORE UPDATE ON seat_layout
FOR EACH ROW
BEGIN
    IF EXISTS (SELECT 1 FROM lesson WHERE layout_id=OLD.layout_id FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '使用された版・行事の変更は未確定枠の再生成または将来版で行ってください';
    END IF;
END$$

CREATE TRIGGER tr_lesson_event_bu BEFORE UPDATE ON lesson_event
FOR EACH ROW
BEGIN
    IF EXISTS (SELECT 1 FROM lesson WHERE event_id=OLD.event_id FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '使用された版・行事の変更は未確定枠の再生成または将来版で行ってください';
    END IF;
END$$

CREATE TRIGGER tr_annual_curriculum_bi BEFORE INSERT ON annual_curriculum
FOR EACH ROW
BEGIN
    DECLARE v_department BIGINT UNSIGNED;
    DECLARE v_department_name VARCHAR(120);
    DECLARE v_course_name VARCHAR(120);
    DECLARE v_class_name VARCHAR(100);
    SELECT c.department_id,d.department_name,c.course_name INTO v_department,v_department_name,v_course_name
    FROM course c JOIN department d USING(department_id) WHERE c.course_id=NEW.course_id FOR SHARE;
    SELECT class_name INTO v_class_name FROM annual_class WHERE class_id=NEW.class_id FOR SHARE;
    SET NEW.department_id=v_department,NEW.department_name=v_department_name,NEW.course_name=v_course_name,NEW.class_name=v_class_name;
END$$

CREATE TRIGGER tr_annual_curriculum_bu BEFORE UPDATE ON annual_curriculum
FOR EACH ROW
BEGIN
    IF NEW.year_no<>OLD.year_no OR NEW.course_id<>OLD.course_id OR NEW.grade_level<>OLD.grade_level OR NEW.class_id<>OLD.class_id OR NEW.department_id<>OLD.department_id OR BINARY NEW.department_name<>BINARY OLD.department_name OR BINARY NEW.course_name<>BINARY OLD.course_name OR BINARY NEW.class_name<>BINARY OLD.class_name THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '所属構成は年度別に登録してください。使用前の設定訂正は課程を作り直します';
    END IF;
END$$

CREATE TRIGGER tr_annual_subject_bi BEFORE INSERT ON annual_subject
FOR EACH ROW
BEGIN
    DECLARE v_name VARCHAR(150);
    SELECT subject_name INTO v_name FROM subject WHERE subject_id=NEW.subject_id FOR SHARE;
    SET NEW.subject_name=v_name;
END$$

CREATE PROCEDURE record_selection_result(
IN p_selection BIGINT UNSIGNED, IN p_expected BIGINT UNSIGNED,
IN p_result VARCHAR(24), IN p_close_rejected BOOLEAN
)
BEGIN
    DECLARE v_app BIGINT UNSIGNED;
    DECLARE v_version BIGINT UNSIGNED;
    DECLARE v_sequence INT DEFAULT 0;
    DECLARE v_current VARCHAR(24) DEFAULT NULL;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
    START TRANSACTION;
    SELECT application_id,row_version INTO v_app,v_version FROM selection_step WHERE selection_id=p_selection FOR UPDATE;
    IF v_app IS NULL OR p_expected IS NULL OR p_expected<>v_version OR p_result IS NULL OR p_result NOT IN ('PASSED','FAILED','NA')
       OR p_close_rejected IS NULL OR (p_close_rejected AND p_result<>'FAILED') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='選考の版、個別結果または不合格終了の指定が不正です';
    END IF;
    CALL check_selection_activity(v_app,CURRENT_DATE);
    SELECT sequence_no,progress_code INTO v_sequence,v_current FROM application_progress
    WHERE application_id=v_app ORDER BY sequence_no DESC LIMIT 1 FOR SHARE;
    IF p_result IN ('PASSED','FAILED') AND v_sequence=0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='実応募の登録前に選考合否を保存できません';
    END IF;
    UPDATE selection_step SET state_code='DONE',judged=COALESCE(judged,p_result<>'NA'),
        result_code=p_result,row_version=row_version+1 WHERE selection_id=p_selection;
    IF p_close_rejected THEN
        INSERT INTO application_progress(application_id,sequence_no,progress_code,recorded_at,selection_id)
        VALUES(v_app,v_sequence+1,'REJECTED',NOW(6),p_selection);
    ELSEIF v_current='APPLIED' THEN
        INSERT INTO application_progress(application_id,sequence_no,progress_code,recorded_at,selection_id)
        VALUES(v_app,v_sequence+1,'SELECTING',NOW(6),p_selection);
    END IF;
    COMMIT;
END$$

CREATE PROCEDURE check_weekly_timetable(
IN p_template BIGINT UNSIGNED
)
BEGIN
    -- 時間割・時限・履修・座席の保存トランザクションから呼ぶ。COMMITは呼出側。
    DECLARE v_start DATE;
    DECLARE v_end DATE;
    DECLARE v_year SMALLINT UNSIGNED;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN
        DROP TEMPORARY TABLE IF EXISTS mms_check_selected,mms_check_week_slots;
        RESIGNAL;
    END;
    SELECT t.valid_from,t.valid_to,y.year_no INTO v_start,v_end,v_year
    FROM weekly_template t JOIN term_curriculum tc USING(term_curriculum_id) JOIN school_year y USING(year_no)
    WHERE t.template_id=p_template FOR UPDATE;
    IF v_year IS NULL THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='時間割版を指定してください'; END IF;
    CREATE TEMPORARY TABLE mms_check_week_slots (
        PRIMARY KEY(day_date,placement_id),KEY(day_date,starts_at),KEY(template_id)
    ) ENGINE=InnoDB AS
    WITH RECURSIVE dates(day_date) AS (
        SELECT v_start UNION ALL SELECT DATE_ADD(day_date,INTERVAL 1 DAY) FROM dates WHERE day_date<v_end
    )
    SELECT d.day_date,p.placement_id,p.template_id,p.term_curriculum_id,p.offering_id,p.staff_id,p.room_id,p.layout_id,
           o.subject_id,o.subject_kind,ac.class_id,pv.starts_at,pv.ends_at
    FROM dates d JOIN weekly_template t ON d.day_date BETWEEN t.valid_from AND t.valid_to
    JOIN weekly_placement p ON p.template_id=t.template_id AND WEEKDAY(d.day_date)+1=p.weekday_no
    JOIN subject_offering o ON o.offering_id=p.offering_id JOIN annual_curriculum ac ON ac.curriculum_id=o.curriculum_id
    LEFT JOIN period_version pv ON pv.period_id=p.period_id AND pv.valid_from=(
       SELECT MAX(x.valid_from) FROM period_version x WHERE x.period_id=p.period_id AND x.valid_from<=d.day_date);
    CREATE TEMPORARY TABLE mms_check_selected (PRIMARY KEY(day_date,placement_id)) ENGINE=InnoDB AS
    SELECT * FROM mms_check_week_slots WHERE template_id=p_template;
    IF EXISTS (SELECT 1 FROM mms_check_selected WHERE starts_at IS NULL) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='週時間割の時限時刻が未設定です';
    END IF;
    IF EXISTS (SELECT 1 FROM mms_check_selected a JOIN mms_check_week_slots b USING(day_date)
        WHERE a.placement_id<>b.placement_id AND a.starts_at<b.ends_at AND b.starts_at<a.ends_at
        AND ((a.staff_id=b.staff_id OR a.room_id=b.room_id) AND NOT (
           a.term_curriculum_id<>b.term_curriculum_id AND a.subject_id=b.subject_id AND a.staff_id=b.staff_id
           AND a.room_id=b.room_id AND a.starts_at=b.starts_at AND a.ends_at=b.ends_at)
           OR (a.subject_kind='HR' AND b.subject_kind='HR' AND a.class_id=b.class_id AND NOT(a.layout_id <=> b.layout_id)))) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='週時間割の教員・教室または朝HRの共通座席表が競合します';
    END IF;
    IF EXISTS (SELECT 1 FROM mms_check_selected a JOIN mms_check_week_slots b USING(day_date)
        JOIN enrollment ea ON ea.offering_id=a.offering_id JOIN enrollment eb ON eb.offering_id=b.offering_id AND eb.student_id=ea.student_id
        WHERE a.placement_id<>b.placement_id AND a.starts_at<b.ends_at AND b.starts_at<a.ends_at
        AND NOT EXISTS (SELECT 1 FROM student_exit x WHERE x.student_id=ea.student_id AND x.exit_on<a.day_date)) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='週時間割で同じ生徒の時間帯が重複しています';
    END IF;
    IF EXISTS (SELECT 1 FROM mms_check_selected a JOIN mms_check_week_slots b ON a.day_date=b.day_date AND a.room_id=b.room_id
        JOIN seat_assignment sa ON sa.layout_id=a.layout_id AND a.day_date BETWEEN sa.valid_from AND COALESCE(sa.valid_to,'9999-12-31')
        JOIN enrollment ea ON ea.offering_id=a.offering_id AND ea.student_id=sa.student_id
        JOIN seat_assignment sb ON sb.layout_id=b.layout_id AND sa.row_no=sb.row_no AND sa.col_no=sb.col_no
          AND b.day_date BETWEEN sb.valid_from AND COALESCE(sb.valid_to,'9999-12-31')
        JOIN enrollment eb ON eb.offering_id=b.offering_id AND eb.student_id=sb.student_id
        WHERE a.placement_id<>b.placement_id AND a.starts_at<b.ends_at AND b.starts_at<a.ends_at) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='合同授業の座席が競合します';
    END IF;
    DROP TEMPORARY TABLE mms_check_selected,mms_check_week_slots;
END$$

CREATE TRIGGER tr_selection_qa_bi BEFORE INSERT ON selection_qa
FOR EACH ROW
BEGIN
    DECLARE v_student BIGINT UNSIGNED;
    DECLARE v_date DATE;
    SELECT j.student_id,COALESCE(DATE(s.starts_at),CURRENT_DATE) INTO v_student,v_date
    FROM selection_step s JOIN job_application j USING(application_id) WHERE s.selection_id=NEW.selection_id FOR SHARE;
    CALL check_career_membership(v_student,v_date);
END$$

DELIMITER ;

-- 集計の共通入口。対象者が0件・1件でも未確定の授業は丸ごと除外する。
CREATE VIEW completed_lesson AS
SELECT l.lesson_id,l.day_date,l.offering_id,l.lesson_kind,
       (o.subject_kind='SUBJECT' AND l.lesson_kind IN ('NORMAL','EVENT')) AS counts_as_period
FROM lesson l JOIN subject_offering o USING(offering_id)
WHERE l.confirmed_at IS NOT NULL
  AND EXISTS (SELECT 1 FROM lesson_student r WHERE r.lesson_id=l.lesson_id)
  AND NOT EXISTS (SELECT 1 FROM lesson_student r LEFT JOIN attendance a
      ON a.lesson_id=r.lesson_id AND a.student_id=r.student_id
      WHERE r.lesson_id=l.lesson_id AND a.student_id IS NULL);
