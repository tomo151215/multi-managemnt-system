-- ローカル手動テスト専用。旧教職員1番のID、ログイン情報、在籍開始日を引き継ぐ。
-- 認証時の結合と、設定画面での新規アカウント発行には有効な画像が1件必要。
INSERT INTO profile_image (image_code, image_path)
VALUES ('blue', '/assets/images/profile/blue.svg');

INSERT INTO account (account_id, school_email, password_hash, account_type, profile_image_id)
VALUES (20001001, 'staff1.demo@teacher.multi-m.ac.jp',
        '$2a$12$S32aqecjzGkN5ETzjfIGZ.yhjXaCm2LW.ZOkjbErjiZrlUKlnj9tW',
        'STAFF', LAST_INSERT_ID());

INSERT INTO staff (staff_id, account_id, family_name, given_name, family_name_kana, given_name_kana,
                   employment_type, employment_status, status_since, employment_start_date)
VALUES (20001001, 20001001, '岩崎', '修一', 'イワサキ', 'シュウイチ',
        'FULL_TIME', 'EMPLOYED', '2012-03-31', '2012-03-31');
