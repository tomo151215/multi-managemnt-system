-- 担任割当履歴（要件 2.2、3.1、12.1）
-- 交代日から次の交代日の前日まで有効。先頭の割当から年度末まで空白・重複を作らない。
CREATE TABLE `homeroom_assignment` (
    `class_id` BIGINT UNSIGNED NOT NULL COMMENT '年度クラスID',
    `starts_on` DATE NOT NULL COMMENT '交代日',
    `staff_id` BIGINT UNSIGNED NOT NULL COMMENT '担任教職員ID',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`class_id`, `starts_on`),
    KEY ix_homeroom_assignment_1 (`staff_id`, `starts_on`),
    CONSTRAINT fk_homeroom_assignment_1 FOREIGN KEY (`class_id`)
        REFERENCES `annual_class` (`class_id`),
    CONSTRAINT fk_homeroom_assignment_2 FOREIGN KEY (`staff_id`)
        REFERENCES `staff` (`staff_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='担任割当履歴';
