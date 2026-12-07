-- 年度クラス（要件 2.2、3.1、12.1）
-- 複数の年度課程が同じクラスを参照できる。
CREATE TABLE `annual_class` (
    `class_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '年度クラスID',
    `year_no` SMALLINT UNSIGNED NOT NULL COMMENT '年度',
    `class_name` VARCHAR(100) NOT NULL COMMENT 'クラス名',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`class_id`),
    UNIQUE KEY uq_annual_class_1 (`class_id`, `year_no`),
    KEY ix_annual_class_1 (`year_no`, `class_name`),
    CONSTRAINT fk_annual_class_1 FOREIGN KEY (`year_no`)
        REFERENCES `school_year` (`year_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='年度クラス';
