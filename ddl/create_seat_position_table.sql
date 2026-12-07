-- 座席位置（要件 4.3、5）
-- 利用不可の位置と、利用可能で割当のない空席を区別する。
CREATE TABLE `seat_position` (
    `layout_id` BIGINT UNSIGNED NOT NULL COMMENT '座席表版ID',
    `row_no` SMALLINT UNSIGNED NOT NULL COMMENT '行番号',
    `col_no` SMALLINT UNSIGNED NOT NULL COMMENT '列番号',
    `is_usable` TINYINT UNSIGNED NOT NULL COMMENT '利用可能',
    PRIMARY KEY (`layout_id`, `row_no`, `col_no`),
    UNIQUE KEY uq_seat_position_1 (`layout_id`, `row_no`, `col_no`, `is_usable`),
    CONSTRAINT fk_seat_position_1 FOREIGN KEY (`layout_id`)
        REFERENCES `seat_layout` (`layout_id`),
    CONSTRAINT ck_seat_position_1 CHECK (row_no > 0 AND col_no > 0 AND is_usable IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='座席位置';
