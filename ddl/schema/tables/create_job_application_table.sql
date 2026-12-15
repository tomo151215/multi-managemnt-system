-- 応募案件（要件 10.1–10.3）
-- 生徒とリクエストIDで二重送信を検出する。別リクエストの同一企業への再応募を許容する。
CREATE TABLE `job_application` (
    `application_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '応募ID',
    `student_id` BIGINT UNSIGNED NOT NULL COMMENT '生徒ID',
    `company_id` BIGINT UNSIGNED NOT NULL COMMENT '企業ID',
    `office_id` BIGINT UNSIGNED NULL COMMENT '応募先事業所ID',
    `request_token` BINARY(16) NOT NULL COMMENT '作成リクエストID',
    `opened_on` DATE NOT NULL COMMENT '案件作成日',
    `memo` TEXT NULL COMMENT '企業別メモ',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`application_id`),
    UNIQUE KEY uq_job_application_1 (`student_id`, `request_token`),
    KEY ix_job_application_1 (`student_id`, `company_id`),
    KEY ix_job_application_2 (`company_id`, `opened_on`),
    KEY ix_application_office (`company_id`, `office_id`),
    CONSTRAINT fk_application_office FOREIGN KEY (`company_id`, `office_id`)
        REFERENCES `company_office` (`company_id`, `office_id`),
    CONSTRAINT fk_job_application_1 FOREIGN KEY (`student_id`)
        REFERENCES `student` (`student_id`),
    CONSTRAINT fk_job_application_2 FOREIGN KEY (`company_id`)
        REFERENCES `company` (`company_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='応募案件';
