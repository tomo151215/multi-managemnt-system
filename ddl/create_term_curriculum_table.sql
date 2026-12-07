-- 学期教育課程（要件 2.2、3.1、12.1）
-- 共通の年度を通して学期と課程を照合する。設定済みは対象と設定内容を検証した時点で記録する。
CREATE TABLE `term_curriculum` (
    `term_curriculum_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '学期課程ID',
    `curriculum_id` BIGINT UNSIGNED NOT NULL COMMENT '年度課程ID',
    `term_id` BIGINT UNSIGNED NOT NULL COMMENT '学期ID',
    `year_no` SMALLINT UNSIGNED NOT NULL COMMENT '年度',
    `enrollment_ready` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '履修設定済み',
    `timetable_ready` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '時間割設定済み',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`term_curriculum_id`),
    UNIQUE KEY uq_term_curriculum_1 (`curriculum_id`, `term_id`),
    UNIQUE KEY uq_term_curriculum_2 (`term_curriculum_id`, `curriculum_id`),
    UNIQUE KEY uq_term_curriculum_3 (`term_curriculum_id`, `term_id`),
    CONSTRAINT fk_term_curriculum_1 FOREIGN KEY (`curriculum_id`, `year_no`)
        REFERENCES `annual_curriculum` (`curriculum_id`, `year_no`),
    CONSTRAINT fk_term_curriculum_2 FOREIGN KEY (`term_id`, `year_no`)
        REFERENCES `school_term` (`term_id`, `year_no`),
    CONSTRAINT ck_term_curriculum_1 CHECK (enrollment_ready IN (0,1) AND timetable_ready IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学期教育課程';
