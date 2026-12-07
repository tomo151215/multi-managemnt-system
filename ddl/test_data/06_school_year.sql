-- 学校年度（school_year）
INSERT INTO school_year (year_no)
SELECT 2016+n FROM fixture_n WHERE n < 10;
