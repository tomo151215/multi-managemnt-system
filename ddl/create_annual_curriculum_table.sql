-- 年度教育課程（要件 2.2、3.1、12.1）
-- 年度・コース・学年を一意とし分割を防ぐ。作成時の学科・コース・クラス名を年度帳票に用いる。
CREATE TABLE `annual_curriculum` (
    `curriculum_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '年度課程ID',
    `year_no` SMALLINT UNSIGNED NOT NULL COMMENT '年度',
    `course_id` BIGINT UNSIGNED NOT NULL COMMENT 'コースID',
    `grade_level` SMALLINT UNSIGNED NOT NULL COMMENT '学年',
    `class_id` BIGINT UNSIGNED NOT NULL COMMENT '年度クラスID',
    `department_id` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '当年度の学科ID',
    `department_name` VARCHAR(120) NOT NULL DEFAULT '' COMMENT '当年度の学科名',
    `course_name` VARCHAR(120) NOT NULL DEFAULT '' COMMENT '当年度のコース名',
    `class_name` VARCHAR(100) NOT NULL DEFAULT '' COMMENT '当年度のクラス名',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`curriculum_id`),
    UNIQUE KEY uq_annual_curriculum_1 (`year_no`, `course_id`, `grade_level`),
    UNIQUE KEY uq_annual_curriculum_2 (`curriculum_id`, `year_no`),
    UNIQUE KEY uq_annual_curriculum_3 (`curriculum_id`, `class_id`),
    CONSTRAINT fk_annual_curriculum_1 FOREIGN KEY (`course_id`)
        REFERENCES `course` (`course_id`),
    CONSTRAINT fk_annual_curriculum_2 FOREIGN KEY (`class_id`, `year_no`)
        REFERENCES `annual_class` (`class_id`, `year_no`),
    CONSTRAINT fk_annual_curriculum_3 FOREIGN KEY (`department_id`)
        REFERENCES `department` (`department_id`),
    CONSTRAINT ck_annual_curriculum_1 CHECK (grade_level > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='年度教育課程';
