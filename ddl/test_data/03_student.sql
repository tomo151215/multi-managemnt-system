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
SELECT s.student_id,s.student_id,CONCAT(s.cohort,'-',LPAD(MOD(n.n,200)+1,3,'0')),
       f.family_name,g.given_name,f.family_kana,g.given_kana,
       DATE_ADD(MAKEDATE(s.cohort-19,92), INTERVAL MOD(n.n*73+n.n DIV 5,365) DAY)
FROM fixture_student s JOIN fixture_n n ON s.student_id=@fixture_base+1+n.n
JOIN fixture_name f ON f.n=MOD(n.n,32)
JOIN fixture_given g ON g.n=MOD(n.n DIV 32+n.n,32);
