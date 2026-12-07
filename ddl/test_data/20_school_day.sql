-- 年間日程の日（school_day）
INSERT INTO school_day (day_date, year_no, day_kind)
SELECT d,year_no,CASE
    WHEN MONTH(d)=8 OR (MONTH(d)=12 AND DAY(d)>=25) OR (MONTH(d)=1 AND DAY(d)<=5) THEN 'VACATION'
    WHEN WEEKDAY(d)=5 AND MONTH(d) IN (5,11) AND DAY(d)<=7 THEN 'OPEN'
    WHEN WEEKDAY(d)>=5 THEN 'HOLIDAY'
    WHEN MONTH(d)=9 AND DAY(d)=15 THEN 'CLOSED'
    ELSE 'OPEN' END
FROM (SELECT y.year_no,DATE_ADD(STR_TO_DATE(CONCAT(y.year_no,'-04-01'),'%Y-%m-%d'),INTERVAL n.n DAY) AS d
      FROM school_year AS y JOIN fixture_n AS n ON n.n < 366 WHERE y.year_no BETWEEN 2016 AND 2025) AS days
WHERE YEAR(DATE_SUB(d,INTERVAL 3 MONTH))=year_no;
