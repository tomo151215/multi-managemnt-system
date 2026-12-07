-- 学校共通時限（school_period）
INSERT INTO school_period (period_id, period_no)
SELECT @fixture_base+1+n,n FROM fixture_n WHERE n<4;
