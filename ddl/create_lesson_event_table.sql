-- 課程別の時間割行事（要件 4.1–4.4、5、6.3）
-- 1日・1課程の行事に複数の対象時限を結び、参加実績は授業の出欠に一本化する。
CREATE TABLE `lesson_event` (
    `event_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '行事ID',
    `day_date` DATE NOT NULL COMMENT '学校日',
    `term_curriculum_id` BIGINT UNSIGNED NOT NULL COMMENT '学期課程ID',
    `event_name` VARCHAR(180) NOT NULL COMMENT '行事表示名',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`event_id`),
    UNIQUE KEY uq_lesson_event_1 (`event_id`, `day_date`, `term_curriculum_id`),
    KEY ix_lesson_event_1 (`day_date`, `term_curriculum_id`),
    CONSTRAINT fk_lesson_event_1 FOREIGN KEY (`day_date`)
        REFERENCES `school_day` (`day_date`),
    CONSTRAINT fk_lesson_event_2 FOREIGN KEY (`term_curriculum_id`)
        REFERENCES `term_curriculum` (`term_curriculum_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='課程別の時間割行事';
