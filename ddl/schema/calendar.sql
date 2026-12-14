-- 学校独自の予定とは独立した暦。祝日法・特例と内閣府の公表値を照合する。
-- https://www8.cao.go.jp/chosei/shukujitsu/gaiyou.html
-- 春分・秋分の将来日は予測。https://www.nao.ac.jp/faq/a0301.html
SET NAMES utf8mb4;
DELIMITER $$
CREATE FUNCTION jp_national_day(d DATE) RETURNS VARCHAR(64) CHARACTER SET utf8mb4
DETERMINISTIC NO SQL
BEGIN
    DECLARE y INT DEFAULT YEAR(d);
    DECLARE md INT DEFAULT MONTH(d)*100+DAY(d);
    DECLARE mon BOOLEAN DEFAULT WEEKDAY(d)=0;
    DECLARE drift DOUBLE DEFAULT 0.242194*(y-1980)-TRUNCATE((y-IF(y<1980,1983,1980))/4,0);
    IF d<'1948-07-20' THEN RETURN NULL; END IF;
    RETURN CASE
        WHEN d='1959-04-10' THEN '皇太子明仁親王の結婚の儀'
        WHEN d='1989-02-24' THEN '昭和天皇の大喪の礼'
        WHEN d IN ('1990-11-12','2019-10-22') THEN '即位礼正殿の儀'
        WHEN d='1993-06-09' THEN '皇太子徳仁親王の結婚の儀'
        WHEN d='2019-05-01' THEN '天皇の即位の日'
        WHEN md=101 THEN '元日'
        WHEN IF(y<2000,md=115,mon AND md BETWEEN 108 AND 114) THEN '成人の日'
        WHEN md=211 AND y>=1967 THEN '建国記念の日'
        WHEN (md=223 AND y>=2020) OR (md=1223 AND y BETWEEN 1989 AND 2018) OR (md=429 AND y<=1988) THEN '天皇誕生日'
        WHEN y<=2150 AND md=300+FLOOR(drift+IF(y<1980,20.8357,IF(y<=2099,20.8431,21.851))) THEN '春分の日'
        WHEN md=429 AND y>=2007 THEN '昭和の日'
        WHEN (md=429 AND y BETWEEN 1989 AND 2006) OR (md=504 AND y>=2007) THEN 'みどりの日'
        WHEN md=503 THEN '憲法記念日'
        WHEN md=505 THEN 'こどもの日'
        WHEN d IN ('2020-07-23','2021-07-22') OR (md=720 AND y BETWEEN 1996 AND 2002)
          OR (mon AND md BETWEEN 715 AND 721 AND y>=2003 AND y NOT IN (2020,2021)) THEN '海の日'
        WHEN d IN ('2020-08-10','2021-08-08') OR (md=811 AND y>=2016 AND y NOT IN (2020,2021)) THEN '山の日'
        WHEN (md=915 AND y BETWEEN 1966 AND 2002) OR (mon AND md BETWEEN 915 AND 921 AND y>=2003) THEN '敬老の日'
        WHEN y<=2150 AND md=900+FLOOR(drift+IF(y<1980,23.2588,IF(y<=2099,23.2488,24.2488))) THEN '秋分の日'
        WHEN (md=1010 AND y BETWEEN 1966 AND 1999) OR (mon AND md BETWEEN 1008 AND 1014 AND y BETWEEN 2000 AND 2019) THEN '体育の日'
        WHEN d IN ('2020-07-24','2021-07-23') OR (mon AND md BETWEEN 1008 AND 1014 AND y>=2022) THEN 'スポーツの日'
        WHEN md=1103 THEN '文化の日'
        WHEN md=1123 THEN '勤労感謝の日'
        ELSE NULL END;
END$$

CREATE FUNCTION jp_holiday(d DATE) RETURNS VARCHAR(64) CHARACTER SET utf8mb4
DETERMINISTIC NO SQL
BEGIN
    DECLARE label_text VARCHAR(64) CHARACTER SET utf8mb4 DEFAULT jp_national_day(d);
    DECLARE p DATE DEFAULT DATE_SUB(d,INTERVAL 1 DAY);
    IF label_text IS NOT NULL OR d<'1973-04-12' THEN RETURN label_text; END IF;
    IF jp_national_day(p) IS NULL THEN RETURN NULL; END IF;
    IF WEEKDAY(p)=6 THEN RETURN '振替休日'; END IF;
    IF d>='1985-12-27' AND WEEKDAY(d)<>6 AND jp_national_day(DATE_ADD(d,INTERVAL 1 DAY)) IS NOT NULL THEN
        RETURN '国民の休日';
    END IF;
    IF d>='2007-01-01' THEN
        WHILE WEEKDAY(p)<>6 DO
            SET p=DATE_SUB(p,INTERVAL 1 DAY);
            IF jp_national_day(p) IS NULL THEN RETURN NULL; END IF;
        END WHILE;
        RETURN '振替休日';
    END IF;
    RETURN NULL;
END$$

CREATE FUNCTION default_day_kind(d DATE) RETURNS VARCHAR(24) CHARACTER SET ascii
DETERMINISTIC NO SQL
RETURN IF(WEEKDAY(d)>=5 OR jp_holiday(d) IS NOT NULL,'HOLIDAY','OPEN')$$

-- 日付キーを年度と同一取引で確保する。移行でも既存のキーや版を上書きしない。
CREATE PROCEDURE ensure_school_dates(IN y INT)
BEGIN
    DECLARE d DATE DEFAULT MAKEDATE(y,1)+INTERVAL 3 MONTH;
    DECLARE stop_date DATE DEFAULT d+INTERVAL 1 YEAR;
    WHILE d<stop_date DO
        IF NOT EXISTS (SELECT 1 FROM school_day WHERE day_date=d) THEN
            INSERT INTO school_day(day_date,year_no) VALUES(d,y);
        END IF;
        SET d=d+INTERVAL 1 DAY;
    END WHILE;
END$$
CREATE TRIGGER tr_school_year_ai AFTER INSERT ON school_year FOR EACH ROW
CALL ensure_school_dates(NEW.year_no)$$
DELIMITER ;

CREATE ALGORITHM=MERGE VIEW school_calendar AS
SELECT day_date,year_no,row_version,override_kind,COALESCE(override_kind,default_day_kind(day_date)) AS day_kind,
       jp_holiday(day_date) AS holiday_name
FROM school_day;
