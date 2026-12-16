# 別PCで main を取得した後の移行手順

Windowsの開発・検証環境向けです。コマンドは指定がなければリポジトリ直下のPowerShellで実行します。すでに `git pull` 済みなら、手順1で旧設定の残りを確認し、手順2の `Test-Path` から続けてください。

## 1. 旧環境を確認する

旧TomcatとCSS監視タスクを停止します。同じPCに前の構成が残っている場合は、以下を確認します。

| 項目 | 旧構成 | 現行構成 |
|---|---|---|
| Maven・npmの実行場所 | `multi-management-system/` | `app/` |
| 接続設定 | `multi-management-system/config/DB_Connection.properties` | `app/config/DB_Connection.properties` |
| Tomcatのデプロイ元 | `multi-management-system/target/multi-management-system` | `app/target/multi-management-system` |
| テーブル作成SQL | `ddl/` 直下 | `ddl/schema/tables/` |

表のパスは外側のリポジトリ直下からの相対パスです。接続設定、DB、アップロード写真、Tomcat登録は各PCにあります。必要なものは元PCも確認し、接続設定はアクセスを制限した場所に控えます。TomcatのVM引数で写真の保存先を指定していた場合は、その場所も控えます。

業務データを引き継ぐ場合は、更新を止めた時点でDBと学籍・履歴書写真を一緒にバックアップします。旧Tomcatのデプロイ設定とWARも、切り戻しの確認が終わるまで保管します。バックアップは `app/target/` の外に置きます。

## 2. 作業ツールと main を確認する

JDK 25、Maven 3.9.9以上の3系、Node.jsとnpm、Git、MySQL 8.0のサーバーとクライアント、Tomcat 11を用意します。JDKのルートを `JAVA_HOME` に指定し、JDK、Maven、MySQLクライアントの `bin` を `Path` に追加します。設定変更後はVS Codeとターミナルを開き直します。MySQLサーバーにはMySQLクライアントから接続できることも確認します。

```powershell
java -version
mvn.cmd -version
node --version
npm.cmd --version
git --version
mysql.exe --version
```

`mvn.cmd -version` のJavaも25になっていることを確認します。既存のクローンを更新する場合は、未コミットの作業を確認してから次を実行します。履歴が分岐している場合は作業を保全し、チームで差分を確認します。

```powershell
git status --short
git switch main
git pull --ff-only origin main
Test-Path -LiteralPath .\app\pom.xml
Test-Path -LiteralPath .\ddl\setup_database.ps1
```

新規クローンでは `git clone --branch main <リポジトリURL>` の後、クローン先のルートで上記の `Test-Path` を実行します。両方が `True` なら次に進みます。

## 3. 接続するDBを決める

| 状況 | 作業 |
|---|---|
| 別PCで新しい検証環境を使う | **3-A** でデモDBを新規作成 |
| 現行スキーマのDBがサーバー上でそのまま使える | 接続先・権限と天気キャッシュの状態を確認して **4** へ |
| 現行スキーマのDBを別サーバーへ移す | **3-B** で新しいスキーマへ復元 |
| 旧スキーマの業務データを引き継ぐ | **3-C** で旧データと現行設計の対応を確認 |

既存DBを継続利用する場合や旧版の定義を復元する場合は、[授業制約の更新手順](../ddl/README.md#既存dbの授業制約の更新)で卒退学日・合同授業の判定と実施済みの選考の予約制約を更新してから手順4へ進みます。現行スキーマで天気キャッシュだけが未導入、または `retry_at` 列だけが不足している場合は、[天気キャッシュの個別更新手順](データベースセットアップ.md#宮崎市の天気キャッシュ) を使います。

### 3-A. 現行DDLとデモデータで検証DBを作る

この例では同じPCのMySQLに `multi_management_test` を作成します。まずMySQLを起動し、サーバーとDB名を確認します。別のローカルポートを使う場合は、この節と接続設定で同じ値を使います。

```powershell
mysql.exe --protocol=TCP --host=127.0.0.1 --port=3306 -u root -p --execute="SELECT VERSION(), @@hostname, @@port; SHOW DATABASES LIKE 'multi_management_test';"
```

`multi_management_test` が既にある場合は未使用のDB名を選びます。以下の `-Database` は接続設定にも反映します。スクリプトは実行時にMySQL管理ユーザーのパスワードを求めます。

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\ddl\setup_database.ps1 -Server 127.0.0.1 -Port 3306 -Database multi_management_test -User root
```

`checks_passed=53` と `Installed multi_management_test. Students 60 / staff 10.` を確認します。次回以降、この検証DBを作り直す場合は[削除対象と一括更新の手順](../ddl/README.md)を確認してから `.\ddl\reset.cmd -Database multi_management_test` を実行します。指定したDBの全データが消えます。バックアップの自動作成はありません。

アプリ用の接続ユーザーを準備します。以下はローカルの専用ユーザー `multi_app` を新規発行するSQLの例です。管理ユーザーでMySQLに接続し、プレースホルダーをそのPC用のパスワードに置き換えて実行します。ユーザーが既にある場合は既存の認証情報を使い、対象DBの権限を確認します。

```sql
CREATE USER 'multi_app'@'localhost' IDENTIFIED BY '<このPC用のパスワード>';
GRANT SELECT, INSERT, UPDATE, DELETE, EXECUTE ON multi_management_test.* TO 'multi_app'@'localhost';
```

離れたサーバーを使う場合はMySQL側のアプリ用アカウントの接続元・権限を管理者と確認します。デモユーザーと受入SQLの使用例は、[検証データとSQLのガイド](データベースセットアップ.md) にあります。

### 3-B. 現行スキーマの既存データを別PCへ復元する

同じアプリ版に対応する現行スキーマで使う手順です。元のDB名・ホスト・ポートと、移行先の未使用DB名を記録します。以下は元PCで実行する例です。保管用の `C:/mms-transfer` は事前に作成し、管理者だけがアクセスできるようにします。DB名と接続先は実環境に合わせます。既にダンプファイルがある場合は別の出力名を使います。

```powershell
mysqldump.exe --protocol=TCP --host=127.0.0.1 --port=3306 -u root -p --single-transaction --quick --skip-lock-tables --no-tablespaces --hex-blob --default-character-set=utf8mb4 --set-gtid-purged=OFF --routines --events --triggers --result-file=C:/mms-transfer/current.sql multi_management_system
if ($LASTEXITCODE -ne 0) { throw 'DBのバックアップに失敗しました' }
Get-FileHash -Algorithm SHA256 -LiteralPath C:/mms-transfer/current.sql
```

ダンプの終了コードが0で、ファイルが空でないことを確認します。上の例はDB名を末尾に指定してダンプします。復元前に対象外のスキーマを操作する命令や旧サーバー固有の `DEFINER` がないか確認してください。定義者アカウントや必要な権限は移行先のDB管理者と調整します。

ダンプと同じ時点の写真を移行先にコピーし、ダンプのSHA-256が一致することを確認します。復元時の mysql クライアントは `--comments` を付けて起動し、手続き内のコメントも保持します。移行先のMySQLに管理ユーザーで接続し、空のDBを作成して復元します。以下はMySQLクライアント内の操作です。`CREATE DATABASE` が失敗した場合は中断します。

```sql
CREATE DATABASE multi_management_moved CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE multi_management_moved;
SOURCE C:/mms-transfer/current.sql
```

復元時にエラーがないこと、テーブル・ビュー・トリガー・ストアド関数・ストアドプロシージャの構成が元と一致することを確認します。生徒・教職員・出欠・成績・予約の件数と、写真の保存キーに対応するファイルも照合します。移行先でアプリ用ユーザーに対象スキーマの権限を設定して手順4へ進みます。復元先にはデモ初期化スクリプトを実行しないでください。照合の詳しい観点は、[検証DBの復旧試験](検証DBの復旧試験.md) にあります。

### 3-C. 旧スキーマの業務データを引き継ぐ

復元したDBを現行アプリに接続する前に、[学校日キーと予定の移行](データベースセットアップ.md#学校日キーと予定の移行) に従って列とビューを照合します。天気キャッシュは[個別更新](../ddl/migrations/upgrade_miyazaki_weather_cache.sql)の対象を確認してください。これ以外の差分は [DBML](../dbml/) と [DDLの実行順](../ddl/schema/install.sql) を照合します。

1. 元DBのダンプと写真を保全し、別の検証環境で元DBを復元します。
2. 未使用の現行スキーマを用意し、旧列から新列へ割り当てる項目、必須値の補完方法、主キー・外部キー、履歴の扱いを決めます。変換と初回の運用用データ準備は、元DBの状態に合わせた作業です。
3. 検証環境で変換を試し、実績の件数や代表値、ログイン・権限、写真と帳票を照合してから接続を切り替えます。運用データは確認が完了するまで旧環境で保全します。

先に別PCで画面を確認する場合は、作業対象のDBを混同しないよう3-Aの検証DBを使用できます。

## 4. 各PCでアプリの接続を設定する

```powershell
$configPath = '.\app\config\DB_Connection.properties'
if (-not (Test-Path -LiteralPath $configPath)) {
    Copy-Item -LiteralPath "$configPath.example" -Destination $configPath
}
git check-ignore app/config/DB_Connection.properties
Resolve-Path -LiteralPath $configPath
```

テンプレートをもとに `db.url`、`db.user`、`db.password` を編集します。3-Aの例なら `db.url=jdbc:mysql://127.0.0.1:3306/multi_management_test?connectionTimeZone=Asia/Tokyo`、`db.user=multi_app` です。既存ファイルを使う場合もDB名を確認します。Tomcatの起動環境に `DB_URL`、`DB_USER`、`DB_PASSWORD`、`APP_COOKIE_SECURE` が設定されている場合は、環境変数がそれぞれ優先されます。設定ファイル・接続情報をGitへ追加しないでください。

ローカルのHTTPでは `app.cookie.secure=false` を使います。本番はHTTPSとSecure Cookieを使います。接続を確認する際は、同じユーザー・ホスト・ポート・DB名で `mysql.exe` に入り、`SELECT DATABASE(), @@hostname, @@port;` の結果を確認します。

アップロード写真の既定の保存場所は、接続設定と同じディレクトリの `student-photos` と `resume-photos` です。引き継ぐ場合は配置先を合わせるか、VM引数 `-Dmms.student.photos` と `-Dmms.resume.photos` に各PCの絶対パスを指定します。公開領域とビルド先の外に置き、Tomcatの実行ユーザーに読み書きを許可します。

## 5. app でビルドし、Tomcatを登録し直す

```powershell
Set-Location .\app
npm.cmd ci
if ($LASTEXITCODE -ne 0) { throw '依存関係のインストールに失敗しました' }
npm.cmd run build
if ($LASTEXITCODE -ne 0) { throw 'フロントエンドのビルドに失敗しました' }
npm.cmd test
if ($LASTEXITCODE -ne 0) { throw 'フロントエンドのテストに失敗しました' }
mvn.cmd clean verify
if ($LASTEXITCODE -ne 0) { throw 'Mavenのビルドまたはテストに失敗しました' }
Set-Location ..
```

- VS Codeでリポジトリのルートを開き、Java拡張機能で `app/pom.xml` を読み込みます。旧パスを参照する場合は `Developer: Reload Window`、必要に応じて `Java: Clean Java Language Server Workspace` を実行します。
- Community Server Connectorの **Servers** でTomcat 11を停止し、右クリックして **Edit Server** を開きます。未登録なら **Create New Server** でローカルのTomcatを先に登録します。
- `args.override.boolean` を有効にします。文字列で表示される場合は `"false"` を `"true"` に変更します。
- `args.vm.override.string` の既存引数を残し、末尾に半角スペースを入れて次の引数を追加します。パスは手順4で確認した各PCの絶対パスに変更します。すでに `-Dapp.local.config` がある場合はその値だけを変更します。

```text
-Dapp.local.config=C:/Users/example/Git/multi-management-system/app/config/DB_Connection.properties
```

- パスに空白がある場合はJSON文字列内で `-Dapp.local.config=\"C:/My Projects/multi-management-system/app/config/DB_Connection.properties\"` のように引用符をエスケープします。**Ctrl+S** で保存し、Edit Serverを開き直して設定を確認します。サーバー設定はGitで共有されないため各PCで保存します。
- 以前にTomcatの `conf/catalina.properties` に `app.local.config=...` を追加していた場合は、その行だけを削除します。
- **Add Deployment** から `app/target/multi-management-system` を登録します。コンテキストパスは `/multi-management-system` です。

## 6. 起動と切り替えを確認する

1. VS Codeの **Servers** からTomcatを起動し、[ログイン画面](http://localhost:8080/multi-management-system/app/auth/login) を開きます。VS Codeが公開を要求する場合は **Publish Server (Full)** を実行します。
2. 3-Aでは [デモアカウント一覧](../ddl/README.md#テスト用ログイン) の生徒・教職員でログインします。時間割、出欠・成績、就活、写真を開き、選んだ検証DBのデータが表示されることを確認します。
3. 3-B・3-Cでは復元・変換先の承認済みアカウントでログインし、対象年度の代表記録と写真・PDFを照合します。集計の差や写真の欠落があれば接続の切り替えを保留します。
4. 正常に動作した後、旧フォルダに残る設定の複製や `target`、`node_modules` を確認します。元DBとバックアップは必要な保全期間に合わせて管理します。

業務利用の切り替えは、照合後に行います。利用開始前の検証で問題が見つかった場合は、移行先のTomcatを止め、保全していた旧アプリ・接続先で元環境を開きます。移行先で業務更新が始まった後に切り戻す場合は、切り替え後の変更を保全し、元DBへの反映を確認してから旧環境を再開します。

| 症状 | 確認する場所 |
|---|---|
| ログインURLが404 | Tomcatのコンテキストパス、デプロイ先、公開状態 |
| DB接続エラーや想定外のデータ | MySQLの稼働・ポート、`-Dapp.local.config`、環境変数、DB名と権限 |
| ログイン後すぐ画面が戻る | ローカルHTTPでのCookie設定と `APP_COOKIE_SECURE` |
| CSSやグラフが表示されない | `npm.cmd run build` の後にWARを作成して再デプロイしたか |
| 既存写真やPDFを開けない | 写真の保存先・キー・Tomcatの権限、日本語TrueTypeフォントの読み込み。必要に応じて `-Dmms.pdf.font` を指定 |
