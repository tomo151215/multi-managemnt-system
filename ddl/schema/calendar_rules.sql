SET NAMES utf8mb4;
DELIMITER $$
CREATE PROCEDURE check_day_change(
IN p_day DATE, IN p_tc BIGINT UNSIGNED, IN p_period BIGINT UNSIGNED,
IN p_original BIGINT UNSIGNED, IN p_action VARCHAR(24)
)
BEGIN
    DECLARE v_day VARCHAR(24);
    SELECT day_kind INTO v_day FROM school_calendar WHERE day_date=p_day FOR UPDATE;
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
    SELECT day_kind INTO v_day FROM school_calendar WHERE day_date=NEW.day_date FOR UPDATE;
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

CREATE TRIGGER tr_school_day_bu BEFORE UPDATE ON school_day
FOR EACH ROW
BEGIN
    DECLARE finished BOOLEAN DEFAULT FALSE;
    DECLARE sid BIGINT UNSIGNED;
    DECLARE pending CURSOR FOR SELECT selection_id FROM school_booking
        WHERE day_date=OLD.day_date AND TIMESTAMP(day_date,starts_at)>NOW(6) ORDER BY selection_id FOR UPDATE;
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET finished=TRUE;
    IF COALESCE(NEW.override_kind,default_day_kind(NEW.day_date))<>'OPEN'
       AND COALESCE(OLD.override_kind,default_day_kind(OLD.day_date))='OPEN' THEN
        IF EXISTS (SELECT 1 FROM lesson l WHERE l.day_date=OLD.day_date AND (l.confirmed_at IS NOT NULL OR
           EXISTS (SELECT 1 FROM attendance a WHERE a.lesson_id=l.lesson_id)) FOR SHARE) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='確定出欠のある学校日を閉じられません';
        END IF;
        DELETE t FROM lesson_student t JOIN lesson l USING(lesson_id) WHERE l.day_date=OLD.day_date;
        DELETE FROM lesson WHERE day_date=OLD.day_date;
        OPEN pending;
        cancellations: LOOP
            FETCH pending INTO sid;
            IF finished THEN LEAVE cancellations; END IF;
            DELETE FROM school_booking WHERE selection_id=sid;
            UPDATE selection_step SET venue_code=IF(state_code='PLANNED','TBD',venue_code),
                venue_detail=IF(state_code='PLANNED',NULL,venue_detail),row_version=row_version+1
            WHERE selection_id=sid;
        END LOOP;
        CLOSE pending;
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
    SELECT day_kind INTO v_day FROM school_calendar WHERE day_date=NEW.day_date FOR SHARE;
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
        UPDATE selection_step SET venue_code=IF(state_code='PLANNED','TBD',venue_code),
            venue_detail=IF(state_code='PLANNED',NULL,venue_detail),row_version=row_version+1
        WHERE selection_id=p_selection;
    END IF;
    COMMIT;
END$$

DELIMITER ;
