-- 授業出欠対象者（要件 5、6、7.1、11.2）
-- 履修者の名簿を保存する。席の未割当は3列をNULLとし、出欠対象には含める。
CREATE TABLE `lesson_student` (
    `lesson_id` BIGINT UNSIGNED NOT NULL COMMENT '授業ID',
    `student_id` BIGINT UNSIGNED NOT NULL COMMENT '生徒ID',
    `offering_id` BIGINT UNSIGNED NOT NULL COMMENT '開講科目ID',
    `layout_id` BIGINT UNSIGNED NULL COMMENT '当時の座席表版ID',
    `row_no` SMALLINT UNSIGNED NULL COMMENT '当時の座席行',
    `col_no` SMALLINT UNSIGNED NULL COMMENT '当時の座席列',
    `seat_usable` TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '利用可能',
    PRIMARY KEY (`lesson_id`, `student_id`),
    UNIQUE KEY uq_lesson_student_1 (`lesson_id`, `row_no`, `col_no`),
    KEY ix_lesson_student_1 (`student_id`, `lesson_id`),
    CONSTRAINT fk_lesson_student_1 FOREIGN KEY (`lesson_id`, `offering_id`)
        REFERENCES `lesson` (`lesson_id`, `offering_id`),
    CONSTRAINT fk_lesson_student_2 FOREIGN KEY (`offering_id`, `student_id`)
        REFERENCES `enrollment` (`offering_id`, `student_id`),
    CONSTRAINT fk_lesson_student_3 FOREIGN KEY (`lesson_id`, `layout_id`)
        REFERENCES `lesson` (`lesson_id`, `layout_id`),
    CONSTRAINT fk_lesson_student_4 FOREIGN KEY (`layout_id`, `row_no`, `col_no`, `seat_usable`)
        REFERENCES `seat_position` (`layout_id`, `row_no`, `col_no`, `is_usable`),
    CONSTRAINT ck_lesson_student_1 CHECK (seat_usable = 1),
    CONSTRAINT ck_lesson_student_2 CHECK ((layout_id IS NULL) = (row_no IS NULL) AND (row_no IS NULL) = (col_no IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='授業出欠対象者';
