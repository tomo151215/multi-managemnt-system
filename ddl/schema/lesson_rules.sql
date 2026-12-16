-- 日別・週別の授業競合と出欠確定の整合性（要件 3.1、4.3、5、6.3）。
SET NAMES utf8mb4;
DELIMITER $$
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
        WHERE a.day_date=p_day AND NOT EXISTS (
            SELECT 1 FROM student_exit x WHERE x.student_id=ea.student_id AND x.exit_on<=a.day_date
        ) FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='生徒の授業時間が重複しています';
    END IF;
    -- 振替・日別追加や改称を経由しても、同時刻の朝HRと合同授業の条件を維持する。
    IF EXISTS (SELECT 1 FROM lesson a JOIN lesson b ON b.day_date=a.day_date AND a.lesson_id<b.lesson_id
        AND a.starts_at<b.ends_at AND b.starts_at<a.ends_at
        JOIN subject_offering oa ON oa.offering_id=a.offering_id JOIN annual_curriculum ca ON ca.curriculum_id=oa.curriculum_id
        JOIN subject_offering ob ON ob.offering_id=b.offering_id JOIN annual_curriculum cb ON cb.curriculum_id=ob.curriculum_id
        WHERE a.day_date=p_day AND (
            (oa.subject_kind='HR' AND ob.subject_kind='HR' AND ca.class_id=cb.class_id AND NOT(a.layout_id <=> b.layout_id))
            OR (a.room_id=b.room_id AND BINARY a.subject_name<>BINARY b.subject_name)
        ) FOR SHARE) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='朝HRの共通座席表または合同授業の科目名が異なります';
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
          (SELECT 1 FROM student_exit x WHERE x.student_id=e.student_id AND x.exit_on<=NEW.day_date) FOR SHARE;
        SELECT COUNT(*),COUNT(a.student_id) INTO v_target,v_marks FROM lesson_student r
        LEFT JOIN attendance a USING(lesson_id,student_id) WHERE r.lesson_id=NEW.lesson_id FOR SHARE;
        IF v_target=0 OR v_target<>v_marks OR v_target<>v_expected OR EXISTS (
           SELECT 1 FROM lesson_student r JOIN student_exit x USING(student_id)
           WHERE r.lesson_id=NEW.lesson_id AND x.exit_on<=NEW.day_date FOR SHARE) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='対象者・本人の履修・全員分の出欠を照合できません';
        END IF;
    END IF;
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
           o.subject_id,s.subject_name,o.subject_kind,ac.class_id,pv.starts_at,pv.ends_at
    FROM dates d JOIN weekly_template t ON d.day_date BETWEEN t.valid_from AND t.valid_to
    JOIN weekly_placement p ON p.template_id=t.template_id AND WEEKDAY(d.day_date)+1=p.weekday_no
    JOIN subject_offering o ON o.offering_id=p.offering_id JOIN annual_curriculum ac ON ac.curriculum_id=o.curriculum_id
    JOIN annual_subject s ON s.curriculum_id=o.curriculum_id AND s.subject_id=o.subject_id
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
           a.term_curriculum_id<>b.term_curriculum_id AND a.subject_id=b.subject_id
           AND BINARY a.subject_name=BINARY b.subject_name AND a.staff_id=b.staff_id
           AND a.room_id=b.room_id AND a.starts_at=b.starts_at AND a.ends_at=b.ends_at)
           OR (a.subject_kind='HR' AND b.subject_kind='HR' AND a.class_id=b.class_id AND NOT(a.layout_id <=> b.layout_id)))) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='週時間割の教員・教室または朝HRの共通座席表が競合します';
    END IF;
    IF EXISTS (SELECT 1 FROM mms_check_selected a JOIN mms_check_week_slots b USING(day_date)
        JOIN enrollment ea ON ea.offering_id=a.offering_id JOIN enrollment eb ON eb.offering_id=b.offering_id AND eb.student_id=ea.student_id
        WHERE a.placement_id<>b.placement_id AND a.starts_at<b.ends_at AND b.starts_at<a.ends_at
        AND NOT EXISTS (SELECT 1 FROM student_exit x WHERE x.student_id=ea.student_id AND x.exit_on<=a.day_date)) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='週時間割で同じ生徒の時間帯が重複しています';
    END IF;
    IF EXISTS (SELECT 1 FROM mms_check_selected a JOIN mms_check_week_slots b ON a.day_date=b.day_date AND a.room_id=b.room_id
        JOIN seat_assignment sa ON sa.layout_id=a.layout_id AND a.day_date BETWEEN sa.valid_from AND COALESCE(sa.valid_to,'9999-12-31')
        JOIN enrollment ea ON ea.offering_id=a.offering_id AND ea.student_id=sa.student_id
        JOIN seat_assignment sb ON sb.layout_id=b.layout_id AND sa.row_no=sb.row_no AND sa.col_no=sb.col_no
          AND b.day_date BETWEEN sb.valid_from AND COALESCE(sb.valid_to,'9999-12-31')
        JOIN enrollment eb ON eb.offering_id=b.offering_id AND eb.student_id=sb.student_id
        WHERE a.placement_id<>b.placement_id AND a.starts_at<b.ends_at AND b.starts_at<a.ends_at
        AND NOT EXISTS (SELECT 1 FROM student_exit x WHERE x.student_id IN (ea.student_id,eb.student_id)
                        AND x.exit_on<=a.day_date)) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='合同授業の座席が競合します';
    END IF;
    DROP TEMPORARY TABLE mms_check_selected,mms_check_week_slots;
END$$

DELIMITER ;
