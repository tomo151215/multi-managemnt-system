-- 年間日程の日（要件 4.1、5、12.1）
-- 日付が学校日の識別子。1日に開校状態は1件だけ存在する。
CREATE TABLE `school_day` (
    `day_date` DATE NOT NULL COMMENT '学校日',
    `year_no` SMALLINT UNSIGNED NOT NULL COMMENT '年度',
    `day_kind` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '開校状態',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`day_date`),
    KEY ix_school_day_1 (`year_no`, `day_kind`, `day_date`),
    CONSTRAINT fk_school_day_1 FOREIGN KEY (`year_no`)
        REFERENCES `school_year` (`year_no`),
    CONSTRAINT ck_school_day_1 CHECK (YEAR(DATE_SUB(day_date, INTERVAL 3 MONTH)) = year_no),
    CONSTRAINT ck_school_day_2 CHECK (day_kind IN ('OPEN', 'HOLIDAY', 'CLOSED', 'VACATION'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='年間日程の日';
