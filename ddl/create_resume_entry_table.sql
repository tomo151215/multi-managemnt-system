-- 履歴書経歴明細（要件 11.1–11.4）
-- 任意の経歴行を表示順で保持する。資格欄を編集しても学校の取得記録は変えない。
CREATE TABLE `resume_entry` (
    `entry_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '経歴明細ID',
    `resume_id` BIGINT UNSIGNED NOT NULL COMMENT '履歴書ID',
    `sort_no` INT UNSIGNED NOT NULL COMMENT '表示順',
    `entry_kind` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '経歴区分',
    `entry_year` SMALLINT UNSIGNED NULL COMMENT '記載年',
    `entry_month` TINYINT UNSIGNED NULL COMMENT '記載月',
    `entry_text` TEXT NULL COMMENT '経歴内容',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`entry_id`),
    UNIQUE KEY uq_resume_entry_1 (`resume_id`, `sort_no`),
    CONSTRAINT fk_resume_entry_1 FOREIGN KEY (`resume_id`)
        REFERENCES `resume` (`resume_id`) ON DELETE CASCADE,
    CONSTRAINT ck_resume_entry_1 CHECK (sort_no > 0),
    CONSTRAINT ck_resume_entry_2 CHECK (entry_month BETWEEN 1 AND 12),
    CONSTRAINT ck_resume_entry_3 CHECK (entry_kind IN ('EDUCATION', 'WORK', 'QUALIFICATION', 'OTHER'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='履歴書経歴明細';
