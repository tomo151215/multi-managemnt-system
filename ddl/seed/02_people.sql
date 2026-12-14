-- プロフィール画像（profile_image）
INSERT INTO profile_image (image_code, image_path)
SELECT f.image_code, f.image_path
FROM (SELECT 'blue' AS image_code, '/assets/images/profile/blue.svg' AS image_path
      UNION ALL SELECT 'green','/assets/images/profile/green.svg') AS f
WHERE NOT EXISTS (SELECT 1 FROM profile_image AS p WHERE p.image_code = f.image_code);

INSERT INTO account (account_id,school_email,password_hash,account_type,profile_image_id)
SELECT @fixture_base+IF(h.account_type='STAFF',1000,0)+h.serial_no,
       IF(h.account_type='STUDENT',CONCAT('student',h.serial_no,'.demo@student.multi-m.ac.jp'),
                                   CONCAT('staff',h.serial_no,'.demo@teacher.multi-m.ac.jp')),
       h.password_hash,h.account_type,p.profile_image_id
FROM fixture_hash h JOIN profile_image p ON p.image_code=IF(MOD(h.serial_no,2)=0,'green','blue');
DROP TEMPORARY TABLE fixture_hash;

-- 姓名と読みを組にし、学籍番号には入学年度を含める。
CREATE TEMPORARY TABLE fixture_name (
    n INT PRIMARY KEY, family_name VARCHAR(20), family_kana VARCHAR(30),
    given_name VARCHAR(20), given_kana VARCHAR(30)
);
INSERT INTO fixture_name VALUES
    (0,'佐藤','サトウ','陽翔','ハルト'),
    (1,'鈴木','スズキ','結衣','ユイ'),
    (2,'高橋','タカハシ','蓮','レン'),
    (3,'田中','タナカ','葵','アオイ'),
    (4,'伊藤','イトウ','湊','ミナト'),
    (5,'渡辺','ワタナベ','陽菜','ヒナ'),
    (6,'山本','ヤマモト','悠真','ユウマ'),
    (7,'中村','ナカムラ','美咲','ミサキ'),
    (8,'小林','コバヤシ','大和','ヤマト'),
    (9,'加藤','カトウ','美月','ミヅキ'),
    (10,'吉田','ヨシダ','颯太','ソウタ'),
    (11,'山田','ヤマダ','花音','カノン'),
    (12,'佐々木','ササキ','朝陽','アサヒ'),
    (13,'山口','ヤマグチ','彩乃','アヤノ'),
    (14,'松本','マツモト','直樹','ナオキ'),
    (15,'井上','イノウエ','優花','ユウカ'),
    (16,'木村','キムラ','翔太','ショウタ'),
    (17,'林','ハヤシ','紗季','サキ'),
    (18,'清水','シミズ','拓海','タクミ'),
    (19,'山崎','ヤマザキ','明日香','アスカ'),
    (20,'森','モリ','健太','ケンタ'),
    (21,'阿部','アベ','七海','ナナミ'),
    (22,'池田','イケダ','悠斗','ユウト'),
    (23,'橋本','ハシモト','栞','シオリ'),
    (24,'石川','イシカワ','大輝','ダイキ'),
    (25,'山下','ヤマシタ','琴音','コトネ'),
    (26,'小川','オガワ','海斗','カイト'),
    (27,'石井','イシイ','楓','カエデ'),
    (28,'長谷川','ハセガワ','駿','シュン'),
    (29,'藤田','フジタ','芽衣','メイ'),
    (30,'岡田','オカダ','光','ヒカル'),
    (31,'近藤','コンドウ','凛','リン');
-- MySQLの一時表は同じクエリから2回参照できないため、姓と名を別表にする。
CREATE TEMPORARY TABLE fixture_given AS SELECT n,given_name,given_kana FROM fixture_name;
INSERT INTO student (student_id, account_id, student_number, family_name, given_name,
                     family_name_kana, given_name_kana, birth_date)
SELECT s.student_id,s.student_id,CONCAT(s.cohort,'-',LPAD(ROW_NUMBER() OVER (PARTITION BY s.cohort ORDER BY s.student_id),3,'0')),
       f.family_name,g.given_name,f.family_kana,g.given_kana,
       DATE_ADD(MAKEDATE(s.cohort-19,92), INTERVAL MOD(n.n*73+n.n DIV 5,365) DAY)
FROM fixture_student s JOIN fixture_n n ON s.student_id=@fixture_base+1+n.n
JOIN fixture_name f ON f.n=MOD(n.n,32)
JOIN fixture_given g ON g.n=MOD(n.n DIV 32+n.n,32);

-- 20番は任意情報が未入力の表示を確認するための例。
UPDATE student s JOIN fixture_student f USING(student_id)
SET s.gender=IF(MOD((s.student_id-@fixture_base-1)+(s.student_id-@fixture_base-1) DIV 32,2)=0,'男性','女性'),
    s.phone=CONCAT('000-0100-',LPAD(s.student_id-@fixture_base,4,'0')),
    s.contact_email=CONCAT('student',s.student_id-@fixture_base,'@example.invalid'),
    s.postal_code=CONCAT('000-',LPAD(s.student_id-@fixture_base,4,'0')),
    s.address=CONCAT('宮崎県宮崎市みらい町',1+f.course_no,'丁目',s.student_id-@fixture_base,'番地'),
    s.address_kana=CONCAT('ミヤザキケン ミヤザキシ ミライチョウ ',1+f.course_no,'チョウメ ',s.student_id-@fixture_base,'バンチ'),
    s.photo_key=CONCAT('demo/',LPAD(s.student_id-@fixture_base,4,'0'),'.jpg')
WHERE s.student_id<>@fixture_base+20;

CREATE TEMPORARY TABLE fixture_staff (
    n INT PRIMARY KEY, family_name VARCHAR(20), given_name VARCHAR(20),
    family_kana VARCHAR(30), given_kana VARCHAR(30)
);
INSERT INTO fixture_staff VALUES
    (1,'岩崎','修一','イワサキ','シュウイチ'),
    (2,'西村','真理子','ニシムラ','マリコ'),
    (3,'原田','浩司','ハラダ','コウジ'),
    (4,'三浦','由紀','ミウラ','ユキ'),
    (5,'河合','達也','カワイ','タツヤ'),
    (6,'安藤','雅子','アンドウ','マサコ'),
    (7,'藤原','和彦','フジワラ','カズヒコ'),
    (8,'竹内','千秋','タケウチ','チアキ'),
    (9,'杉浦','孝明','スギウラ','タカアキ'),
    (10,'坂本','美穂','サカモト','ミホ');

-- 常勤8人と非常勤2人。採用日は最初の担当年度より前に設定する。
INSERT INTO staff (staff_id, account_id, family_name, given_name, family_name_kana, given_name_kana,
                   employment_type, employment_status, status_since, employment_start_date)
SELECT @fixture_base+1000+n,@fixture_base+1000+n,family_name,given_name,family_kana,given_kana,
       IF(n<=8,'FULL_TIME','PART_TIME'),'EMPLOYED',MAKEDATE(2011+n,91),MAKEDATE(2011+n,91)
FROM fixture_staff;

-- 学校設定（school_setting）
INSERT INTO school_setting (setting_id, school_name, opens_at, closes_at, certificate_staff_id)
VALUES (1, '架空みらい専門学校', '08:00', '19:00', @fixture_base + 1001);
