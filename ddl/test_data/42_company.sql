-- 企業（company）
INSERT INTO company (company_id, company_name, name_kana, website)
SELECT @fixture_base+n+1,
       CONCAT(ELT(n DIV 5+1,'青葉','水音','若草','朝凪','風見','月森','星野原','花霞'),
              ELT(MOD(n,5)+1,'情報設計','ネットワーク','映像制作','デザイン','ソフトウェア'),'株式会社'),
       CONCAT(ELT(n DIV 5+1,'アオバ','ミズオト','ワカクサ','アサナギ','カザミ','ツキモリ','ホシノハラ','ハナガスミ'),
              ELT(MOD(n,5)+1,'ジョウホウセッケイ','ネットワーク','エイゾウセイサク','デザイン','ソフトウェア'),'カブシキガイシャ'),
       CONCAT('https://office-',n+1,'.example.invalid')
FROM fixture_n WHERE n<40;
