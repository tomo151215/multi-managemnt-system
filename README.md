# Multi Management System

生徒・教職員向けの学校管理Webアプリケーション。リポジトリのルートを VS Code で開き、ビルドは `app/` で実行します。

**別PCで `main` を取得したら、[別PCへの移行手順](doc/別PCへの移行手順.md) に沿ってDB、接続設定、Tomcatを準備してください。** 旧構成からの更新と、新規クローンの両方に対応しています。

## 目的別ガイド

| 目的 | 参照先 |
| --- | --- |
| 構成・主要処理・開発前提を把握する | [PANOPTICON 開発コンテキスト](doc/AI_CONTEXT.md) |
| 新年度の学校設定を始める | [年度セットアップと画面変更](doc/教職員画面改修.md) |
| 新入生をまとめて登録する | [CSVの列定義・確認と確定](doc/生徒CSV一括登録.md) |
| 別PCに開発環境を準備する | [別PCへの移行手順](doc/別PCへの移行手順.md) |
| 開発DBを初期化して教職員1人から登録を始める | [再構築・ログイン・登録順](ddl/README.md) |
| 登録前後の状態を検証する | [データベースの検証と移行](doc/データベースセットアップ.md) |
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
  README.md                一括更新とテスト用ログイン情報
  reset.cmd                開発DBを全削除して手動テストの初期状態に戻す
  setup_database.ps1       ローカルDBの作成・再構築・事前検証
  initial_staff.sql        初期教職員1人とプロフィール画像の登録
  schema/                  構築順、tables/ 配下の52表、学校暦と業務制約
  migrations/              既存DB向けの変更SQL
  verify/                  初期状態・初回登録・参照SQLの検証
doc/                       仕様・設計・手順書と参考資料
```

## 開発DBの一括更新

Tomcatを停止し、リポジトリ直下で次を実行します。**ローカルの `127.0.0.1:3306/multi_management_system` を丸ごと削除して作り直します。バックアップは作りません。** 接続先が違う場合や検証だけ行う場合は[一括更新の手順](ddl/README.md)を確認してください。

```powershell
.\ddl\reset.cmd
```

表示された対象を確認してMySQLの `root` パスワードを入力すると、[テーブル作成](ddl/schema/install.sql)、[教職員1人の登録](ddl/initial_staff.sql)、初期状態の検査を実行します。[初期教職員でログイン](ddl/README.md#テスト用ログイン)し、「設定 → 学校・年度」から登録を始めます。既存データを引き継ぐ場合は[別PCへの移行手順](doc/別PCへの移行手順.md)を参照してください。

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

VS Codeの **Servers → Tomcat 11 → Edit Server** で `args.override.boolean` を有効にし、既存の `args.vm.override.string` の末尾に空白と `-Dapp.local.config=接続設定ファイルの絶対パス` を追加して保存します。[各PCでの設定手順](doc/別PCへの移行手順.md)に従って `app/target/multi-management-system` を登録し、Serversから起動して[ログイン画面](http://localhost:8080/multi-management-system/app/auth/login)を開きます。

## 帳票と写真の設定

- 出席・成績・履歴書のPDFには、サーバーで読み込み・埋め込み可能な日本語TrueTypeフォントを使います。自動検出できない場合は、TomcatのVM引数に `-Dmms.pdf.font=C:/Windows/Fonts/NotoSansJP-VF.ttf` など実在するファイルを指定します。
- 履歴書の写真は接続設定ファイルと同じ階層の `resume-photos`、学籍写真は `student-photos` に保存します。TomcatのVM引数 `-Dmms.resume.photos` と `-Dmms.student.photos` でそれぞれ絶対パスを指定できます。公開ディレクトリとビルド先の外に置き、Tomcatに読み書きを許可し、DBと一緒に保全してください。既存の写真キーに対応する実ファイルがない場合は、写真を再添付してください。
- 本番はHTTPSとSecure Cookieを使用します。ローカルのHTTPでのみ `app.cookie.secure=false` を接続設定で指定できます。

## UIの開発

情報の優先順位、余白、文字サイズ、操作性の点検には [Impeccable](https://github.com/pbakaus/impeccable) を使います。daisyUI の部品をベースに、[GSAP Core](https://github.com/greensock/gsap-skills) でロゴのホバー、時間割の切り替え、モーダルの表示を表現します。動きを減らす設定では遷移の演出を省略します。スキルは `.agents/skills` にあります。

`npm.cmd run build` で GSAP と Chart.js をローカル配信用にコピーします。Chart.js は就活の比較グラフなどで読み込みます。生徒用の出欠・成績・資格は時限別のマップ、年度別の履修表、受験履歴から確認できます。[画面実装計画](doc/画面実装計画.md)に表示範囲と動作確認の手順をまとめています。
