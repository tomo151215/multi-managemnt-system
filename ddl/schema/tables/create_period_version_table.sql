-- 時限の版（要件 4.1、5、12.1）
-- 当日以前で直近の版を用いる。実施授業には時限名と開始・終了時刻を写す。
CREATE TABLE `period_version` (
    `period_id` BIGINT UNSIGNED NOT NULL COMMENT '時限ID',
    `valid_from` DATE NOT NULL COMMENT '適用開始日',
    `period_name` VARCHAR(80) NOT NULL COMMENT '時限名',
    `starts_at` TIME NOT NULL COMMENT '開始時刻',
    `ends_at` TIME NOT NULL COMMENT '終了時刻',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`period_id`, `valid_from`),
    CONSTRAINT fk_period_version_1 FOREIGN KEY (`period_id`)
        REFERENCES `school_period` (`period_id`),
    CONSTRAINT ck_period_version_1 CHECK (starts_at >= '00:00:00' AND starts_at < ends_at AND ends_at <= '24:00:00')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='時限の版';
