-- 応募進捗履歴（要件 10.1–10.3）
-- 履歴なしは検討中。最新行が現在状態。内々定・内定は応募ID単位で累計する。
CREATE TABLE `application_progress` (
    `application_id` BIGINT UNSIGNED NOT NULL COMMENT '応募ID',
    `sequence_no` INT UNSIGNED NOT NULL COMMENT '記録順',
    `progress_code` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '応募全体状態',
    `recorded_at` DATETIME(6) NOT NULL COMMENT '記録日時',
    `selection_id` BIGINT UNSIGNED NULL COMMENT '根拠選考ID',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`application_id`, `sequence_no`),
    KEY ix_application_progress_1 (`progress_code`, `application_id`),
    CONSTRAINT fk_application_progress_1 FOREIGN KEY (`application_id`)
        REFERENCES `job_application` (`application_id`),
    CONSTRAINT fk_application_progress_2 FOREIGN KEY (`selection_id`, `application_id`)
        REFERENCES `selection_step` (`selection_id`, `application_id`),
    CONSTRAINT ck_application_progress_1 CHECK (sequence_no > 0),
    CONSTRAINT ck_application_progress_2 CHECK (progress_code IN ('APPLIED', 'SELECTING', 'INFORMAL_OFFER', 'OFFER', 'REJECTED', 'WITHDRAWN', 'CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='応募進捗履歴';
