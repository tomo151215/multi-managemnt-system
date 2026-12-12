-- コース（要件 2.2、3.1、12.1）
-- 所属学科を一つに定める。過年度の所属体系を変更する移管は別のコースとして登録する。
CREATE TABLE `course` (
    `course_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT 'コースID',
    `department_id` BIGINT UNSIGNED NOT NULL COMMENT '学科ID',
    `course_name` VARCHAR(120) NOT NULL COMMENT 'コース名',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`course_id`),
    CONSTRAINT fk_course_1 FOREIGN KEY (`department_id`)
        REFERENCES `department` (`department_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='コース';
