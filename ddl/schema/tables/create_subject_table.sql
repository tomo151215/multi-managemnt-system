-- 科目（要件 3.2、7.2、8.1）
-- 同一科目の集計キー。朝HRも履修・出欠の対象を持つ。
CREATE TABLE `subject` (
    `subject_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '科目ID',
    `subject_name` VARCHAR(150) NOT NULL COMMENT '科目名',
    `subject_kind` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '科目区分',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`subject_id`),
    UNIQUE KEY uq_subject_1 (`subject_id`, `subject_kind`),
    CONSTRAINT ck_subject_1 CHECK (subject_kind IN ('SUBJECT', 'HR'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='科目';
