-- 資格名称（要件 9）
-- 教職員が管理する資格の名称一覧。
CREATE TABLE `qualification` (
    `qualification_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '資格ID',
    `qualification_name` VARCHAR(200) NOT NULL COMMENT '資格名',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`qualification_id`),
    KEY ix_qualification_1 (`qualification_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='資格名称';
