-- 週時間割配置（要件 4.2–4.3、7.2）
-- 並行選択は別配置。教室との一致を複合外部キーで保証し、座席表の設定不足をNULLで表す。
CREATE TABLE `weekly_placement` (
    `placement_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '配置ID',
    `template_id` BIGINT UNSIGNED NOT NULL COMMENT '週時間割版ID',
    `term_curriculum_id` BIGINT UNSIGNED NOT NULL COMMENT '学期課程ID',
    `weekday_no` TINYINT UNSIGNED NOT NULL COMMENT '曜日番号',
    `period_id` BIGINT UNSIGNED NOT NULL COMMENT '時限ID',
    `offering_id` BIGINT UNSIGNED NOT NULL COMMENT '開講科目ID',
    `staff_id` BIGINT UNSIGNED NOT NULL COMMENT '担当教員ID',
    `room_id` BIGINT UNSIGNED NOT NULL COMMENT '教室ID',
    `room_use` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'CLASS' COMMENT '教室用途',
    `layout_id` BIGINT UNSIGNED NULL COMMENT '座席表版ID',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`placement_id`),
    UNIQUE KEY uq_weekly_placement_1 (`template_id`, `weekday_no`, `period_id`, `offering_id`),
    UNIQUE KEY uq_weekly_placement_2 (`placement_id`, `term_curriculum_id`),
    UNIQUE KEY uq_weekly_placement_3 (`placement_id`, `offering_id`, `staff_id`, `room_id`),
    KEY ix_weekly_placement_1 (`staff_id`, `weekday_no`, `period_id`),
    KEY ix_weekly_placement_2 (`room_id`, `weekday_no`, `period_id`),
    CONSTRAINT fk_weekly_placement_1 FOREIGN KEY (`template_id`, `term_curriculum_id`)
        REFERENCES `weekly_template` (`template_id`, `term_curriculum_id`),
    CONSTRAINT fk_weekly_placement_2 FOREIGN KEY (`offering_id`, `term_curriculum_id`)
        REFERENCES `subject_offering` (`offering_id`, `term_curriculum_id`),
    CONSTRAINT fk_weekly_placement_3 FOREIGN KEY (`staff_id`)
        REFERENCES `staff` (`staff_id`),
    CONSTRAINT fk_weekly_placement_4 FOREIGN KEY (`period_id`)
        REFERENCES `school_period` (`period_id`),
    CONSTRAINT fk_weekly_placement_5 FOREIGN KEY (`room_id`, `room_use`)
        REFERENCES `room` (`room_id`, `room_use`),
    CONSTRAINT fk_weekly_placement_6 FOREIGN KEY (`layout_id`, `room_id`)
        REFERENCES `seat_layout` (`layout_id`, `room_id`),
    CONSTRAINT ck_weekly_placement_1 CHECK (weekday_no BETWEEN 1 AND 5),
    CONSTRAINT ck_weekly_placement_2 CHECK (room_use IN ('CLASS'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='週時間割配置';
