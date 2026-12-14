-- 予測用授業週（要件 4.2–4.3、7.2）
-- 完全な週ごとに登録する。明示した休暇週は0、必要週の欠落は設定未完了。
CREATE TABLE `forecast_week` (
    `template_id` BIGINT UNSIGNED NOT NULL COMMENT '週時間割版ID',
    `week_start` DATE NOT NULL COMMENT '週開始日',
    `is_teaching` TINYINT UNSIGNED NOT NULL COMMENT '授業週',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`template_id`, `week_start`),
    CONSTRAINT fk_forecast_week_1 FOREIGN KEY (`template_id`)
        REFERENCES `weekly_template` (`template_id`),
    CONSTRAINT ck_forecast_week_1 CHECK (WEEKDAY(week_start) = 0 AND is_teaching IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='予測用授業週';
