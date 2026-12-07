-- 選考の質問回答（要件 10.1–10.3）
-- 個別の選考に従属し、本人と教職員だけが閲覧する。
CREATE TABLE `selection_qa` (
    `qa_id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '質問回答ID',
    `selection_id` BIGINT UNSIGNED NOT NULL COMMENT '選考ID',
    `sort_no` INT UNSIGNED NOT NULL COMMENT '表示順',
    `question_text` TEXT NOT NULL COMMENT '質問',
    `answer_text` TEXT NULL COMMENT '回答',
    `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新版番号。比較更新時に1加算',
    PRIMARY KEY (`qa_id`),
    UNIQUE KEY uq_selection_qa_1 (`selection_id`, `sort_no`),
    CONSTRAINT fk_selection_qa_1 FOREIGN KEY (`selection_id`)
        REFERENCES `selection_step` (`selection_id`) ON DELETE CASCADE,
    CONSTRAINT ck_selection_qa_1 CHECK (sort_no > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='選考の質問回答';
