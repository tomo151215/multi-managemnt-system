-- 授業枠の作成時に年度・課程ごとの科目名を記録する。
SET NAMES utf8mb4;
DELIMITER $$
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
    JOIN annual_subject s ON s.curriculum_id=o.curriculum_id AND s.subject_id=o.subject_id
    JOIN staff st ON st.staff_id=p.staff_id JOIN room r ON r.room_id=p.room_id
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
DELIMITER ;
