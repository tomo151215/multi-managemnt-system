-- 履歴書写真（resume_photo）
INSERT INTO resume_photo (photo_id, student_id, storage_key, media_type, byte_size)
SELECT student_id,student_id,CONCAT('test/resume/',student_id,'.png'),'image/png',2048
FROM fixture_student WHERE MOD(seat_no,4)=0;
