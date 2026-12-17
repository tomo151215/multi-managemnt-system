# PANOPTICON 開発コンテキスト

2026-12-18 ｜ `multi-management-system` ｜ `main` の `9c534be` を基点とする `feature/staff-workspace` 作業ツリー。指定の2026-12-17版 `AI_CONTEXT.md` は基点のGitツリーに含まれないため、下記は実装と一次資料から再構成した。本書のURLはWARのコンテキストパスを省略する。

`J/` = `app/src/main/java/jp/m/multi/`、`W/` = `app/src/main/webapp/`、`T/` = `app/src/test/java/jp/m/multi/`、`C/` = `app/src/main/frontend/styles/`。

## 1. アプリ概要とアーキテクチャ

生徒と教職員が、時間割、出欠、履修・成績、資格、就職活動を共有するWebアプリ。生徒は自分の学生証・予定・各種記録を閲覧し、応募、予約、履歴書などを管理。教職員は担当授業と全課程の確認、記録の入力・訂正、生徒要録・帳票、学校設定・年度準備・アカウント発行を担当。管理者ロールは設けない。

- Tomcat 11 → `W/WEB-INF/web.xml` の `EncodingFilter` → `SecurityHeadersFilter` → `AuthenticationFilter` → `/app/*` の `FrontController`。`ActionFactory` が機能名・操作名・HTTPメソッドからActionを解決。公開／ログイン済／教職員／生徒の認可とPOSTのCSRF検査を経て実行。対象者や対象年度の整合は各処理でも照合。
- `listener/AppInitializer` が設定、HikariCP、サービス等を初期化。Action → `AppContext` 経由のサービス → DAO → JDBC → MySQL 8。DTOとrequest属性でJSPへ返す。スキーマは別途適用し、アプリ起動時の自動DDLは行わない。
- Java 25、Jakarta Servlet 6.1、JSP、JSTL 3のMPA。`PageView` は通常・履歴再取得で `layout/dashboard.jsp`、HTMXの本文リクエストで `layout/page.jsp` を返す。時間割などは内側の領域も部分更新。HTMX 2＋Vanilla JSで差し替え後にパンくず、選択状態、翻訳、日付入力、チャート、モーション等を同期する。
- Tailwind CSS 4、daisyUI 5、Cally、GSAP、Chart.jsをローカル配信。日本語を原文に英・越・インドネシア・韓・アラビア・簡体字中国語へ切替。学校固有名・人名・入力値をUI翻訳から分離する。天気取得とGmail作成画面への遷移は外部連携。

## 2. コアデータ構造・主要フロー

`ddl/schema/install.sql` がテーブル52件とビュー・制約・トリガー等を構成。個別定義は `ddl/schema/tables/create_*_table.sql`。参照・更新の可否をJavaとSQLの両方で確認する。

| 領域 | 主要な関係・キー |
| --- | --- |
| 認証・在籍 | `account` の学校配布メール、パスワードハッシュ、利用状態と `student`／`staff` のプロフィール。学籍番号は生徒で一意。`student_exit` に卒業・退学。ログイン主体は `LoginUserDto`。 |
| 学校・年度 | `school_setting`、`school_year` → 前後期 `school_term`。`department` → `course`、年度クラス `annual_class` と担任期間 `homeroom_assignment`。`annual_curriculum` は年度のクラス・コース・学年、`term_curriculum` が学期別の課程。 |
| 所属・履修 | `student_membership` の主キーは生徒＋学期。学期課程と在籍区分を保持。`subject` → `annual_subject` → `subject_offering` で学期の必修・選択を管理し、`enrollment` で生徒と開講科目を関連付ける。 |
| 校暦・授業 | `school_day` と `school_calendar` ビュー、`calendar_item`。`school_period` と `period_version` が時限と適用開始日を管理。`weekly_template`／`weekly_placement`、`day_change`、`lesson`、`lesson_student`、`attendance` を区別。`room` と座席は `seat_layout`／`seat_position`／`seat_plan`／`seat_assignment`。 |
| 記録・進路 | `term_grade`、`qualification` → `qualification_attempt`。`company`／`company_office`、`job_application` → `selection_step`／`selection_qa`、`application_progress`、`school_booking`。履歴書は `resume`／`resume_entry`／`resume_photo`。 |

**代表的な入出力**

1. ログイン → 学校配布メールとBCryptで照合 → セッションの役割・本人IDから各ホームへ。教職員の `/app/dashboard/staff` は既定の担当授業と `scope=all` を切替。天気は `WeatherScheduler`・`MiyazakiWeatherClient` → `miyazaki_weather_cache` → `/app/weather/forecast` → ナブバー。
2. `/app/settings/setup` → 直近の学校・年度・クラス等を読込 → 4段階で編集 → 操作者別 `CreateToken`、参照内容のダイジェスト、日付・IDを検査 → 直列化可能な単一トランザクションで選択範囲を登録 → 対象年度の設定状況。アカウント、所属・履修、座席、週時間割の登録は別操作。[年度設定の詳細](教職員画面改修.md)
3. `/app/settings/student-csv` → UTF-8の13列を解析 → 行・列ごとのエラーまたはプレビュー → 確定時に操作者、内容、重複を再検査 → BCrypt後に全員の `account` と `student` を一括保存 → 初期パスワードを一度だけ表示。[列定義と制限](生徒CSV一括登録.md)
4. 所属・履修や出欠の登録・訂正 → 対象と権限、更新版や対象期間を照合 → 関連行をトランザクション内で更新。帳票・履歴書はPDFBoxで生成。学籍写真と履歴書写真の保存先は別設定。連絡はGmailの作成画面へ渡し、送信を利用者が確定する。

## 3. 主要ディレクトリ・ファイル責務マップ

| パス | 責務 |
| --- | --- |
| `doc/要件定義書.md`、`DESIGN.md`、`doc/Git_GitHub開発規約.md` | 業務ルール、UIの制約、ブランチ・レビュー規約。 |
| `ddl/schema/`、`ddl/migrations/`、`ddl/verify/` | 新規構築、既存DBの移行、初期状態・受入検査。 |
| `J/config/AppConfig.java`、`J/listener/AppInitializer.java`、`J/config/AppContext.java` | 環境設定、起動・終了、サービスの取り出し。 |
| `J/controller/{FrontController,ActionFactory}.java`、`J/util/PageView.java` | ルート解決・共通防御・レスポンスの選択。 |
| `J/action/`、`J/dto/`、`J/service/`、`J/dao/` | 各配下に機能別パッケージ。入力・表示、値の受け渡し、業務検証、SQLを分担。`J/dao/Jdbc.java` が共通処理。 |
| `J/service/settings/{SetupService,AccountAdminService,StudentCsvImport,StudentCsvReader}.java` | 年度更新、発行と確定、重複照合、ファイル解析。 |
| `J/service/academic/StudentInfoService.java`（503行）、`J/dao/academic/JdbcStudentInfoDao.java`（355行） | 要録の参照・編集や学籍の整合性チェックと永続化が集中。 |
| `J/dao/timetable/WeeklyDao.java`（396行） | 週時間割の版・配置・登録に関するSQLが集中。行数は本版の実測。 |
| `W/WEB-INF/views/{layout,shared,dashboard,settings}/`、`W/WEB-INF/tags/` | 全体枠、共通部品、役割別ホーム、設定、再利用タグ。 |
| `W/assets/js/{dashboard,common,academic,settings,weather,i18n}/`、`C/app.css` | 画面遷移とイベント、業務UI、天気、辞書、CSSの入口。 |
| `T/`、`app/src/test/frontend/`、`app/pom.xml`、`app/package.json` | JUnit、Nodeテスト、WAR構築、CSS生成と依存資材のコピー。 |

## 4. 実装の現在地と懸念点・改善候補

- **検証済み**　認証・役割別表示、年度作成と翌年度複製、所属・履修、CSVプレビューと確定・競合時のロールバック、HTMX遷移・戻る操作、7言語の主要画面を隔離環境で確認。詳細は[教職員画面改修](教職員画面改修.md)。
- **年度の境界**　ウィザードの開始年は「登録済み最大年度」と「日本時間の現在年度」の大きい方＋1。現在年度の初期登録には個別フォームを使う。クラスの直近年度と前後期の揃った直近年度は別々に取得する。要確認ファイル: `J/dao/settings/SetupDao.java`、`J/service/settings/SetupService.java`。
- **性能と競合**　年度コピーは直列化可能なトランザクション、CSVは1人ずつBCryptを実行する。実校規模での待ち時間と同時実行時の性能は未計測。再送時の二重作成、版不一致、ロック待ちの扱いを維持して測定する。要確認ファイル: `J/service/settings/AccountAdminService.java`、`J/dao/Jdbc.java`。
- **機微情報**　CSV確認フォームのBase64は復号可能。HTTPSを使い、本文・生成パスワードをログや履歴に残さない。初期パスワードは再表示不可。通信断時は登録状況確認と本人確認後の再設定が必要。要確認ファイル: `J/action/settings/StudentCsvPostAction.java`、`W/WEB-INF/views/settings/student-csv.jsp`。
- **保守性**　原文照合と動的な辞書変換のため、JSP・Javaの文言変更は翻訳・差し替え後の再描画とセットで確認する。全例外経路・翻訳品質・ネイティブ日付入力のブラウザ差は未網羅。要確認ファイル: `W/assets/js/i18n/i18n.js`、`W/assets/js/i18n/translations.js`、`C/i18n.css`。

## 5. 開発・実行時の重要前提

1. `app` で `npm.cmd ci` → `npm.cmd run build` → `npm.cmd test` → `mvn.cmd clean verify`。`app/target/multi-management-system.war` をTomcat 11で稼働。CSSは `C/app.css` とimport先から生成し、生成物と配布ライブラリの直接編集を避ける。
2. DB接続は環境変数 `DB_URL`・`DB_USER`・`DB_PASSWORD` が優先。`-Dapp.local.config=絶対パス` のUTF-8ファイルに `db.url`・`db.user`・`db.password`。`APP_COOKIE_SECURE`／`app.cookie.secure` は既定true、HTTP開発時のみfalse。`app/src/main/resources/application.properties` は `session.timeout.seconds=1200`、`db.pool.maximum=5`。写真・PDFフォントの上書きは `-Dmms.student.photos`、`-Dmms.resume.photos`、`-Dmms.pdf.font`。
3. DBは新規専用環境で `ddl/README.md` と `ddl/setup_database.ps1` を参照。既存DBの移行は別手順。検証データは隔離DB・一時ディレクトリ・モックのみに置く。`ddl/reset.cmd` はバックアップを取らず対象DBを削除するため、検証には使用禁止。
4. `/app/{feature}/{operation}` の機能名と操作名の各語は `[a-z][a-z0-9]*`。操作名のみハイフン連結可。例として `settings/student-csv` のPOSTは `J/action/settings/StudentCsvPostAction.java`。Actionはpublic具象クラス＋public引数なしコンストラクタ。`PageView` に渡すJSP名はコード内の固定値。本人・教職員権限、POSTのCSRF、更新時の `row_version`、作成時の `CreateToken` とトランザクション境界を保つ。
5. `feature/*` で作業し `main` への直接コミット・プッシュを避ける。UI変更時は48／64／90rem、明暗、RTL、`prefers-reduced-motion`、キーボード、HTMX履歴復元を点検する。
