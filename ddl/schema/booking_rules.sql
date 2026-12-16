DELIMITER $$
CREATE PROCEDURE replace_school_booking(
IN p_selection BIGINT UNSIGNED, IN p_expected_version BIGINT UNSIGNED, IN p_actor BIGINT UNSIGNED,
IN p_room BIGINT UNSIGNED, IN p_day DATE, IN p_start TIME, IN p_end TIME,
IN p_selection_start DATETIME(6), IN p_selection_end DATETIME(6)
)
BEGIN
    -- 新しい選考日時には画面で確認した値を渡す。未定部分は予約範囲から補う。日付NULLは取消。
    DECLARE v_version BIGINT UNSIGNED DEFAULT NULL;
    DECLARE v_state VARCHAR(24);
    DECLARE v_owner BIGINT UNSIGNED;
    DECLARE v_start DATETIME(6);
    DECLARE v_end DATETIME(6);
    DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
    START TRANSACTION;
    SELECT s.row_version,st.account_id,s.starts_at,s.ends_at,s.state_code
    INTO v_version,v_owner,v_start,v_end,v_state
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
    -- 開始済みの予定は変更できる。実施済みの記録は予約だけを取り消せる。
    IF p_day IS NOT NULL AND v_state<>'PLANNED' THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='実施済みの選考は予約の取消のみ可能です';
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
