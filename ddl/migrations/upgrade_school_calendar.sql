-- 適用前にバックアップし、書込みを止めて ddl ディレクトリから mysql クライアントで1度実行。
SET NAMES utf8mb4;
DROP PROCEDURE IF EXISTS check_day_change;
DROP TRIGGER IF EXISTS tr_lesson_bi;
DROP TRIGGER IF EXISTS tr_school_day_bu;
DROP TRIGGER IF EXISTS tr_school_booking_bi;
DROP PROCEDURE IF EXISTS replace_school_booking;
ALTER TABLE school_day DROP CHECK ck_school_day_2,
    CHANGE day_kind override_kind VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '学校独自の開校状態。NULLは自動判定',
    COMMENT='学校日キー・学校独自の例外';
ALTER TABLE school_day ADD CONSTRAINT ck_school_day_2 CHECK(override_kind IN ('OPEN','HOLIDAY','CLOSED','VACATION'));
SOURCE schema/calendar.sql
DELIMITER $$
CREATE PROCEDURE migrate_school_dates()
BEGIN
    DECLARE finished BOOLEAN DEFAULT FALSE;
    DECLARE y INT;
    DECLARE years_cursor CURSOR FOR SELECT year_no FROM school_year;
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET finished=TRUE;
    OPEN years_cursor;
    fill_years: LOOP
        FETCH years_cursor INTO y;
        IF finished THEN LEAVE fill_years; END IF;
        CALL ensure_school_dates(y);
    END LOOP;
    CLOSE years_cursor;
END$$
DELIMITER ;
START TRANSACTION;
CALL migrate_school_dates();
UPDATE school_day SET override_kind=NULL WHERE override_kind=default_day_kind(day_date);
-- 自動生成した未編集の祝休日だけを除外。学校の名称・編集済み行は保持。
DELETE FROM calendar_item WHERE item_kind='祝休日' AND row_version=0
 AND (item_name=jp_holiday(day_date) OR (item_name='休日' AND jp_holiday(day_date) IN ('振替休日','国民の休日')));
UPDATE selection_step s LEFT JOIN school_booking b USING(selection_id)
SET s.venue_code='TBD',s.venue_detail=NULL,s.row_version=s.row_version+1
WHERE s.venue_code='SCHOOL' AND s.state_code='PLANNED' AND s.starts_at IS NOT NULL AND s.ends_at IS NOT NULL AND b.selection_id IS NULL;
COMMIT;
DROP PROCEDURE migrate_school_dates;
SOURCE schema/calendar_rules.sql
SOURCE schema/lesson_insert.sql
SOURCE schema/booking_rules.sql
