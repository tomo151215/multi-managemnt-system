-- 時限の版（period_version）
INSERT INTO period_version (period_id, valid_from, period_name, starts_at, ends_at)
SELECT @fixture_base+1+n, v.valid_from,ELT(n+1,'朝HR','1限','2限','3限','4限'),
       ADDTIME(ELT(n+1,'08:40','09:00','10:45','13:00','14:45'),v.offset_time),
       ADDTIME(ELT(n+1,'08:55','10:30','12:15','14:30','16:15'),v.offset_time)
FROM fixture_n CROSS JOIN (SELECT '2023-04-01' valid_from,'00:00:00' offset_time
                           UNION ALL SELECT '2025-04-01','00:05:00') v WHERE n<5;
