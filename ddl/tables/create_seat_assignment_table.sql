-- 座席割当履歴（要件 4.3、5）
-- 両端を含む期間。座席表版をロックし、同一席または同一生徒の期間重複を検査する。
CREATE TABLE `seat_assignment` (
    `assignment_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '座席割当ID',
    `layout_id` BIGINT UNSIGNED NOT NULL COMMENT '座席表版ID',
    `row_no` SMALLINT UNSIGNED NOT NULL COMMENT '行番号',
    `col_no` SMALLINT UNSIGNED NOT NULL COMMENT '列番号',
    `is_usable` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '利用可能',
    `student_id` BIGINT UNSIGNED NOT NULL COMMENT '生徒ID',
    `valid_from` DATE NOT NULL COMMENT '割当開始日',
    `valid_to` DATE NULL COMMENT '割当終了日',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`assignment_id`),
    UNIQUE KEY uq_seat_assignment_1 (`layout_id`, `row_no`, `col_no`, `valid_from`),
    UNIQUE KEY uq_seat_assignment_2 (`layout_id`, `student_id`, `valid_from`),
    CONSTRAINT fk_seat_assignment_1 FOREIGN KEY (`layout_id`, `row_no`, `col_no`, `is_usable`)
        REFERENCES `seat_position` (`layout_id`, `row_no`, `col_no`, `is_usable`),
    CONSTRAINT fk_seat_assignment_2 FOREIGN KEY (`student_id`)
        REFERENCES `student` (`student_id`),
    CONSTRAINT ck_seat_assignment_1 CHECK (is_usable = 1),
    CONSTRAINT ck_seat_assignment_2 CHECK (valid_to IS NULL OR valid_from <= valid_to)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='座席割当履歴';
