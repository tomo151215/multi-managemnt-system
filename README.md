# Multi Management System

生徒・教職員向けの学校管理Webアプリケーション。リポジトリのルートを VS Code で開き、ビルドは `app/` で実行します。

**別PCで `main` を取得したら、[別PCへの移行手順](doc/別PCへの移行手順.md) に沿ってDB、接続設定、Tomcatを準備してください。** 旧構成からの更新と、新規クローンの両方に対応しています。

## 目的別ガイド

| 目的 | 参照先 |
| --- | --- |
| 別PCに開発環境を準備する | [別PCへの移行手順](doc/別PCへの移行手順.md) |
| デモデータで検証する | [検証データと受入SQL](doc/データベースセットアップ.md) |
| 仕様を確認する | [要件定義書](doc/要件定義書.md) ・ [論理ER図](doc/論理ER図.drawio.pdf) ・ [物理テーブル設計](doc/物理テーブル設計.html) |
| 画面と業務ルールを照合する | [画面実装計画・運用と検証結果](doc/画面実装計画.md) ・ [DBML](dbml/) |
| 個人記録の削除・障害対応を確認する | [削除時の確認と写真の復旧](doc/画面実装計画.md#個人記録の手動削除) ・ [検証DBの復旧試験](doc/検証DBの復旧試験.md) |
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
dbml/                      テーブル定義、物理列名、参照関係と制約
ddl/
  tables/                  テーブル別の作成SQL
  migrations/              既存DB向けの変更SQL
  test_data/               検証データと投入時の検査SQL
  verify/                  DB検証用SQL
  tools/                   データ準備用スクリプト
doc/                       仕様・設計・手順書と参考資料
```

検証DBの初期構築では `ddl/setup_database.ps1` が基本4表と `ddl/create_features.sql` に列挙した定義を適用し、デモデータを投入します。新規テーブルの追加時は実行順と設計資料も更新してください。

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

## 帳票と写真の設定

- 出席・成績・履歴書のPDFには、サーバーで読み込み・埋め込み可能な日本語TrueTypeフォントを使います。自動検出できない場合は、TomcatのVM引数に `-Dmms.pdf.font=C:/Windows/Fonts/NotoSansJP-VF.ttf` など実在するファイルを指定します。
- 履歴書の写真は接続設定ファイルと同じ階層の `resume-photos`、学籍写真は `student-photos` に保存します。TomcatのVM引数 `-Dmms.resume.photos` と `-Dmms.student.photos` でそれぞれ絶対パスを指定できます。公開ディレクトリとビルド先の外に置き、Tomcatに読み書きを許可し、DBと一緒に保全してください。既存の写真キーに対応する実ファイルがない場合は、写真を再添付してください。
- 本番はHTTPSとSecure Cookieを使用します。ローカルのHTTPでのみ `app.cookie.secure=false` を接続設定で指定できます。

## UIの開発

情報の優先順位、余白、文字サイズ、操作性の点検には [Impeccable](https://github.com/pbakaus/impeccable) を使います。daisyUI の部品をベースに、[GSAP Core](https://github.com/greensock/gsap-skills) でメニューの展開、時間割の切り替え、モーダルの表示、学生証の傾きを表現します。動きを減らす設定では遷移の演出を省略します。スキルは `.agents/skills` にあります。

`npm.cmd run build` で GSAP と Chart.js をローカル配信用にコピーします。Chart.js は出欠・就活のグラフが必要な画面で読み込みます。[画面実装計画](doc/画面実装計画.md)に表示範囲と動作確認の手順をまとめています。
