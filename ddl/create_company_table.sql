-- 企業（要件 10.1–10.3）
-- 複数の応募と事業所から参照する共有マスター。
CREATE TABLE `company` (
    `company_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '企業ID',
    `company_name` VARCHAR(180) NOT NULL COMMENT '企業名',
    `name_kana` VARCHAR(180) NOT NULL COMMENT '企業名ふりがな',
    `website` VARCHAR(500) NULL COMMENT 'ウェブサイト',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`company_id`),
    KEY ix_company_1 (`name_kana`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='企業';
