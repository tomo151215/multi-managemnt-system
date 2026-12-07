-- 日別時間割変更（要件 4.1–4.4、5、6.3）
-- 操作と表示を分け、元と同じ配置を選んだ試験化・行事化も表す。取消は採用配置を持たない。
CREATE TABLE `day_change` (
    `change_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '変更ID',
    `day_date` DATE NOT NULL COMMENT '学校日',
    `term_curriculum_id` BIGINT UNSIGNED NOT NULL COMMENT '学期課程ID',
    `period_id` BIGINT UNSIGNED NOT NULL COMMENT '対象時限ID',
    `action_code` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '配置操作',
    `original_placement_id` BIGINT UNSIGNED NULL COMMENT '変更元配置ID',
    `content_placement_id` BIGINT UNSIGNED NULL COMMENT '採用配置ID',
    `display_kind` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '表示区分',
    `event_id` BIGINT UNSIGNED NULL COMMENT '行事ID',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`change_id`),
    UNIQUE KEY uq_day_change_1 (`day_date`, `original_placement_id`),
    UNIQUE KEY uq_day_change_2 (`day_date`, `term_curriculum_id`, `period_id`, `content_placement_id`),
    UNIQUE KEY uq_day_change_3 (`change_id`, `day_date`, `term_curriculum_id`, `period_id`, `content_placement_id`),
    CONSTRAINT fk_day_change_1 FOREIGN KEY (`day_date`)
        REFERENCES `school_day` (`day_date`),
    CONSTRAINT fk_day_change_2 FOREIGN KEY (`term_curriculum_id`)
        REFERENCES `term_curriculum` (`term_curriculum_id`),
    CONSTRAINT fk_day_change_3 FOREIGN KEY (`period_id`)
        REFERENCES `school_period` (`period_id`),
    CONSTRAINT fk_day_change_4 FOREIGN KEY (`original_placement_id`, `term_curriculum_id`)
        REFERENCES `weekly_placement` (`placement_id`, `term_curriculum_id`),
    CONSTRAINT fk_day_change_5 FOREIGN KEY (`content_placement_id`, `term_curriculum_id`)
        REFERENCES `weekly_placement` (`placement_id`, `term_curriculum_id`),
    CONSTRAINT fk_day_change_6 FOREIGN KEY (`event_id`, `day_date`, `term_curriculum_id`)
        REFERENCES `lesson_event` (`event_id`, `day_date`, `term_curriculum_id`),
    CONSTRAINT ck_day_change_1 CHECK ((action_code = 'ADD') = (original_placement_id IS NULL)),
    CONSTRAINT ck_day_change_2 CHECK ((action_code = 'CANCEL') = (content_placement_id IS NULL)),
    CONSTRAINT ck_day_change_3 CHECK ((action_code = 'CANCEL') = (display_kind IS NULL)),
    CONSTRAINT ck_day_change_4 CHECK ((event_id IS NOT NULL) = (COALESCE(display_kind, '') = 'EVENT')),
    CONSTRAINT ck_day_change_5 CHECK (action_code IN ('ADD', 'REPLACE', 'CANCEL')),
    CONSTRAINT ck_day_change_6 CHECK (display_kind IN ('NORMAL', 'EXAM', 'EVENT'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='日別時間割変更';
