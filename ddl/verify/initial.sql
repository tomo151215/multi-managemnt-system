-- 構築直後の検査。CHECK 違反でバッチを停止し、呼び出し元で未確定の登録を取り消す。
CREATE TEMPORARY TABLE initial_check (
    schema_ok BOOLEAN NOT NULL CONSTRAINT expected_schema CHECK (schema_ok = 1),
    staff_ok BOOLEAN NOT NULL CONSTRAINT single_active_staff CHECK (staff_ok = 1),
    weather_ok BOOLEAN NOT NULL CONSTRAINT empty_weather_cache CHECK (weather_ok = 1),
    empty_ok BOOLEAN NOT NULL CONSTRAINT empty_business_tables CHECK (empty_ok = 1)
);

-- InnoDB の TABLE_ROWS は推定値なので、業務テーブルを実際に参照する。
SET @previous_limit = @@session.group_concat_max_len;
SET SESSION group_concat_max_len = 16384;
SELECT CONCAT('SELECT ', GROUP_CONCAT(
    CONCAT('NOT EXISTS (SELECT 1 FROM `', REPLACE(table_name, '`', '``'), '`)')
    ORDER BY table_name SEPARATOR ' AND '), ' INTO @all_empty')
INTO @empty_query
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE'
  AND table_name NOT IN ('profile_image', 'account', 'staff', 'miyazaki_weather_cache');
SET SESSION group_concat_max_len = @previous_limit;
PREPARE check_empty FROM @empty_query;
EXECUTE check_empty;
DEALLOCATE PREPARE check_empty;

INSERT INTO initial_check SELECT
    (SELECT COUNT(*) = 52 FROM information_schema.tables WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE')
    AND (SELECT COUNT(*) = 2 FROM information_schema.views WHERE table_schema = DATABASE())
    AND (SELECT COUNT(*) = 54 FROM information_schema.triggers WHERE trigger_schema = DATABASE())
    AND (SELECT COUNT(*) = 18 FROM information_schema.routines WHERE routine_schema = DATABASE()),
    (SELECT COUNT(*) = 1 FROM account) AND (SELECT COUNT(*) = 1 FROM staff)
    AND (SELECT COUNT(*) = 1 FROM profile_image)
    AND EXISTS (
        SELECT 1 FROM account a JOIN staff s USING (account_id, account_type)
        JOIN profile_image p USING (profile_image_id)
        WHERE a.school_email = 'staff1.demo@teacher.multi-m.ac.jp' AND a.account_type = 'STAFF'
          AND a.is_active AND s.is_active AND p.is_active AND s.employment_status = 'EMPLOYED'
          AND CHAR_LENGTH(a.password_hash) = 60 AND p.image_path = '/assets/images/profile/blue.svg'
    ),
    EXISTS (SELECT 1 FROM miyazaki_weather_cache WHERE city_id = '450010' AND forecasts IS NULL
            AND fetched_at IS NULL AND last_attempt_at IS NULL AND retry_at IS NULL),
    @all_empty;
DROP TEMPORARY TABLE initial_check;
SELECT 'initial_ok';
