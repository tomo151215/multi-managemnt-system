-- 教室（room）
INSERT INTO room (room_id, room_name, room_use)
SELECT @fixture_base+1+n,IF(n<16,CONCAT('演習室',101+n),CONCAT('面接室',1+n-16)),
       IF(n<16,'CLASS','SELECTION') FROM fixture_n WHERE n<20;
