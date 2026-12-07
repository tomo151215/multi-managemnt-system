-- 選考の質問回答（selection_qa）
INSERT INTO selection_qa (selection_id, sort_no, question_text, answer_text)
SELECT selection_id,1,'取り組んだ課題を教えてください','授業での作業と結果を説明した。'
FROM selection_step WHERE state_code='DONE';
