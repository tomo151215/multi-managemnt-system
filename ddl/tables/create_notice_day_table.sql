-- 生徒日別の事前連絡（要件 5、6、7.1、11.2）
-- 生徒・日に一つの範囲を選ぶ。終日なら親に区分を保存する。
CREATE TABLE `notice_day` (
    `student_id` BIGINT UNSIGNED NOT NULL COMMENT '生徒ID',
    `day_date` DATE NOT NULL COMMENT '学校日',
    `scope_code` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '連絡範囲',
    `whole_day_code` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '終日連絡区分',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`student_id`, `day_date`),
    UNIQUE KEY uq_notice_day_1 (`student_id`, `day_date`, `scope_code`),
    CONSTRAINT fk_notice_day_1 FOREIGN KEY (`student_id`)
        REFERENCES `student` (`student_id`),
    CONSTRAINT fk_notice_day_2 FOREIGN KEY (`day_date`)
        REFERENCES `school_day` (`day_date`),
    CONSTRAINT ck_notice_day_1 CHECK ((scope_code = 'ALL') = (whole_day_code IS NOT NULL)),
    CONSTRAINT ck_notice_day_2 CHECK (scope_code IN ('ALL', 'PERIOD')),
    CONSTRAINT ck_notice_day_3 CHECK (whole_day_code IN ('ABSENT', 'LATE', 'EARLY', 'EXCUSED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='生徒日別の事前連絡';
