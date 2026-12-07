-- 座席表（要件 4.3、5）
-- クラス共通は課程・科目がNULL。コース別は年度課程、選択授業用はさらに開講科目を指定する。
CREATE TABLE `seat_plan` (
    `plan_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '座席表ID',
    `room_id` BIGINT UNSIGNED NOT NULL COMMENT '教室ID',
    `room_use` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'CLASS' COMMENT '教室用途',
    `class_id` BIGINT UNSIGNED NOT NULL COMMENT '年度クラスID',
    `curriculum_id` BIGINT UNSIGNED NULL COMMENT '年度課程ID',
    `offering_id` BIGINT UNSIGNED NULL COMMENT '開講科目ID',
    `plan_name` VARCHAR(150) NOT NULL COMMENT '座席表名',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`plan_id`),
    UNIQUE KEY uq_seat_plan_1 (`plan_id`, `room_id`),
    CONSTRAINT fk_seat_plan_1 FOREIGN KEY (`room_id`, `room_use`)
        REFERENCES `room` (`room_id`, `room_use`),
    CONSTRAINT fk_seat_plan_2 FOREIGN KEY (`class_id`)
        REFERENCES `annual_class` (`class_id`),
    CONSTRAINT fk_seat_plan_3 FOREIGN KEY (`curriculum_id`, `class_id`)
        REFERENCES `annual_curriculum` (`curriculum_id`, `class_id`),
    CONSTRAINT fk_seat_plan_4 FOREIGN KEY (`offering_id`, `curriculum_id`)
        REFERENCES `subject_offering` (`offering_id`, `curriculum_id`),
    CONSTRAINT ck_seat_plan_1 CHECK (offering_id IS NULL OR curriculum_id IS NOT NULL),
    CONSTRAINT ck_seat_plan_2 CHECK (room_use IN ('CLASS'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='座席表';
