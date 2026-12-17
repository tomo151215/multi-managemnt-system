-- 初期状態の一時DB専用。採番値は ROLLBACK で戻らないため、手動テスト先では実行しない。
SET NAMES utf8mb4;
SET time_zone = '+09:00';
CREATE TEMPORARY TABLE registration_check (ok BOOLEAN NOT NULL CHECK (ok = 1));
START TRANSACTION;

INSERT INTO school_setting (setting_id, school_name, opens_at, closes_at)
VALUES (1, '登録確認用', '08:00', '18:00');
SET @teacher = (SELECT staff_id FROM staff);
UPDATE school_setting SET certificate_staff_id = @teacher, row_version = row_version + 1
WHERE setting_id = 1 AND row_version = 0;

-- うるう日を含む年度。日付キーはアプリでの登録と同様にトリガーで作られる。
INSERT INTO school_year (year_no) VALUES (2027);
INSERT INTO school_term (year_no, term_no, starts_on, ends_on)
VALUES (2027, 1, '2027-04-01', '2027-09-30'), (2027, 2, '2027-10-01', '2028-03-31');
INSERT INTO annual_class (year_no, class_name) VALUES (2027, '確認用クラス');
INSERT INTO homeroom_assignment (class_id, starts_on, staff_id)
VALUES (LAST_INSERT_ID(), '2027-04-01', @teacher);

-- AccountAdminDao と同じ条件で画像を選び、生徒のアカウントを発行できることを確認する。
INSERT INTO account (school_email, password_hash, account_type, profile_image_id)
SELECT 'registration@example.invalid', 'unused', 'STUDENT', profile_image_id
FROM profile_image WHERE is_active = 1 ORDER BY RAND() LIMIT 1;
INSERT INTO student (account_id, student_number, family_name, given_name, family_name_kana, given_name_kana)
VALUES (LAST_INSERT_ID(), '2027-001', '確認', '生徒', 'カクニン', 'セイト');

INSERT INTO registration_check SELECT
    EXISTS (SELECT 1 FROM school_setting WHERE certificate_staff_id = @teacher AND row_version = 1)
    AND (SELECT COUNT(*) = 366 FROM school_calendar WHERE year_no = 2027 AND day_kind IN ('OPEN','HOLIDAY'))
    AND (SELECT COUNT(*) = 2 FROM school_term WHERE year_no = 2027)
    AND EXISTS (SELECT 1 FROM homeroom_assignment WHERE staff_id = @teacher)
    AND EXISTS (SELECT 1 FROM student JOIN account USING (account_id) WHERE school_email = 'registration@example.invalid');
ROLLBACK;
DROP TEMPORARY TABLE registration_check;
SELECT 'acceptance_ok';
