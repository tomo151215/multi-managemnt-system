-- 学期（要件 2.2、3.1、12.1）
-- 1は前期、2は後期。年度をロックして順序と重なりを検査する。
CREATE TABLE `school_term` (
    `term_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '学期ID',
    `year_no` SMALLINT UNSIGNED NOT NULL COMMENT '年度',
    `term_no` TINYINT UNSIGNED NOT NULL COMMENT '学期番号',
    `starts_on` DATE NOT NULL COMMENT '開始日',
    `ends_on` DATE NOT NULL COMMENT '終了日',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`term_id`),
    UNIQUE KEY uq_school_term_1 (`year_no`, `term_no`),
    UNIQUE KEY uq_school_term_2 (`term_id`, `year_no`),
    CONSTRAINT fk_school_term_1 FOREIGN KEY (`year_no`)
        REFERENCES `school_year` (`year_no`),
    CONSTRAINT ck_school_term_1 CHECK (term_no IN (1, 2)),
    CONSTRAINT ck_school_term_2 CHECK (starts_on <= ends_on),
    CONSTRAINT ck_school_term_3 CHECK (YEAR(DATE_SUB(starts_on, INTERVAL 3 MONTH)) = year_no AND YEAR(DATE_SUB(ends_on, INTERVAL 3 MONTH)) = year_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学期';
