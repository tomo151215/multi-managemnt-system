-- 教室（要件 4.3、5）
-- 授業と選考予約は用途を含む外部キーで参照する。
CREATE TABLE `room` (
    `room_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '教室ID',
    `room_name` VARCHAR(120) NOT NULL COMMENT '教室名',
    `room_use` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '教室用途',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`room_id`),
    UNIQUE KEY uq_room_1 (`room_id`, `room_use`),
    CONSTRAINT ck_room_1 CHECK (room_use IN ('CLASS', 'SELECTION'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='教室';
