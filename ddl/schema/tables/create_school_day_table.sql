-- 学校日キー・学校独自の例外（要件 4.1、5、12.1）
-- 日付キーを年度ごとに自動作成。例外未指定時の開校状態は school_calendar で計算する。
CREATE TABLE `school_day` (
    `day_date` DATE NOT NULL COMMENT '学校日',
    `year_no` SMALLINT UNSIGNED NOT NULL COMMENT '年度',
    `override_kind` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '学校独自の開校状態。NULLは自動判定',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`day_date`),
    KEY ix_school_day_1 (`year_no`, `override_kind`, `day_date`),
    CONSTRAINT fk_school_day_1 FOREIGN KEY (`year_no`)
        REFERENCES `school_year` (`year_no`),
    CONSTRAINT ck_school_day_1 CHECK (YEAR(DATE_SUB(day_date, INTERVAL 3 MONTH)) = year_no),
    CONSTRAINT ck_school_day_2 CHECK (override_kind IN ('OPEN', 'HOLIDAY', 'CLOSED', 'VACATION'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学校日キー・学校独自の例外';
