# 開発用MySQLの一括セットアップ

チームの各PCで同じテスト環境を作ります。Windows PowerShell 5.1またはPowerShell 7、起動済みのローカルMySQL、PATH上の `mysql.exe` を使います。MySQL 26.7.0で動作確認しています。配布済みのハッシュを投入するため、通常のセットアップにJavaのビルドや外部通信は不要です。

## 同じDB名で作り直す

**`-ResetDatabase` は指定したDBの全レコード、テーブル、ビュー、ルーチンを削除します。バックアップは作りません。** 残したいデータがある場合は下記の別名導入を使ってください。共有・運用DB、外部サーバーへの転送ポートには使えません。

1. 最新のリポジトリを取得し、Tomcatと対象DBへの更新処理を止めます。PowerShellでリポジトリ直下に移動します。
2. `app/config/DB_Connection.properties` の `db.url`、起動時の環境変数 `DB_URL` と下の接続先を照合します。スクリプトはアプリ設定を読み替えません。既定値は `127.0.0.1:3306/multi_management_system` です。ポートやDB名が違う場合は引数を変更します。
3. 以下を実行し、プロンプトでローカルMySQL管理ユーザーのパスワードを入力します。MySQLのパスワードをコマンドやGit管理ファイルに書かないでください。

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\ddl\setup_database.ps1 -Database multi_management_system -User root -Port 3306 -ResetDatabase
```

4. `checks_passed=53` と `Installed multi_management_system. Students 60 / staff 10.` を確認します。対象DBがない場合も同じコマンドで新規作成できます。
5. アプリの接続ユーザーに対象DBの `SELECT, INSERT, UPDATE, DELETE, EXECUTE` があることを確認し、[アプリの設定とビルド](../doc/別PCへの移行手順.md)を済ませてTomcatを起動します。以前のセッションからログアウトし、下記のIDでログインし直します。

### 既存DBを維持して別名に導入する

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\ddl\setup_database.ps1 -Database multi_management_test -User root
```

`-ResetDatabase` を省くと、既存オブジェクトがあるDBへの投入を拒否します。新しいDBを使う場合は、アプリの接続先もその名前に合わせます。学校暦などの変更だけを既存データに適用する手順は[既存DBの移行](../doc/データベースセットアップ.md)にあります。

### 既存DBを変更せずに一括テストする

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\ddl\setup_database.ps1 -User root -CheckOnly
```

ランダムな名前の検証用DBで構築、投入、初期検査と[受入テスト](verify/acceptance.sql)を実行し、終了時にそのDBだけを削除します。既存DBを作り直す際も、削除前に同じ検証が走ります。新規・空DBへの通常導入は初期検査までです。照合用のSQLは[要件別の確認例](../doc/データベースセットアップ.md#要件別の確認例)を参照してください。

## テスト用ログイン

| 区分 | ログインID | パスワード |
|---|---|---|
| 生徒1〜60 | `student1.demo@student.multi-m.ac.jp` 〜 `student60.demo@student.multi-m.ac.jp` | `test@student1` 〜 `test@student60` |
| 教職員1〜10 | `staff1.demo@teacher.multi-m.ac.jp` 〜 `staff10.demo@teacher.multi-m.ac.jp` | `test@staff01` 〜 `test@staff10` |

両区分のIDはゼロ埋めなしの1始まりです。12〜72文字の規則に合わせ、教職員のパスワードだけ番号を2桁に揃えます。全70アカウントが有効です。開発環境専用の公開パスワードなので、実在のアカウントや外部公開環境には使用しないでください。

### コースと生徒番号

| 学科 | コース | 1年生 | 2年生 |
|---|---|---:|---:|
| ITビジネス科 | ITプログラマコース | 1〜5 | 31〜35 |
| ITビジネス科 | ゲームプログラマコース | 6〜10 | 36〜40 |
| WEBクリエイター科 | 動画・グラフィックデザインコース | 11〜15 | 41〜45 |
| WEBクリエイター科 | アプリエンジニアコース | 16〜20 | 46〜50 |
| CGデザインコース | 3DCG・VFXコース | 21〜25 | 51〜55 |
| CGデザインコース | アニメ・イラストコース | 26〜30 | 56〜60 |

**基準日は2026年12月15日（日本時間）です。** SQL投入用の時計は接続内でだけ固定し、アプリでは実行時の日付を使います。基準日を過ぎた予定は過去の予定として表示されます。

- 生徒全員がコースに関連する4社の案件と、有効な資格を3種類以上持ちます。24社の勤務地・職種は[ITジャンボリー「卒業年度別内定者数」](https://ositomo.blog.fc2.com/blog-entry-97.html)を参考にしました。社名、応募内容、面接の回答、選考結果は架空です。セットアップは記事の閲覧権限に依存しません。
- 31番では四次面接を含む選考から内定まで、32番では内定後の辞退、33番では内々定と同一企業への再応募を確認できます。検討中を含む全8状態、11種類の選考、5種類の会場を収録しています。
- 1番と2番は12月16日の同じ面接室に本人・教職員代理で予約済みです。空き枠、予約の変更、5分間隔の境界を検証できます。
- 3番に再受験、36番に期限切れ、37番に期限当日の資格があります。20番は顔写真・住所などが未入力です。

## ファイルと変更方法

| パス | 役割 |
|---|---|
| [setup_database.ps1](setup_database.ps1) | 接続先確認、事前検証、指定DBの作成と投入 |
| [schema/install.sql](schema/install.sql) | 52テーブルと学校暦、業務制約の実行順。各表は `schema/tables/` に配置 |
| [seed/install.sql](seed/install.sql) | デモSQLの実行順。準備、利用者、履修、時間割、出欠、資格、就活、履歴書と検査を同一接続で実行 |
| [verify/seed.sql](verify/seed.sql) | 投入中の整合性検査とCOMMIT。単独実行不可 |
| [verify/acceptance.sql](verify/acceptance.sql)・[verify/read_paths.sql](verify/read_paths.sql) | 検証専用の制約試験と参照SQLの実行計画 |
| [migrations/](migrations/) | データ保持が必要な既存DBに限定した差分更新。一括導入では適用しない |
| [tools/](tools/) | 開発用ハッシュの再生成と同梱写真の再取得 |

SQLを増減するときは該当する `install.sql` と検査を更新します。テスト用のハッシュを更新するときだけJDK 25とMavenを用意し、次を実行します。

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\ddl\tools\generate_passwords.ps1
```

[PasswordHashCli](../app/src/main/java/jp/m/multi/tools/PasswordHashCli.java) がアプリ共通の `PasswordPolicy` で検査し、`BcryptPasswordHasher` で個別にハッシュ化します。ソルトにより実行のたびに [01_passwords.sql](seed/01_passwords.sql) は変わります。通常の導入では再生成不要です。

## エラー時の確認

- `mysql.exe` が見つからない場合はMySQLの `bin` にPATHを通します。管理ユーザーにはDBの作成・削除と、表・関数・ビュー・プロシージャ・トリガーの作成権限などが必要です。バイナリログが有効な環境では関数作成権限も確認してください。
- 未知のDB、システムDB、外部ホスト、不正な名前は拒否されます。既存のDB名を指定する場合は `account`、`student`、`staff` を確認します。別用途のDBはそのまま残し、空き名を指定してください。
- 事前検証が失敗した場合は対象DBを削除していません。`failed_check` や最初のエラーを確認し、修正後に `-CheckOnly` を再実行します。接続中・更新中のエラーでは他の接続の処理が完了してから再実行します。
- MySQLのDDLは暗黙にコミットされます。対象DBの削除後に処理が中断すると元のDBは復元できません。テストデータの確定前に失敗した場合は投入分がロールバックされますが、作成済みのテーブル等は残ります。対象を確認して再実行するか、空き名で新規作成してください。
