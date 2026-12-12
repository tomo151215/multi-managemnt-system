# 既存の開発環境を app フォルダへ移行する

フォルダ整理が `main` にマージされた後、各自のPCで一度だけ実施します。新規クローンの場合は [環境構築](環境構築.md) から開始します。**今回の移動に伴うDB再作成やSQLの再投入は不要です。**

| 項目 | 旧パス | 新パス |
| --- | --- | --- |
| Maven・npm の実行場所 | `multi-management-system/` | `app/` |
| ローカル接続設定 | `multi-management-system/config/DB_Connection.properties` | `app/config/DB_Connection.properties` |
| Tomcatのデプロイ元 | `multi-management-system/target/multi-management-system` | `app/target/multi-management-system` |
| テーブル作成SQL | `ddl/create_*_table.sql` | `ddl/tables/create_*_table.sql` |
| 天気キャッシュの移行SQL | `ddl/upgrade_miyazaki_weather_cache.sql` | `ddl/migrations/upgrade_miyazaki_weather_cache.sql` |

すべてリポジトリ直下からの相対パスです。外側のフォルダ名、WAR名、ブラウザのURLは変わりません。

## 1. 更新前にローカル設定を保護する

1. Tomcat と CSS の監視を停止します。VS Code の Servers で旧デプロイ先を登録している場合は、対象アプリの登録を外します。
2. リポジトリ直下の PowerShell で `git status --short` を確認します。未完了の作業は作業ブランチにコミットするか、接続情報を含めずに退避します。
3. 接続設定は Git の管理外です。以下でユーザーフォルダへコピーします。**すでに pull 済みの場合も、旧設定が残っていれば同じ操作ができます。** 旧ファイルがない場合は手順3のテンプレートを使います。

```powershell
$old = '.\multi-management-system\config\DB_Connection.properties'
$backup = Join-Path $HOME 'multi-management-db.properties.bak'
if (Test-Path -LiteralPath $old) {
    if (Test-Path -LiteralPath $backup) { throw '既存のバックアップを確認してください' }
    Copy-Item -LiteralPath $old -Destination $backup -ErrorAction Stop
    Get-Item -LiteralPath $backup | Select-Object FullName, Length
}
```

バックアップにはパスワードが含まれます。共有やコミットはしないでください。

## 2. 最新の構成を取得する

```powershell
git switch main
git pull --ff-only origin main
Test-Path .\app\pom.xml
```

各コマンドが成功し、最後に `True` と表示されてから進みます。履歴が分岐している場合はローカルのコミットを保全し、チームで差分を確認します。作業ブランチを継続する場合は最新の main を取り込み、旧パスで追加したファイルも対応する新パスに移します。

## 3. 接続設定を復元し、再ビルドする

```powershell
$backup = Join-Path $HOME 'multi-management-db.properties.bak'
$config = '.\app\config\DB_Connection.properties'
if (!(Test-Path -LiteralPath $config)) {
    if (Test-Path -LiteralPath $backup) {
        Copy-Item -LiteralPath $backup -Destination $config
    } else {
        Copy-Item -LiteralPath "$config.example" -Destination $config
    }
}
Resolve-Path $config
git check-ignore app/config/DB_Connection.properties
```

既存の設定は上書きしません。接続先・ユーザー名・パスワードを確認し、最後のコマンドで設定ファイルのパスが表示されることを確認します。

```powershell
Set-Location app
npm.cmd ci
npm.cmd run build
npm.cmd test
mvn.cmd clean verify
Set-Location ..
```

## 4. VS Code と Tomcat の登録を更新する

1. リポジトリ直下を開き、コマンドパレットの `Developer: Reload Window` を実行します。Java Projects が古い場所を参照する場合は `Java: Clean Java Language Server Workspace` を実行して再読み込みします。
2. Servers の Tomcat 11 で Edit Server を開き、`args.vm.override.string` 内の既存の `-Dapp.local.config` を手順3で表示された絶対パスに置き換えます。例は `-Dapp.local.config=C:/Users/admin/Git/multi-management-system/app/config/DB_Connection.properties` です。他のVM引数は維持します。
3. Add Deployment で `app/target/multi-management-system` を選び、コンテキストパスを `/multi-management-system` にして起動します。個人用のタスクや起動設定で作業ディレクトリを固定している場合も `app` に更新します。
4. [ログイン画面](http://localhost:8080/multi-management-system/app/auth/login) を開き、ログインと画面切替を確認します。404 の場合はデプロイ先とコンテキストパス、接続エラーの場合は設定ファイルの絶対パスと MySQL の起動状態を確認します。

旧フォルダに `target`、`node_modules`、接続設定などの管理外ファイルが残ることがあります。動作確認後、未移行の作業がないことを確認してから不要な生成物と設定の複製を整理してください。
