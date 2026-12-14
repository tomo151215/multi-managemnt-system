-- 授業実施枠（要件 4.1–4.4、5、6.3）
-- 科目・教員・教室は採用配置に固定。時間帯・名称・行事名は当時の値を保持する。
CREATE TABLE `lesson` (
    `lesson_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '授業ID',
    `day_date` DATE NOT NULL COMMENT '学校日',
    `term_curriculum_id` BIGINT UNSIGNED NOT NULL COMMENT '学期課程ID',
    `period_id` BIGINT UNSIGNED NOT NULL COMMENT '時限ID',
    `placement_id` BIGINT UNSIGNED NOT NULL COMMENT '採用配置ID',
    `offering_id` BIGINT UNSIGNED NOT NULL COMMENT '開講科目ID',
    `staff_id` BIGINT UNSIGNED NOT NULL COMMENT '担当教員ID',
    `room_id` BIGINT UNSIGNED NOT NULL COMMENT '教室ID',
    `layout_id` BIGINT UNSIGNED NULL COMMENT '座席表版ID',
    `change_id` BIGINT UNSIGNED NULL COMMENT '日別変更ID',
    `event_id` BIGINT UNSIGNED NULL COMMENT '行事ID',
    `lesson_kind` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '授業区分',
    `starts_at` TIME NOT NULL COMMENT '当時の開始時刻',
    `ends_at` TIME NOT NULL COMMENT '当時の終了時刻',
    `subject_name` VARCHAR(150) NOT NULL COMMENT '当時の科目名',
    `staff_name` VARCHAR(201) NOT NULL COMMENT '当時の教員名',
    `room_name` VARCHAR(120) NOT NULL COMMENT '当時の教室名',
    `period_name` VARCHAR(80) NOT NULL COMMENT '当時の時限名',
    `event_name` VARCHAR(180) NULL COMMENT '当時の行事名',
    `confirmed_at` DATETIME(6) NULL COMMENT '全員確定日時',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`lesson_id`),
    UNIQUE KEY uq_lesson_1 (`day_date`, `term_curriculum_id`, `period_id`, `placement_id`),
    UNIQUE KEY uq_lesson_2 (`lesson_id`, `offering_id`),
    UNIQUE KEY uq_lesson_3 (`lesson_id`, `layout_id`),
    KEY ix_lesson_1 (`staff_id`, `day_date`, `starts_at`),
    KEY ix_lesson_2 (`room_id`, `day_date`, `starts_at`),
    KEY ix_lesson_3 (`offering_id`, `day_date`),
    CONSTRAINT fk_lesson_1 FOREIGN KEY (`day_date`)
        REFERENCES `school_day` (`day_date`),
    CONSTRAINT fk_lesson_2 FOREIGN KEY (`period_id`)
        REFERENCES `school_period` (`period_id`),
    CONSTRAINT fk_lesson_3 FOREIGN KEY (`placement_id`, `term_curriculum_id`)
        REFERENCES `weekly_placement` (`placement_id`, `term_curriculum_id`),
    CONSTRAINT fk_lesson_4 FOREIGN KEY (`placement_id`, `offering_id`, `staff_id`, `room_id`)
        REFERENCES `weekly_placement` (`placement_id`, `offering_id`, `staff_id`, `room_id`),
    CONSTRAINT fk_lesson_5 FOREIGN KEY (`layout_id`, `room_id`)
        REFERENCES `seat_layout` (`layout_id`, `room_id`),
    CONSTRAINT fk_lesson_6 FOREIGN KEY (`change_id`, `day_date`, `term_curriculum_id`, `period_id`, `placement_id`)
        REFERENCES `day_change` (`change_id`, `day_date`, `term_curriculum_id`, `period_id`, `content_placement_id`),
    CONSTRAINT fk_lesson_7 FOREIGN KEY (`event_id`, `day_date`, `term_curriculum_id`)
        REFERENCES `lesson_event` (`event_id`, `day_date`, `term_curriculum_id`),
    CONSTRAINT ck_lesson_1 CHECK (starts_at < ends_at),
    CONSTRAINT ck_lesson_2 CHECK ((lesson_kind = 'EVENT') = (event_id IS NOT NULL)),
    CONSTRAINT ck_lesson_3 CHECK ((event_id IS NULL) = (event_name IS NULL)),
    CONSTRAINT ck_lesson_4 CHECK (confirmed_at IS NULL OR layout_id IS NOT NULL),
    CONSTRAINT ck_lesson_5 CHECK (lesson_kind IN ('NORMAL', 'HR', 'EXAM', 'EVENT'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='授業実施枠';
