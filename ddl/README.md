# 手動テスト用の開発DB

初期状態は**有効な教職員1人、生徒0人、学校設定・年度ともに未登録**です。初回登録はアプリの画面で行います。すでにこの状態なら再構築は不要です。

## テスト用ログイン

[ログイン画面](http://localhost:8080/multi-management-system/app/auth/login)で次のアカウントを使います。

| 教職員 | 学校配布メール | 初期パスワード |
|---|---|---|
| 岩崎 修一（常勤） | `staff1.demo@teacher.multi-m.ac.jp` | `test@staff01` |

旧教職員1番のアカウントID・教職員ID（`20001001`）と初期パスワードを使用します。開発専用の公開パスワードです。共有・運用環境や外部公開環境には使用しないでください。

## 画面での登録順

1. [設定 → 学校・年度](http://localhost:8080/multi-management-system/app/settings/index?tab=index)で学校名・開校時刻・閉校時刻を保存します。続いて年度と前後期を登録すると、その年度の学校暦が自動作成されます。
2. 「アカウント」で生徒や追加の教職員を発行します。初期パスワードは発行時に控えてください。最初の教職員は、別の教職員でログインできることを確認するまで有効にしておきます。
3. 「教育課程・評価」で学科、コース、科目、年度クラスと担任、年度課程、開講科目を登録します。初期教職員を担任に指定できます。**開講の追加は学期開始前に限られる**ため、履修・時間割の準備を試す場合は開始日が未来の学期を用意します。
4. 生徒の所属・履修を登録し、「教室・座席」「時間割・出欠」で授業の準備を進めます。「証明書・資格」で証明書担当と資格名を設定できます。

## DBを作り直す場合

**対象のDBを丸ごと削除します。手動登録したデータやパスワード変更も失われます。バックアップは作りません。** 既定の接続先は `127.0.0.1:3306/multi_management_system`、MySQLユーザーは `root` です。共有・運用DBや転送ポートには使わないでください。

Tomcatと対象DBへの書き込みを停止し、リポジトリ直下で実行します。Windows PowerShell 5.1、起動済みのローカルMySQL、PATH上の `mysql.exe` が必要です。

```powershell
.\ddl\reset.cmd
```

1. 表示された対象を確認し、MySQLのパスワードを入力します。接続先はアプリの `db.url` や `DB_URL` から自動取得しません。対象が違う場合は入力前に Ctrl+C で中止します。
2. 既存DBがある場合は、一時DBで構築と初回登録の試験を行います。成功後に対象DBを削除・再作成します。対象DBがない場合はそのまま新規作成します。
3. `initial_ok` と `Installed multi_management_system. Students 0 / staff 1.` を確認し、Tomcatを起動してログインし直します。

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

別名で新規作成する場合は[検証DBの作成とアプリ用ユーザーの設定](../doc/別PCへの移行手順.md#3-a-教職員1人の検証dbを作る)を参照してください。

## 既存DBの授業制約の更新

現行の学校暦・52表を導入済みで、今回の変更より前のDBだけが対象です。新規構築では `schema/install.sql` に含まれます。旧版のダンプから手続き・トリガーごと復元した場合も更新してください。

1. 書き込みを停止し、手続き・トリガーを含むバックアップを取得します。まず復元した検証用コピーで試します。
2. `ddl/` を作業ディレクトリにして MySQL クライアントを開き、`SELECT DATABASE(), @@port;` で選択先を確認します。`SOURCE migrations/upgrade_lesson_rules.sql` を実行します。途中でエラーが出た場合は書き込みを再開せず、旧版の定義をバックアップから復元してください。DDLは暗黙コミットされます。
3. `check_lesson_day`、`check_weekly_timetable`、`tr_lesson_bi`、`tr_lesson_bu` の作成成功と `exit_day_roster_review` を確認します。件数が0以外なら卒退学日以降の未確定名簿を個別に照合し、異動日と履修・授業の整合を取ってから再開します。この移行は既存の名簿も出欠も削除しません。
4. 同じ停止期間中に `SOURCE migrations/upgrade_booking_rules.sql` で `replace_school_booking` も更新します。実施済みの選考に対する予約の差し替えを防ぎ、取消時は実績を残します。両方の更新に成功してから書き込みを再開してください。手続き単位の権限を使用している場合は実行権限も確認してください。

## ファイルと変更方法

| パス | 役割 |
|---|---|
| [reset.cmd](reset.cmd) | `setup_database.ps1 -ResetDatabase` を実行 |
| [setup_database.ps1](setup_database.ps1) | 接続先確認、事前検証、構築と初期登録。単独では既存のデータ入りDBを削除しない |
| [schema/install.sql](schema/install.sql) | 52テーブルと学校暦、業務制約の実行順。各表は `schema/tables/` に配置 |
| [initial_staff.sql](initial_staff.sql) | 認証と追加発行に必要な有効なプロフィール画像1件、アカウント1件、教職員1件を登録 |
| [verify/initial.sql](verify/initial.sql) | 構造・教職員・天気キャッシュの初期状態と、残り48表が空であることを確認。成功後にスクリプトが登録を確定 |
| [verify/acceptance.sql](verify/acceptance.sql) | 一時DBで学校情報、証明書担当、年度・学期、担任、生徒の登録を試して取り消す |
| [verify/read_paths.sql](verify/read_paths.sql) | 手動登録後の出席・成績・就活集計の実行計画を調べる |
| [migrations/](migrations/) | 既存DBを保持する場合の差分更新。一括導入では適用しない |

天気機能は [地点ID `450010` の行](schema/tables/create_miyazaki_weather_cache_table.sql) を更新して使います。初期化時の予報は空で、アプリ起動後に自動更新されます。

`schema/` のSQLを増減するときは `schema/install.sql` の実行順と検査を更新します。登録漏れや重複があればMySQLへの接続前に停止します。

## エラー時の確認

別PCでパスワード入力後にエラーが出る場合は、リポジトリ直下のPowerShellで次を実行します。接続先の情報を読み取るだけで、DBの作成・削除やデータ投入は行いません。

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\ddl\setup_database.ps1 -TestConnection
```

`Connected to` が出れば接続成功です。`unknown option '--no-login-paths'` が出る場合は、修正後の `ddl/setup_database.ps1` が別PCにも反映されているか確認してください。複数のMySQLがある場合は、表示された `MySQL client` のパスも確認します。

- `mysql.exe` が見つからない場合はMySQLの `bin` にPATHを通します。管理ユーザーにはDBの作成・削除と、表・関数・ビュー・プロシージャ・トリガーの作成権限などが必要です。バイナリログが有効な環境では関数作成権限も確認してください。
- 未知のDB、システムDB、外部ホスト、不正な名前は拒否されます。既存のDB名を指定する場合は `account`、`student`、`staff` を確認します。別用途のDBはそのまま残し、空き名を指定してください。
- 事前検証が失敗した場合は対象DBを削除していません。最初のエラーを確認し、修正後に `-CheckOnly` を再実行します。接続中・更新中のエラーでは他の接続の処理が完了してから再実行します。
- MySQLのDDLは暗黙にコミットされます。対象DBの削除後に処理が中断すると元のDBは復元できません。初期教職員の登録確定前に失敗した場合は投入分がロールバックされますが、作成済みのテーブル等は残ります。対象を確認して再実行するか、空き名で新規作成してください。
