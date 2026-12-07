-- 学校設定（要件 2.1–2.3、10.4、11.4）
-- 学校共通の1行。担当未設定を許容する。開校時間の短縮時は未来の予約を再検査する。
CREATE TABLE `school_setting` (
    `setting_id` TINYINT UNSIGNED NOT NULL COMMENT '学校設定ID',
    `school_name` VARCHAR(150) NOT NULL COMMENT '学校名',
    `opens_at` TIME NOT NULL COMMENT '平日開校時刻',
    `closes_at` TIME NOT NULL COMMENT '平日閉校時刻',
    `certificate_staff_id` BIGINT UNSIGNED NULL COMMENT '証明書担当教職員ID',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`setting_id`),
    CONSTRAINT fk_school_setting_1 FOREIGN KEY (`certificate_staff_id`)
        REFERENCES `staff` (`staff_id`),
    CONSTRAINT ck_school_setting_1 CHECK (setting_id = 1),
    CONSTRAINT ck_school_setting_2 CHECK (opens_at >= '00:00:00' AND opens_at < closes_at AND closes_at <= '24:00:00')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学校設定';
