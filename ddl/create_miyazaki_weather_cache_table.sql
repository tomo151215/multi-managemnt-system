-- 宮崎市の予報を全アカウントで共有する。各定時枠で不足時の追加取得は1回まで。
CREATE TABLE IF NOT EXISTS miyazaki_weather_cache (
    city_id CHAR(6) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '宮崎の地点ID',
    last_attempt_at DATETIME(6) NULL COMMENT '最終定時取得試行日時。Asia/Tokyo',
    retry_at DATETIME(6) NULL COMMENT '同じ定時枠の追加取得試行日時。Asia/Tokyo',
    fetched_at DATETIME(6) NULL COMMENT '最終取得成功日時。Asia/Tokyo',
    forecasts JSON NULL COMMENT '予報日・天気・最高気温・最低気温の最大3日分',
    PRIMARY KEY (city_id),
    CONSTRAINT ck_miyazaki_weather_city CHECK (city_id = '450010'),
    CONSTRAINT ck_miyazaki_weather_window CHECK (
        (forecasts IS NULL AND fetched_at IS NULL)
        OR (forecasts IS NOT NULL AND fetched_at IS NOT NULL AND last_attempt_at IS NOT NULL
            AND JSON_TYPE(forecasts) = 'ARRAY' AND JSON_LENGTH(forecasts) BETWEEN 1 AND 3)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='宮崎市天気予報キャッシュ';

-- 再適用時には取得済みの予報と時刻を変更しない。
INSERT INTO miyazaki_weather_cache (city_id) VALUES ('450010')
ON DUPLICATE KEY UPDATE city_id = '450010';
