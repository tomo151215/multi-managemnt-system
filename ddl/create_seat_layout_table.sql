-- 座席表版（要件 4.3、5）
-- レイアウト変更時は新版を作る。新しい版が有効になるまで直近の版を使う。
CREATE TABLE `seat_layout` (
    `layout_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '座席表版ID',
    `plan_id` BIGINT UNSIGNED NOT NULL COMMENT '座席表ID',
    `room_id` BIGINT UNSIGNED NOT NULL COMMENT '教室ID',
    `valid_from` DATE NOT NULL COMMENT '適用開始日',
    `row_count` SMALLINT UNSIGNED NOT NULL COMMENT '行数',
    `col_count` SMALLINT UNSIGNED NOT NULL COMMENT '列数',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`layout_id`),
    UNIQUE KEY uq_seat_layout_1 (`plan_id`, `valid_from`),
    UNIQUE KEY uq_seat_layout_2 (`layout_id`, `room_id`),
    CONSTRAINT fk_seat_layout_1 FOREIGN KEY (`plan_id`, `room_id`)
        REFERENCES `seat_plan` (`plan_id`, `room_id`),
    CONSTRAINT ck_seat_layout_1 CHECK (row_count > 0 AND col_count > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='座席表版';
