-- 学校共通時限（要件 4.1、5、12.1）
-- 共通時限の同一性を表す。時刻の改定後も事前連絡の指定先を維持する。
CREATE TABLE `school_period` (
    `period_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '時限ID',
    `period_no` SMALLINT UNSIGNED NOT NULL COMMENT '時限番号',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`period_id`),
    UNIQUE KEY uq_school_period_1 (`period_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学校共通時限';
