-- 科目（subject）
INSERT INTO subject (subject_id, subject_name, subject_kind)
SELECT @fixture_base+1+n, ELT(n+1,'朝HR','情報基礎','実習','表現演習','前期応用演習','後期応用演習'),
       IF(n=0,'HR','SUBJECT') FROM fixture_n WHERE n<6;
