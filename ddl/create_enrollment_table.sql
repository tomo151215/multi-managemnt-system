-- 学期履修（要件 3.2、7.2、8.1）
-- 所属・科目の学期課程を一致させ、休学行への登録を拒否する。出欠・成績はこの本人キーを参照する。
CREATE TABLE `enrollment` (
    `offering_id` BIGINT UNSIGNED NOT NULL COMMENT '開講科目ID',
    `student_id` BIGINT UNSIGNED NOT NULL COMMENT '生徒ID',
    `term_curriculum_id` BIGINT UNSIGNED NOT NULL COMMENT '学期課程ID',
    `term_id` BIGINT UNSIGNED NOT NULL COMMENT '学期ID',
    `status_code` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'ENROLLED' COMMENT '履修時在籍区分',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`offering_id`, `student_id`),
    KEY ix_enrollment_1 (`student_id`, `term_id`, `offering_id`),
    CONSTRAINT fk_enrollment_1 FOREIGN KEY (`offering_id`, `term_curriculum_id`)
        REFERENCES `subject_offering` (`offering_id`, `term_curriculum_id`),
    CONSTRAINT fk_enrollment_2 FOREIGN KEY (`student_id`, `term_id`, `term_curriculum_id`, `status_code`)
        REFERENCES `student_membership` (`student_id`, `term_id`, `term_curriculum_id`, `status_code`),
    CONSTRAINT ck_enrollment_1 CHECK (status_code IN ('ENROLLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学期履修';
