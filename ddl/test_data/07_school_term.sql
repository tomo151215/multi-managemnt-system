-- 学期（school_term）
CREATE TEMPORARY TABLE fixture_rows ENGINE=InnoDB AS
WITH source_rows (term_id, year_no, term_no, starts_on, ends_on) AS (
SELECT @fixture_base + n + 1, 2016 + (n DIV 2), 1 + MOD(n,2),
       DATE_ADD('2016-04-01',INTERVAL (n*6) MONTH),
       DATE_SUB(DATE_ADD('2016-04-01',INTERVAL ((n+1)*6) MONTH),INTERVAL 1 DAY)
FROM fixture_n WHERE n < 20
) SELECT * FROM source_rows;
INSERT INTO school_term (term_id, year_no, term_no, starts_on, ends_on)
SELECT * FROM fixture_rows;
DROP TEMPORARY TABLE fixture_rows;
