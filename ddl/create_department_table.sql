-- 学科（要件 2.2、3.1、12.1）
-- 複数コースを学科単位にまとめる。
CREATE TABLE `department` (
    `department_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '学科ID',
    `department_name` VARCHAR(120) NOT NULL COMMENT '学科名',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`department_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学科';
