-- カレンダー予定（要件 4.1、5、12.1）
-- 同日に学校独自の予定を複数登録可能。曜日・祝休日は school_calendar で計算する。表示予定だけで時間割や集計は変化しない。
CREATE TABLE `calendar_item` (
    `item_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '予定ID',
    `day_date` DATE NOT NULL COMMENT '学校日',
    `item_name` VARCHAR(180) NOT NULL COMMENT '予定名',
    `item_kind` VARCHAR(80) NOT NULL COMMENT '予定種別',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`item_id`),
    KEY ix_calendar_item_1 (`day_date`),
    CONSTRAINT fk_calendar_item_1 FOREIGN KEY (`day_date`)
        REFERENCES `school_day` (`day_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='カレンダー予定';
