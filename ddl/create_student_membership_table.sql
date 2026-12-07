-- 生徒学期所属（要件 2.2、3.1、12.1）
-- 同一生徒の同一学期の所属は1件。休学中の所属は残し、履修の親は在籍行に限定する。
CREATE TABLE `student_membership` (
    `student_id` BIGINT UNSIGNED NOT NULL COMMENT '生徒ID',
    `term_id` BIGINT UNSIGNED NOT NULL COMMENT '学期ID',
    `term_curriculum_id` BIGINT UNSIGNED NOT NULL COMMENT '学期課程ID',
    `status_code` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '在籍区分',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`student_id`, `term_id`),
    UNIQUE KEY uq_student_membership_1 (`student_id`, `term_id`, `term_curriculum_id`, `status_code`),
    KEY ix_student_membership_1 (`term_curriculum_id`, `status_code`, `student_id`),
    CONSTRAINT fk_student_membership_1 FOREIGN KEY (`student_id`)
        REFERENCES `student` (`student_id`),
    CONSTRAINT fk_student_membership_2 FOREIGN KEY (`term_curriculum_id`, `term_id`)
        REFERENCES `term_curriculum` (`term_curriculum_id`, `term_id`),
    CONSTRAINT ck_student_membership_1 CHECK (status_code IN ('ENROLLED', 'LEAVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='生徒学期所属';
