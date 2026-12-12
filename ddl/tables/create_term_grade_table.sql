-- 学期評価点（要件 8.1–8.2、11.2）
-- 行なしは未入力。保存した0点も保持する。公開日時NULLは非公開。朝HRへの成績登録は外部キーで拒否する。
CREATE TABLE `term_grade` (
    `offering_id` BIGINT UNSIGNED NOT NULL COMMENT '開講科目ID',
    `student_id` BIGINT UNSIGNED NOT NULL COMMENT '生徒ID',
    `subject_kind` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'SUBJECT' COMMENT '評価対象区分',
    `score` DECIMAL(33,30) NOT NULL COMMENT '評価点',
    `published_at` DATETIME(6) NULL COMMENT '公開日時',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`offering_id`, `student_id`),
    KEY ix_term_grade_1 (`student_id`, `offering_id`),
    KEY ix_term_grade_2 (`offering_id`, `score`),
    CONSTRAINT fk_term_grade_1 FOREIGN KEY (`offering_id`, `student_id`)
        REFERENCES `enrollment` (`offering_id`, `student_id`),
    CONSTRAINT fk_term_grade_2 FOREIGN KEY (`offering_id`, `subject_kind`)
        REFERENCES `subject_offering` (`offering_id`, `subject_kind`),
    CONSTRAINT ck_term_grade_1 CHECK (score BETWEEN 0 AND 100),
    CONSTRAINT ck_term_grade_2 CHECK (subject_kind IN ('SUBJECT'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学期評価点';
