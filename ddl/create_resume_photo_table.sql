-- 履歴書写真（要件 11.1–11.4）
-- 保存時に実ファイルの形式・容量と所有者を検証する。履歴書から所有生徒を含むキーで参照する。
CREATE TABLE `resume_photo` (
    `photo_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '履歴書写真ID',
    `student_id` BIGINT UNSIGNED NOT NULL COMMENT '所有生徒ID',
    `storage_key` VARCHAR(500) NOT NULL COMMENT '保存キー',
    `media_type` VARCHAR(100) NOT NULL COMMENT '画像形式',
    `byte_size` BIGINT UNSIGNED NOT NULL COMMENT 'ファイルサイズ',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`photo_id`),
    UNIQUE KEY uq_resume_photo_1 (`photo_id`, `student_id`),
    UNIQUE KEY uq_resume_photo_2 (`storage_key`),
    CONSTRAINT fk_resume_photo_1 FOREIGN KEY (`student_id`)
        REFERENCES `student` (`student_id`),
    CONSTRAINT ck_resume_photo_1 CHECK (byte_size > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='履歴書写真';
