-- プロフィール画像（profile_image）
INSERT INTO profile_image (image_code, image_path)
SELECT f.image_code, f.image_path
FROM (SELECT 'blue' AS image_code, '/assets/images/profile/blue.svg' AS image_path
      UNION ALL SELECT 'green','/assets/images/profile/green.svg') AS f
WHERE NOT EXISTS (SELECT 1 FROM profile_image AS p WHERE p.image_code = f.image_code);
