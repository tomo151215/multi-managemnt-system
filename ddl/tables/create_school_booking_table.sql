-- 校内会場予約（要件 4.1、10.4）
-- 選考自体を主キーとして共有・重複予約を防ぐ。利用者は選考の応募案件から特定する。
CREATE TABLE `school_booking` (
    `selection_id` BIGINT UNSIGNED NOT NULL COMMENT '選考ID',
    `venue_code` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'SCHOOL' COMMENT '会場区分',
    `room_id` BIGINT UNSIGNED NOT NULL COMMENT '選考用教室ID',
    `room_use` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'SELECTION' COMMENT '教室用途',
    `day_date` DATE NOT NULL COMMENT '学校日',
    `starts_at` TIME NOT NULL COMMENT '予約開始時刻',
    `ends_at` TIME NOT NULL COMMENT '予約終了時刻',
    `booked_by` BIGINT UNSIGNED NOT NULL COMMENT '予約操作者アカウントID',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`selection_id`),
    KEY ix_school_booking_1 (`room_id`, `day_date`, `starts_at`),
    KEY ix_school_booking_2 (`day_date`, `starts_at`),
    CONSTRAINT fk_school_booking_1 FOREIGN KEY (`selection_id`, `venue_code`)
        REFERENCES `selection_step` (`selection_id`, `venue_code`) ON DELETE CASCADE,
    CONSTRAINT fk_school_booking_2 FOREIGN KEY (`room_id`, `room_use`)
        REFERENCES `room` (`room_id`, `room_use`),
    CONSTRAINT fk_school_booking_3 FOREIGN KEY (`day_date`)
        REFERENCES `school_day` (`day_date`),
    CONSTRAINT fk_school_booking_4 FOREIGN KEY (`booked_by`)
        REFERENCES `account` (`account_id`),
    CONSTRAINT ck_school_booking_1 CHECK (WEEKDAY(day_date) < 5),
    CONSTRAINT ck_school_booking_2 CHECK (starts_at >= '00:00:00' AND starts_at < ends_at AND ends_at < '24:00:00'),
    CONSTRAINT ck_school_booking_3 CHECK (SECOND(starts_at) = 0 AND SECOND(ends_at) = 0),
    CONSTRAINT ck_school_booking_4 CHECK (venue_code IN ('SCHOOL')),
    CONSTRAINT ck_school_booking_5 CHECK (room_use IN ('SELECTION'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='校内会場予約';
