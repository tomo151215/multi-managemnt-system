-- 常勤8人と非常勤2人。採用日は最初の担当年度より前に設定する。
INSERT INTO staff (staff_id, account_id, family_name, given_name, family_name_kana, given_name_kana,
                   employment_type, employment_status, status_since, employment_start_date)
SELECT @fixture_base+1001+n,@fixture_base+1001+n,family_name,given_name,family_kana,given_kana,
       IF(n<8,'FULL_TIME','PART_TIME'),'EMPLOYED',MAKEDATE(2012+n,91),MAKEDATE(2012+n,91)
FROM fixture_name WHERE n<10;
