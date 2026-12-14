-- 専用の検証DBを選択し、seed の全ファイルと verify/seed.sql を同じ接続で実行する。
-- SQLエラーで停止するバッチ入力を使用する。切断時は未確定の全行がロールバックされる。
SET NAMES utf8mb4;
SET time_zone = '+09:00';
SET SESSION TRANSACTION ISOLATION LEVEL READ COMMITTED;
SET @fixture_base = 20000000;
SET @as_of = DATE('2026-12-15');
-- 過年度の準備を当時の時計で再現する。業務制約・外部キーは通常どおり有効。
SET timestamp = UNIX_TIMESTAMP('2023-03-01 09:00:00');
START TRANSACTION;
CREATE TEMPORARY TABLE fixture_check (
    test_name VARCHAR(100) NOT NULL, ok TINYINT NULL
);
INSERT INTO fixture_check VALUES
    ('既存の学校設定・対象年度への上書き禁止',
     NOT EXISTS (SELECT 1 FROM account) AND
     NOT EXISTS (SELECT 1 FROM school_setting) AND
     NOT EXISTS (SELECT 1 FROM school_year WHERE year_no BETWEEN 2023 AND 2026));
CREATE TEMPORARY TABLE fixture_n (n INT UNSIGNED PRIMARY KEY);
INSERT INTO fixture_n
WITH RECURSIVE numbers(n) AS (
    SELECT 0 UNION ALL SELECT n + 1 FROM numbers WHERE n < 365
) SELECT n FROM numbers;

-- 1～30番が1年生、31～60番が2年生。各学年の各コースに5人。
-- 32番は2024年度後期に休学し、2025年度に1年次を再履修した。
CREATE TEMPORARY TABLE fixture_student (
    student_id BIGINT UNSIGNED PRIMARY KEY, cohort SMALLINT NOT NULL,
    course_no INT NOT NULL, seat_no INT NOT NULL
);
INSERT INTO fixture_student
SELECT @fixture_base+n+1, IF(n=31,2024,2026-n DIV 30), MOD(n DIV 5,6), MOD(n,5)
FROM fixture_n WHERE n<60;

-- 同学年・同学科の2コースが同一のクラス、担任、教室と座席表を使う。
-- 2024年度の再履修前の所属、2025年度の1年、2026年度の両学年。
CREATE TEMPORARY TABLE fixture_curriculum AS
SELECT @fixture_base+1+n AS curriculum_id, 2024+n DIV 12 AS year_no,
       MOD(n,6) AS course_no, 1+MOD(n DIV 6,2) AS grade_level,
       @fixture_base+1+12*(n DIV 12)+MOD(n,12) DIV 2 AS class_id,
       MOD(n,12) DIV 2 AS class_no
FROM fixture_n WHERE n=0 OR n BETWEEN 12 AND 17 OR n BETWEEN 24 AND 35;

CREATE TEMPORARY TABLE fixture_hash (
    account_type VARCHAR(7) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    serial_no INT UNSIGNED NOT NULL,
    password_hash CHAR(60) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
    PRIMARY KEY (account_type,serial_no),
    CHECK ((account_type='STUDENT' AND serial_no BETWEEN 1 AND 60)
        OR (account_type='STAFF' AND serial_no BETWEEN 1 AND 10))
);
