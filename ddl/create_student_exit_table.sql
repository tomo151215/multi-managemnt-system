-- 卒業・退学（要件 2.2、3.1、12.1）
-- 卒業・退学当日の手動停止と、その日を基準にした在籍者抽出に使う。
CREATE TABLE `student_exit` (
    `student_id` BIGINT UNSIGNED NOT NULL COMMENT '生徒ID',
    `exit_on` DATE NOT NULL COMMENT '卒業退学日',
    `exit_kind` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '異動区分',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`student_id`),
    KEY ix_student_exit_1 (`exit_on`),
    CONSTRAINT fk_student_exit_1 FOREIGN KEY (`student_id`)
        REFERENCES `student` (`student_id`),
    CONSTRAINT ck_student_exit_1 CHECK (exit_kind IN ('GRADUATED', 'WITHDRAWN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='卒業・退学';
