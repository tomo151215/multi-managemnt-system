-- 年間日程の日（school_day）
INSERT INTO school_day (day_date, year_no, day_kind)
SELECT d,year_no,CASE
    WHEN d='2026-12-12' THEN 'OPEN'  -- 土曜開校。授業は日別追加のみ。
    WHEN h.day_date IS NOT NULL OR WEEKDAY(d)>=5 THEN 'HOLIDAY'
    WHEN MONTH(d)=8 OR (MONTH(d)=3 AND DAY(d)>=21) OR (MONTH(d)=12 AND DAY(d)>=25) OR (MONTH(d)=1 AND DAY(d)<=5) THEN 'VACATION'
    WHEN MONTH(d)=9 AND DAY(d)=15 THEN 'CLOSED'
    ELSE 'OPEN' END
FROM (SELECT y.year_no,DATE_ADD(STR_TO_DATE(CONCAT(y.year_no,'-04-01'),'%Y-%m-%d'),INTERVAL n.n DAY) AS d
      FROM school_year AS y JOIN fixture_n AS n ON n.n < 366 WHERE y.year_no BETWEEN 2023 AND 2026) AS days
LEFT JOIN fixture_holiday h ON h.day_date=days.d
WHERE YEAR(DATE_SUB(d,INTERVAL 3 MONTH))=year_no;
