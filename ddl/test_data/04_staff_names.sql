-- 初期投入直後、または旧版デモDBに単独で適用する。履歴に保存済みの氏名は当時の表記を保つ。
UPDATE staff f JOIN account a USING(account_id)
JOIN (
    SELECT 1 n,'佐藤' old_family,'陽翔' old_given,'岩崎' family,'修一' given,'イワサキ' family_kana,'シュウイチ' given_kana
    UNION ALL SELECT 2,'鈴木','結衣','西村','真理子','ニシムラ','マリコ'
    UNION ALL SELECT 3,'高橋','蓮','原田','浩司','ハラダ','コウジ'
    UNION ALL SELECT 4,'田中','葵','三浦','由紀','ミウラ','ユキ'
    UNION ALL SELECT 5,'伊藤','湊','河合','達也','カワイ','タツヤ'
    UNION ALL SELECT 6,'渡辺','陽菜','安藤','雅子','アンドウ','マサコ'
    UNION ALL SELECT 7,'山本','悠真','藤原','和彦','フジワラ','カズヒコ'
    UNION ALL SELECT 8,'中村','美咲','竹内','千秋','タケウチ','チアキ'
    UNION ALL SELECT 9,'小林','大和','杉浦','孝明','スギウラ','タカアキ'
    UNION ALL SELECT 10,'加藤','美月','坂本','美穂','サカモト','ミホ'
) d ON f.staff_id=20001000+d.n AND a.school_email=CONCAT('staff',d.n,'.demo@teacher.multi-m.ac.jp')
SET f.family_name=d.family,f.given_name=d.given,f.family_name_kana=d.family_kana,
    f.given_name_kana=d.given_kana,f.row_version=f.row_version+1
WHERE f.family_name=d.old_family AND f.given_name=d.old_given;
