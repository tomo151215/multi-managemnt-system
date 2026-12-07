-- 学期開講科目（要件 3.2、7.2、8.1）
-- 開講は同一学期課程・年度科目で1件。全コースの朝HRは必修とする。
CREATE TABLE `subject_offering` (
    `offering_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '開講科目ID',
    `term_curriculum_id` BIGINT UNSIGNED NOT NULL COMMENT '学期課程ID',
    `curriculum_id` BIGINT UNSIGNED NOT NULL COMMENT '年度課程ID',
    `subject_id` BIGINT UNSIGNED NOT NULL COMMENT '科目ID',
    `subject_kind` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '科目区分',
    `requirement` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '必選区分',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`offering_id`),
    UNIQUE KEY uq_subject_offering_1 (`term_curriculum_id`, `subject_id`),
    UNIQUE KEY uq_subject_offering_2 (`offering_id`, `term_curriculum_id`),
    UNIQUE KEY uq_subject_offering_3 (`offering_id`, `subject_kind`),
    UNIQUE KEY uq_subject_offering_4 (`offering_id`, `curriculum_id`),
    CONSTRAINT fk_subject_offering_1 FOREIGN KEY (`term_curriculum_id`, `curriculum_id`)
        REFERENCES `term_curriculum` (`term_curriculum_id`, `curriculum_id`),
    CONSTRAINT fk_subject_offering_2 FOREIGN KEY (`curriculum_id`, `subject_id`)
        REFERENCES `annual_subject` (`curriculum_id`, `subject_id`),
    CONSTRAINT fk_subject_offering_3 FOREIGN KEY (`subject_id`, `subject_kind`)
        REFERENCES `subject` (`subject_id`, `subject_kind`),
    CONSTRAINT ck_subject_offering_1 CHECK (subject_kind <> 'HR' OR requirement = 'REQUIRED'),
    CONSTRAINT ck_subject_offering_2 CHECK (subject_kind IN ('SUBJECT', 'HR')),
    CONSTRAINT ck_subject_offering_3 CHECK (requirement IN ('REQUIRED', 'ELECTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学期開講科目';
