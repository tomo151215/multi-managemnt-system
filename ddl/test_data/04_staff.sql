-- 教職員（staff）
INSERT INTO staff (staff_id, account_id, family_name, given_name, family_name_kana, given_name_kana, employment_type, employment_status, status_since, employment_start_date)
SELECT @fixture_base + 1001 + n, @fixture_base + 1001 + n,
       '試験', CONCAT('教員',n+1), 'シケン', 'キョウイン',
       IF(MOD(n,4)=3,'PART_TIME','FULL_TIME'),'EMPLOYED','2015-03-01','2015-03-01'
FROM fixture_n WHERE n < 16;
