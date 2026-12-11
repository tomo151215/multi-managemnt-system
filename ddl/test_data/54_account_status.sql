-- 卒業・退学後に教職員が手動停止した状態を再現。過去の実績は保持する。
UPDATE account a JOIN student s USING(account_id) JOIN student_exit x USING(student_id)
SET a.is_active=0,s.is_active=0 WHERE x.exit_on<=@as_of;
