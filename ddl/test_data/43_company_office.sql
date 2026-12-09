-- 企業事業所（company_office）
INSERT INTO company_office (company_id, office_name, prefecture, address)
SELECT c.company_id,IF(b.n=0,'本社','支社'),IF(b.n=0,'東京都','大阪府'),
       IF(b.n=0,'千代田区神田神保町一丁目','大阪市北区梅田二丁目')
FROM company AS c JOIN fixture_n AS b ON b.n<2;
