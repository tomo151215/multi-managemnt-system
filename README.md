# Multi Management System

生徒・教職員向けの学校管理Webアプリケーション。リポジトリのルートを VS Code で開き、ビルドは `app/` で実行します。

**旧構成を利用中の方は、更新前に [app への移行手順](doc/app移行手順.md) を確認してください。** すでに更新した場合も、旧フォルダから接続設定を復元できます。

## 目的別ガイド

| 目的 | 参照先 |
| --- | --- |
| 開発環境を準備する | [環境構築](doc/環境構築.md) ・ [データベースセットアップ](doc/データベースセットアップ.md) |
| 仕様を確認する | [要件定義書](doc/要件定義書.md) ・ [論理ER図](doc/論理ER図.drawio.pdf) ・ [物理テーブル設計](doc/物理テーブル設計.html) |
| 変更を共有する | [Git・GitHub開発規約](doc/Git_GitHub開発規約.md) |

## フォルダ構成

```text
app/
  config/                  ローカルDB接続設定と配布用テンプレート
  scripts/                 フロントエンドのビルド補助
  src/main/
    java/                  Javaのアプリケーションコード
    resources/             共通設定
    frontend/styles/       CSSの編集元。app.css が入口
    webapp/
      WEB-INF/views/       JSP画面と画面ごとの部品
      WEB-INF/tags/        再利用するJSPタグ
      assets/js/           auth、common、dashboard、i18n、weather
      assets/images/       画面で使用する画像
  src/test/                Javaとフロントエンドのテスト
dbml/                      DBの論理定義
ddl/
  tables/                  テーブル別の作成SQL
  migrations/              既存DB向けの変更SQL
  test_data/               検証データと投入時の検査SQL
  verify/                  DB検証用SQL
  tools/                   データ準備用スクリプト
doc/                       仕様・設計・手順書と参考資料
  img/setup/               環境構築の図
  img/login/               ログイン画面の参考画像・旧案
```

DBの初期構築は `ddl/setup_database.ps1` が基本4表を作成し、`ddl/create_features.sql` の順に残りの定義を適用します。新規テーブルの追加時は実行順と設計資料も更新してください。

## ビルドとテスト

JDK 25、Maven、Node.js、MySQL、Tomcat 11 を準備します。初回は `app/config/DB_Connection.properties.example` を同じ場所に `DB_Connection.properties` としてコピーし、ローカル環境に合わせます。接続設定はコミットしません。

リポジトリ直下から PowerShell で実行します。

```powershell
Set-Location app
npm.cmd ci
npm.cmd run build
npm.cmd test
mvn.cmd clean verify
```

Tomcat に `app/target/multi-management-system` を登録し、VM引数 `-Dapp.local.config` に接続設定ファイルの絶対パスを指定します。起動後に [ログイン画面](http://localhost:8080/multi-management-system/app/auth/login) を開きます。
