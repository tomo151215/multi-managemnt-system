-- 学校年度（要件 2.2、3.1、12.1）
-- 4月1日の西暦をキーとする。末日は翌年3月31日。tr_school_year_ai が年度内の日付キーを同時に作成する。
CREATE TABLE `school_year` (
    `year_no` SMALLINT UNSIGNED NOT NULL COMMENT '年度',
    PRIMARY KEY (`year_no`),
    CONSTRAINT ck_school_year_1 CHECK (year_no BETWEEN 1000 AND 9998)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学校年度';
