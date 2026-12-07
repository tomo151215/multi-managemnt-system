-- 週時間割版（要件 4.2–4.3、7.2）
-- 同一学期課程の適用期間は重複不可。期間は学期内に収める。
CREATE TABLE `weekly_template` (
    `template_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '週時間割版ID',
    `term_curriculum_id` BIGINT UNSIGNED NOT NULL COMMENT '学期課程ID',
    `valid_from` DATE NOT NULL COMMENT '適用開始日',
    `valid_to` DATE NOT NULL COMMENT '適用終了日',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`template_id`),
    UNIQUE KEY uq_weekly_template_1 (`term_curriculum_id`, `valid_from`),
    UNIQUE KEY uq_weekly_template_2 (`template_id`, `term_curriculum_id`),
    CONSTRAINT fk_weekly_template_1 FOREIGN KEY (`term_curriculum_id`)
        REFERENCES `term_curriculum` (`term_curriculum_id`),
    CONSTRAINT ck_weekly_template_1 CHECK (valid_from <= valid_to)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='週時間割版';
