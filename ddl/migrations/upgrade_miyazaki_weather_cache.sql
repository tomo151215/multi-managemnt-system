-- 従来の3日固定キャッシュを移行。取得済みの予報は維持する。
ALTER TABLE miyazaki_weather_cache
    ADD COLUMN retry_at DATETIME(6) NULL COMMENT '同じ定時枠の追加取得試行日時。Asia/Tokyo' AFTER last_attempt_at,
    MODIFY last_attempt_at DATETIME(6) NULL COMMENT '最終定時取得試行日時。Asia/Tokyo',
    MODIFY forecasts JSON NULL COMMENT '予報日・天気・最高気温・最低気温の最大3日分',
    DROP CHECK ck_miyazaki_weather_days,
    ADD CONSTRAINT ck_miyazaki_weather_window CHECK (
        (forecasts IS NULL AND fetched_at IS NULL)
        OR (forecasts IS NOT NULL AND fetched_at IS NOT NULL AND last_attempt_at IS NOT NULL
            AND JSON_TYPE(forecasts) = 'ARRAY' AND JSON_LENGTH(forecasts) BETWEEN 1 AND 3)
    );
