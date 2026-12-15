-- 企業事業所（要件 10.1–10.3）
-- 企業の実在する事業所を記録する。
CREATE TABLE `company_office` (
    `office_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '事業所ID',
    `company_id` BIGINT UNSIGNED NOT NULL COMMENT '企業ID',
    `office_name` VARCHAR(180) NOT NULL COMMENT '事業所名',
    `prefecture` VARCHAR(20) NOT NULL COMMENT '都道府県',
    `address` VARCHAR(500) NOT NULL COMMENT '所在地',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`office_id`),
    UNIQUE KEY uq_company_office_owner (`company_id`, `office_id`),
    KEY ix_company_office_1 (`company_id`, `prefecture`),
    CONSTRAINT fk_company_office_1 FOREIGN KEY (`company_id`)
        REFERENCES `company` (`company_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='企業事業所';
