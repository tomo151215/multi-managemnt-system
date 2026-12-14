-- 年度登録時に日付キーが作成される。ここでは学校の例外だけを登録する。
UPDATE school_day SET override_kind=CASE
    WHEN day_date='2026-12-12' THEN 'OPEN'
    WHEN default_day_kind(day_date)='HOLIDAY' THEN NULL
    WHEN MONTH(day_date)=8 OR (MONTH(day_date)=3 AND DAY(day_date)>=21)
        OR (MONTH(day_date)=12 AND DAY(day_date)>=25) OR (MONTH(day_date)=1 AND DAY(day_date)<=5) THEN 'VACATION'
    WHEN MONTH(day_date)=9 AND DAY(day_date)=15 THEN 'CLOSED'
    ELSE NULL END
WHERE year_no BETWEEN 2023 AND 2026;

-- カレンダー予定（calendar_item）
INSERT INTO calendar_item (day_date, item_name, item_kind)
SELECT day_date,'月間授業予定のお知らせ','連絡' FROM school_calendar WHERE day_kind='OPEN' AND DAY(day_date)=1
UNION ALL SELECT day_date,'交流週間のお知らせ','行事' FROM school_calendar WHERE day_kind='OPEN' AND DAY(day_date)=1 AND MONTH(day_date)=6;

-- 学校共通時限（school_period）
INSERT INTO school_period (period_id, period_no)
SELECT @fixture_base+1+n,n FROM fixture_n WHERE n<5;

-- 時限の版（period_version）
INSERT INTO period_version (period_id, valid_from, period_name, starts_at, ends_at)
SELECT @fixture_base+1+n, v.valid_from,ELT(n+1,'朝HR','1限','2限','3限','4限'),
       ADDTIME(ELT(n+1,'08:40','09:00','10:45','13:00','14:45'),v.offset_time),
       ADDTIME(ELT(n+1,'08:55','10:30','12:15','14:30','16:15'),v.offset_time)
FROM fixture_n CROSS JOIN (SELECT '2023-04-01' valid_from,'00:00:00' offset_time
                           UNION ALL SELECT '2025-04-01','00:05:00') v WHERE n<5;

-- 教室（room）
INSERT INTO room (room_id, room_name, room_use)
SELECT @fixture_base+1+n,IF(n<16,CONCAT('演習室',101+n),CONCAT('面接室',1+n-16)),
       IF(n<16,'CLASS','SELECTION') FROM fixture_n WHERE n<20;
