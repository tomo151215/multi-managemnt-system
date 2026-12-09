-- 座席表（seat_plan）
INSERT INTO seat_plan (plan_id, room_id, class_id, plan_name)
SELECT @fixture_base+(c.class_id-@fixture_base-1)*2+b.n+1,
       @fixture_base+1+MOD(c.class_id-@fixture_base-1,8)+8*b.n, c.class_id,
       IF(b.n=0,'共通座席表','選択演習座席表')
FROM fixture_curriculum AS c JOIN fixture_n AS b ON b.n<2;
