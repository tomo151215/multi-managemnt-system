-- 専用の検証DBを選択し、全ファイルを同じmysql接続で番号順に実行する。
-- SQLエラーで停止するバッチ入力を使用する。切断時は未確定の全行がロールバックされる。
SET NAMES utf8mb4;
SET time_zone = '+09:00';
SET SESSION TRANSACTION ISOLATION LEVEL READ COMMITTED;
SET @fixture_base = 20000000;
SET @as_of = DATE('2026-03-31');
-- 過年度の準備を当時の時計で再現する。業務制約・外部キーは通常どおり有効。
SET timestamp = UNIX_TIMESTAMP('2015-03-02 09:00:00');
START TRANSACTION;
CREATE TEMPORARY TABLE fixture_check (
    test_name VARCHAR(100) NOT NULL, ok TINYINT NOT NULL,
    CONSTRAINT fixture_assertion CHECK (ok = 1)
);
INSERT INTO fixture_check VALUES
    ('既存の学校設定・対象年度への上書き禁止',
     NOT EXISTS (SELECT 1 FROM school_setting) AND
     NOT EXISTS (SELECT 1 FROM school_year WHERE year_no BETWEEN 2016 AND 2025));
CREATE TEMPORARY TABLE fixture_n (n INT UNSIGNED PRIMARY KEY);
INSERT INTO fixture_n
WITH RECURSIVE numbers(n) AS (
    SELECT 0 UNION ALL SELECT n + 1 FROM numbers WHERE n < 999
) SELECT n FROM numbers;
-- 前年度入学の2年生から最終年度の1年生まで、11入学年度×4コース×16人。
CREATE TEMPORARY TABLE fixture_student (
    student_id BIGINT UNSIGNED PRIMARY KEY, cohort SMALLINT NOT NULL,
    course_no INT NOT NULL, seat_no INT NOT NULL
);
INSERT INTO fixture_student
SELECT @fixture_base + n + 1, 2015 + (n DIV 64), MOD(n DIV 16,4), MOD(n,16)
FROM fixture_n WHERE n < 704;
CREATE TEMPORARY TABLE fixture_curriculum AS
SELECT @fixture_base + n + 1 AS curriculum_id, 2016 + (n DIV 8) AS year_no,
       MOD(n,4) AS course_no, 1 + MOD(n DIV 4,2) AS grade_level,
       @fixture_base + n + 1 AS class_id
FROM fixture_n WHERE n < 80;
