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

DELIMITER ;
