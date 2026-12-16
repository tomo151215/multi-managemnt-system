# 開発DBの一括更新

**対象のDBを丸ごと削除し、52テーブルとテストデータを入れ直します。バックアップは作りません。** 既定の接続先は `127.0.0.1:3306/multi_management_system`、MySQLユーザーは `root` です。共有・運用DBや転送ポートには使わないでください。

Tomcatと対象DBへの更新処理を止め、リポジトリ直下で実行します。Windows PowerShell 5.1、起動済みのローカルMySQL、PATH上の `mysql.exe` が必要です。

```powershell
.\ddl\reset.cmd
```

1. 表示された削除対象を確認し、MySQLのパスワードを入力します。接続先はアプリの `db.url` や `DB_URL` から自動取得しません。対象が違う場合は入力前に Ctrl+C で中止します。
2. 既存DBがある場合は、まず一時DBでテーブル作成・データ投入・受入テストを行います。成功後に対象DBを削除・再作成します。対象DBがない場合はそのまま新規作成します。
3. テストデータの整合性を検査してから確定します。`checks_passed=53` と最後の `Installed multi_management_system. Students 60 / staff 10.` を確認してTomcatを再起動し、ログインし直します。

既存DBの更新では、一時DBと対象DBの両方にデータを投入するため、完了まで数分かかることがあります。通常の更新にはJavaのビルドや外部通信は不要です。MySQL 8.0.44 の隔離環境で現行DDL、テストデータの整合性53項目、受入31項目を確認しています。従来の一括更新は MySQL 26.7.0 でも動作を確認しています。

### DB名やポートが異なる場合

次の例は `multi_management_test` を削除して作り直します。アプリの接続先と合わせてください。

```powershell
.\ddl\reset.cmd -Database multi_management_test -Port 3306 -User root
```

### 既存データを残す場合

一時DBでの事前検証だけを実行するには、次を使います。一時DBは検証後に削除します。

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\ddl\setup_database.ps1 -CheckOnly
```

別名で新規作成する場合は[検証DBの作成とアプリ用ユーザーの設定](../doc/別PCへの移行手順.md#3-a-現行ddlとデモデータで検証dbを作る)を参照してください。

## 既存DBの授業制約の更新

現行の学校暦・52表を導入済みで、今回の変更より前のDBだけが対象です。新規構築では `schema/install.sql` に含まれます。旧版のダンプから手続き・トリガーごと復元した場合も更新してください。

1. 書き込みを停止し、手続き・トリガーを含むバックアップを取得します。まず復元した検証用コピーで試します。
2. `ddl/` を作業ディレクトリにして MySQL クライアントを開き、`SELECT DATABASE(), @@port;` で選択先を確認します。`SOURCE migrations/upgrade_lesson_rules.sql` を実行します。途中でエラーが出た場合は書き込みを再開せず、旧版の定義をバックアップから復元してください。DDLは暗黙コミットされます。
3. `check_lesson_day`、`check_weekly_timetable`、`tr_lesson_bi`、`tr_lesson_bu` の作成成功と `exit_day_roster_review` を確認します。件数が0以外なら卒退学日以降の未確定名簿を個別に照合し、異動日と履修・授業の整合を取ってから再開します。この移行は既存の名簿も出欠も削除しません。
4. 同じ停止期間中に `SOURCE migrations/upgrade_booking_rules.sql` で `replace_school_booking` も更新します。実施済みの選考に対する予約の差し替えを防ぎ、取消時は実績を残します。両方の更新に成功してから書き込みを再開してください。手続き単位の権限を使用している場合は実行権限も確認してください。

## テスト用ログイン

| 区分 | ログインID | パスワード |
|---|---|---|
| 生徒1〜60 | `student1.demo@student.multi-m.ac.jp` 〜 `student60.demo@student.multi-m.ac.jp` | `test@student1` 〜 `test@student60` |
| 教職員1〜10 | `staff1.demo@teacher.multi-m.ac.jp` 〜 `staff10.demo@teacher.multi-m.ac.jp` | `test@staff01` 〜 `test@staff10` |

両区分のIDはゼロ埋めなしの1始まりです。12〜72文字の規則に合わせ、教職員のパスワードだけ番号を2桁に揃えます。全70アカウントが有効です。開発環境専用の公開パスワードなので、実在のアカウントや外部公開環境には使用しないでください。

[コース別の生徒番号・テストシナリオ・ハッシュの再生成](seed/README.md)

## ファイルと変更方法

| パス | 役割 |
|---|---|
| [reset.cmd](reset.cmd) | 一括更新用。`setup_database.ps1 -ResetDatabase` を実行 |
| [setup_database.ps1](setup_database.ps1) | 接続先確認、事前検証、指定DBの作成と投入。単独では既存のデータ入りDBを削除しない |
| [schema/install.sql](schema/install.sql) | 52テーブルと学校暦、業務制約の実行順。各表は `schema/tables/` に配置 |
| [seed/install.sql](seed/install.sql) | デモSQLの実行順。準備、利用者、履修、時間割、出欠、資格、就活、履歴書と検査を同一接続で実行 |
| [verify/seed.sql](verify/seed.sql) | 投入中の整合性検査とCOMMIT。単独実行不可 |
| [verify/acceptance.sql](verify/acceptance.sql)・[verify/read_paths.sql](verify/read_paths.sql) | 検証専用の制約試験と参照SQLの実行計画 |
| [migrations/](migrations/) | データ保持が必要な既存DBに限定した差分更新。一括導入では適用しない |
| [tools/](tools/) | 開発用ハッシュの再生成と同梱写真の再取得 |

`schema/` や `seed/` のSQLを増減するときは、該当する `install.sql` の実行順と検査を更新します。登録漏れや重複があればMySQLへの接続前に停止します。

## エラー時の確認

別PCでパスワード入力後にエラーが出る場合は、リポジトリ直下のPowerShellで次を実行します。接続先の情報を読み取るだけで、DBの作成・削除やデータ投入は行いません。

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\ddl\setup_database.ps1 -TestConnection
```

`Connected to` が出れば接続成功です。`unknown option '--no-login-paths'` が出る場合は、修正後の `ddl/setup_database.ps1` が別PCにも反映されているか確認してください。複数のMySQLがある場合は、表示された `MySQL client` のパスも確認します。

- `mysql.exe` が見つからない場合はMySQLの `bin` にPATHを通します。管理ユーザーにはDBの作成・削除と、表・関数・ビュー・プロシージャ・トリガーの作成権限などが必要です。バイナリログが有効な環境では関数作成権限も確認してください。
- 未知のDB、システムDB、外部ホスト、不正な名前は拒否されます。既存のDB名を指定する場合は `account`、`student`、`staff` を確認します。別用途のDBはそのまま残し、空き名を指定してください。
- 事前検証が失敗した場合は対象DBを削除していません。`failed_check` や最初のエラーを確認し、修正後に `-CheckOnly` を再実行します。接続中・更新中のエラーでは他の接続の処理が完了してから再実行します。
- MySQLのDDLは暗黙にコミットされます。対象DBの削除後に処理が中断すると元のDBは復元できません。テストデータの確定前に失敗した場合は投入分がロールバックされますが、作成済みのテーブル等は残ります。対象を確認して再実行するか、空き名で新規作成してください。
