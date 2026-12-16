-- 現行学校暦への移行後に実行する。書込みを停止し、バックアップ後に ddl/ から
-- 対象DBを選択した mysql クライアントで SOURCE migrations/upgrade_lesson_rules.sql
-- DDLは暗黙コミット。授業・出欠の既存行は変更しない。適用後に下の件数を確認する。
SET NAMES utf8mb4;
DROP PROCEDURE IF EXISTS check_lesson_day;
DROP TRIGGER IF EXISTS tr_lesson_bi;
DROP TRIGGER IF EXISTS tr_lesson_bu;
DROP PROCEDURE IF EXISTS check_weekly_timetable;
SOURCE schema/lesson_rules.sql
SOURCE schema/lesson_insert.sql
SELECT COUNT(*) AS exit_day_roster_review
FROM lesson_student r JOIN lesson l USING(lesson_id) JOIN student_exit x USING(student_id)
WHERE l.day_date>=x.exit_on AND l.confirmed_at IS NULL;
