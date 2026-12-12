-- 時限別の事前連絡（要件 5、6、7.1、11.2）
-- 時限指定の親にだけ追加できる。範囲の差し替えは親子を同じトランザクションで更新する。
CREATE TABLE `notice_period` (
    `student_id` BIGINT UNSIGNED NOT NULL COMMENT '生徒ID',
    `day_date` DATE NOT NULL COMMENT '学校日',
    `period_id` BIGINT UNSIGNED NOT NULL COMMENT '時限ID',
    `scope_code` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'PERIOD' COMMENT '連絡範囲',
    `notice_code` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '事前連絡区分',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`student_id`, `day_date`, `period_id`),
    CONSTRAINT fk_notice_period_1 FOREIGN KEY (`student_id`, `day_date`, `scope_code`)
        REFERENCES `notice_day` (`student_id`, `day_date`, `scope_code`),
    CONSTRAINT fk_notice_period_2 FOREIGN KEY (`period_id`)
        REFERENCES `school_period` (`period_id`),
    CONSTRAINT ck_notice_period_1 CHECK (scope_code IN ('PERIOD')),
    CONSTRAINT ck_notice_period_2 CHECK (notice_code IN ('ABSENT', 'LATE', 'EARLY', 'EXCUSED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='時限別の事前連絡';
