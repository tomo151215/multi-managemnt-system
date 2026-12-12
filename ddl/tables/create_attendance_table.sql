-- 確定出欠（要件 5、6、7.1、11.2）
-- 対象者ごとに1件。訂正は現行値を更新する。全員そろった授業のみ実施済みとして集計する。
CREATE TABLE `attendance` (
    `lesson_id` BIGINT UNSIGNED NOT NULL COMMENT '授業ID',
    `student_id` BIGINT UNSIGNED NOT NULL COMMENT '生徒ID',
    `attendance_code` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '出欠区分',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`lesson_id`, `student_id`),
    KEY ix_attendance_1 (`student_id`, `lesson_id`),
    CONSTRAINT fk_attendance_1 FOREIGN KEY (`lesson_id`, `student_id`)
        REFERENCES `lesson_student` (`lesson_id`, `student_id`),
    CONSTRAINT ck_attendance_1 CHECK (attendance_code IN ('PRESENT', 'ABSENT', 'LATE', 'EARLY', 'EXCUSED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='確定出欠';
