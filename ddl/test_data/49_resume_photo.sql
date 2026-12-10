-- 帳票用に所有者と同じ同梱JPEGを参照する。byte_size は実ファイルのサイズ。
INSERT INTO resume_photo (photo_id, student_id, storage_key, media_type, byte_size) VALUES
(@fixture_base+1,@fixture_base+1,'demo/0001.jpg','image/jpeg',6612),
(@fixture_base+5,@fixture_base+5,'demo/0005.jpg','image/jpeg',6886),
(@fixture_base+21,@fixture_base+21,'demo/0021.jpg','image/jpeg',7359);
