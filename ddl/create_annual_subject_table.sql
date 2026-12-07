-- 年度課程別科目（要件 3.2、7.2、8.1）
-- 各学期のNULLは設定未完了、0は非開講、1は開講予定。開講予定の欠落を検出できる。
CREATE TABLE `annual_subject` (
    `curriculum_id` BIGINT UNSIGNED NOT NULL COMMENT '年度課程ID',
    `subject_id` BIGINT UNSIGNED NOT NULL COMMENT '科目ID',
    `subject_name` VARCHAR(150) NOT NULL DEFAULT '' COMMENT '当年度の科目名',
    `first_planned` TINYINT UNSIGNED NULL COMMENT '前期開講予定',
    `second_planned` TINYINT UNSIGNED NULL COMMENT '後期開講予定',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`curriculum_id`, `subject_id`),
    CONSTRAINT fk_annual_subject_1 FOREIGN KEY (`curriculum_id`)
        REFERENCES `annual_curriculum` (`curriculum_id`),
    CONSTRAINT fk_annual_subject_2 FOREIGN KEY (`subject_id`)
        REFERENCES `subject` (`subject_id`),
    CONSTRAINT ck_annual_subject_1 CHECK (first_planned IN (0,1) AND second_planned IN (0,1)),
    CONSTRAINT ck_annual_subject_2 CHECK (first_planned = 1 OR second_planned = 1 OR first_planned IS NULL OR second_planned IS NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='年度課程別科目';
