-- アカウント（account）
INSERT INTO account (account_id, school_email, password_hash, account_type, profile_image_id)
SELECT id, CONCAT(kind, '-', id, '@load.example.invalid'),
       '$2b$12$1WUUO3CXQax2Jck3Tf.ceeAt79xS8bAVmOi7dmLSjcXJ8Iu.1kP96',
       kind, (SELECT profile_image_id FROM profile_image WHERE image_code='blue')
FROM (SELECT student_id AS id, 'STUDENT' AS kind FROM fixture_student
      UNION ALL SELECT @fixture_base + 1001 + n, 'STAFF' FROM fixture_n WHERE n < 16) AS people;
