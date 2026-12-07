-- 企業（company）
INSERT INTO company (company_id, company_name, name_kana, website)
SELECT @fixture_base+n+1,CONCAT('架空技研',n+1),'カクウギケン',CONCAT('https://office-',n+1,'.example.invalid')
FROM fixture_n WHERE n<40;
