-- 履歴書（要件 11.1–11.4）
-- 途中保存を許容する。本人写真・記載日・連絡先などの必須判定とA3横見開き1枚への収まりはPDF出力時に行う。
CREATE TABLE `resume` (
    `resume_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '履歴書ID',
    `student_id` BIGINT UNSIGNED NOT NULL COMMENT '所有生徒ID',
    `title` VARCHAR(180) NOT NULL COMMENT 'タイトル',
    `written_on` DATE NULL COMMENT '記載日',
    `full_name` VARCHAR(201) NULL COMMENT '氏名',
    `name_kana` VARCHAR(201) NULL COMMENT 'ふりがな',
    `birth_date` DATE NULL COMMENT '生年月日',
    `gender` VARCHAR(20) NULL COMMENT '性別',
    `postal_code` VARCHAR(12) NULL COMMENT '郵便番号',
    `address` VARCHAR(500) NULL COMMENT '住所',
    `address_kana` VARCHAR(500) NULL COMMENT '住所ふりがな',
    `phone` VARCHAR(30) NULL COMMENT '電話番号',
    `email` VARCHAR(254) NULL COMMENT '連絡先メール',
    `photo_id` BIGINT UNSIGNED NULL COMMENT '履歴書写真ID',
    `motivation` TEXT NULL COMMENT '志望動機',
    `self_pr` TEXT NULL COMMENT '自己PR',
    `preferences` TEXT NULL COMMENT '本人希望',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`resume_id`),
    KEY ix_resume_1 (`student_id`, `title`),
    CONSTRAINT fk_resume_1 FOREIGN KEY (`student_id`)
        REFERENCES `student` (`student_id`),
    CONSTRAINT fk_resume_2 FOREIGN KEY (`photo_id`, `student_id`)
        REFERENCES `resume_photo` (`photo_id`, `student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='履歴書';
