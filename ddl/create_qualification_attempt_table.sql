-- 資格受験・取得（要件 9）
-- 期限当日まで有効。合格確定時に現物確認・取得日・期限区分、有期限なら期限日を要求する。
CREATE TABLE `qualification_attempt` (
    `attempt_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '受験ID',
    `student_id` BIGINT UNSIGNED NOT NULL COMMENT '生徒ID',
    `qualification_id` BIGINT UNSIGNED NOT NULL COMMENT '資格ID',
    `attempt_no` INT UNSIGNED NOT NULL COMMENT '受験回',
    `exam_date` DATE NOT NULL COMMENT '受験日',
    `result_code` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '受験結果',
    `original_checked` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '現物確認済み',
    `acquired_on` DATE NULL COMMENT '取得日',
    `expiry_kind` VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '期限区分',
    `expires_on` DATE NULL COMMENT '有効期限日',
    `remarks` TEXT NULL COMMENT '備考',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`attempt_id`),
    UNIQUE KEY uq_qualification_attempt_1 (`student_id`, `qualification_id`, `attempt_no`),
    KEY ix_qualification_attempt_1 (`qualification_id`, `result_code`, `expires_on`),
    CONSTRAINT fk_qualification_attempt_1 FOREIGN KEY (`student_id`)
        REFERENCES `student` (`student_id`),
    CONSTRAINT fk_qualification_attempt_2 FOREIGN KEY (`qualification_id`)
        REFERENCES `qualification` (`qualification_id`),
    CONSTRAINT ck_qualification_attempt_1 CHECK (attempt_no > 0 AND original_checked IN (0,1)),
    CONSTRAINT ck_qualification_attempt_2 CHECK ((result_code <> 'PASSED' AND acquired_on IS NULL) OR (result_code = 'PASSED' AND original_checked = 1 AND acquired_on IS NOT NULL AND expiry_kind IS NOT NULL AND (expiry_kind <> 'LIMITED' OR expires_on IS NOT NULL))),
    CONSTRAINT ck_qualification_attempt_3 CHECK (expires_on IS NULL OR (expiry_kind IS NOT NULL AND expiry_kind = 'LIMITED')),
    CONSTRAINT ck_qualification_attempt_4 CHECK (acquired_on IS NULL OR acquired_on >= exam_date),
    CONSTRAINT ck_qualification_attempt_5 CHECK (expires_on IS NULL OR acquired_on IS NULL OR expires_on >= acquired_on),
    CONSTRAINT ck_qualification_attempt_6 CHECK (result_code IN ('PENDING', 'FAILED', 'PASSED')),
    CONSTRAINT ck_qualification_attempt_7 CHECK (expiry_kind IN ('LIMITED', 'UNLIMITED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='資格受験・取得';
