# 検証DBの復旧試験

[要件定義書](./要件定義書.md) §12.2〜12.4、§13.2 に対応する。この手順は開発チームのローカルDBを消去して作り直す操作から独立している。通常の一括導入ではバックアップを作成しない。

## 現行構成での照合基準

- 52表、2ビュー、3関数、15手続き、54トリガー、外部キー86、CHECK制約93。学校暦と実施済み授業の両ビュー、および年度登録時の全日付生成を確認する。
- [初期データ](../ddl/README.md)は生徒60人、教職員10人。学校日1,461日、学校独自の予定29件、開校区分の例外144日、授業19,141件、出欠60,373件、校内予約36件、応募案件241件、選考878件、資格受験234件。初期検査は53項目、[受入SQL](../ddl/verify/acceptance.sql) は31項目を確認する。受入テスト完了時には `acceptance_ok` が出力される。
- 初期状態は生徒の写真59枚とプロフィール画像2枚。履歴書写真3件は本人のデモ顔写真と共通で、所有者・保存キー・バイト数も照合する。
- 再試験の所要時間は対象データと実行環境に依存する。取得したダンプのSHA-256と実測時間を実行ごとに記録し、復元直後の再ダンプと比較する。運用環境の4時間以内の復旧および任意時点までの復旧は別途検証する。

## 2026年12月16日の再検証

MySQL 8.0.44 の隔離環境で空の別スキーマに復元した。mysql クライアントで `--comments` を指定して手続き・トリガーの内部コメントを保持したところ、復元前後の再ダンプの SHA-256 が一致した。復元先作成から再ダンプ照合まで約5.56秒。復元先の受入SQLも30項目が通過した。翌17日までに実施済み選考の再予約を拒否する検査を加え、新規構築と復元先への更新SQL適用の両方で31項目の成功を確認した。この計測は実運用での障害検知・画像領域復元・サービス再開の時間を含まない。

## 再試験の準備

1. リポジトリのルートで作業する。MySQL 8.0.46を `app/target/qa-mysql/mysql-8.0.46-winx64` に展開し、空の `app/target/qa-mysql/data` を専用に初期化する。待受は `127.0.0.1:55750`、日本時間 `+09:00` とし、X Protocol と外部ファイル取込を無効にする。既存サーバーのポート、設定、データ領域は使用しない。
2. 専用インスタンスでのみ有効な接続設定を、アクセスを制限した `app/target/qa-mysql/admin.cnf` の `[client]` に用意する。接続先をTCP、上記ホスト・ポートに固定する。資格情報、SQLダンプ、画像、取込ログはコミット・外部送信しない。試験用の作業場所は `mvn clean` で消えるため、運用バックアップの保存先には使わない。
3. [検証DBの作成手順](別PCへの移行手順.md#3-a-現行ddlとデモデータで検証dbを作る) に従い、この専用サーバー上の新しい `qa_multi` に現行DDLとデモデータを入れる。`ddl/setup_database.ps1` に `-Server 127.0.0.1 -Port 55750 -Database qa_multi` を明示し、リセットは指定しない。初期検査53件と `ddl/verify` の受入・参照SQLを確認し、照合用に出力を保存する。業務DBにデモ検査を適用しない。
4. 取得中はアプリの更新操作、DDL変更、ファイルの更新を止める。以下は **専用サーバーの初期データ用** のPowerShell例。未使用の復元先名と空の出力先を使う。失敗時に既存スキーマを削除してやり直さない。

## 取得と復元

```powershell
$ErrorActionPreference = 'Stop'
$qa = (Resolve-Path 'app/target/qa-mysql').Path
$bin = Join-Path $qa 'mysql-8.0.46-winx64\bin'
$config = "--defaults-file=$qa\admin.cnf"
$env:MYSQL_TEST_LOGIN_FILE = Join-Path $qa 'unused.mylogin.cnf'
$sql = 'SELECT @@datadir,@@bind_address,@@port,VERSION(),@@session.time_zone'
$identity = & "$bin\mysql.exe" $config --batch --raw --skip-column-names -e $sql
if ($LASTEXITCODE -ne 0) { throw '専用DBに接続できません' }
$fields = $identity.Split([char]9)
if ($fields[0].TrimEnd('\') -ne "$qa\data" -or $fields[1] -ne '127.0.0.1' -or
    $fields[2] -ne '55750' -or $fields[3] -ne '8.0.46' -or $fields[4] -ne '+09:00') {
    throw '検証専用の接続先と一致しません'
}
$opts = @('--single-transaction','--quick','--skip-lock-tables','--skip-add-locks',
          '--order-by-primary','--no-tablespaces','--hex-blob','--default-character-set=utf8mb4',
          '--set-gtid-purged=OFF','--routines','--events','--triggers','--skip-dump-date','--skip-comments')
function Export-VerificationSnapshot([string]$schema, [string]$path) {
    if (Test-Path -LiteralPath $path) { throw '出力先に既存ファイルがあります' }
    & "$bin\mysqldump.exe" $config @opts "--result-file=$path" $schema
    if ($LASTEXITCODE -ne 0 -or (Get-Item -LiteralPath $path).Length -eq 0) { throw '取得失敗' }
    (Get-FileHash -Algorithm SHA256 -LiteralPath $path).Hash
}
$file = "$qa\initial.sql"
$digest = Export-VerificationSnapshot 'qa_multi' $file
[IO.File]::WriteAllText("$qa\initial.sha256", $digest)

$timer = [Diagnostics.Stopwatch]::StartNew()
if ((Get-FileHash -Algorithm SHA256 -LiteralPath $file).Hash -ne [IO.File]::ReadAllText("$qa\initial.sha256")) {
    throw 'ダンプの破損を検出しました'
}
if (Select-String -LiteralPath $file -Pattern '^\s*(USE |(?:CREATE|DROP) DATABASE )|qa_multi' -Quiet) {
    throw '元スキーマへの参照を確認してください'
}
& "$bin\mysql.exe" $config -e 'CREATE DATABASE qa_restore CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci'
if ($LASTEXITCODE -ne 0) { throw '復元先を新規作成できません' }

function Invoke-RestoreCheck([string]$path, [string]$label) {
    $options = @{
        FilePath = "$bin\mysql.exe"
        ArgumentList = @(('"' + $config + '"'), '--default-character-set=utf8mb4',
                         '--database=qa_restore', '--comments', '--batch', '--raw')
        RedirectStandardInput = $path
        RedirectStandardOutput = "$qa\$label.out"
        RedirectStandardError = "$qa\$label.err"
        WindowStyle = 'Hidden'
        Wait = $true
        PassThru = $true
    }
    $p = Start-Process @options
    if ($p.ExitCode -ne 0) { throw "失敗した処理 $label" }
}
Invoke-RestoreCheck $file 'restore'
$timer.Elapsed
if ((Export-VerificationSnapshot 'qa_restore' "$qa\restored.sql") -ne $digest) {
    throw '元データと再ダンプが異なります'
}
foreach ($test in @('acceptance', 'read_paths')) {
    Invoke-RestoreCheck (Resolve-Path "ddl/verify/$test.sql").Path "restore-$test"
}
$timer.Elapsed
```

## 復元判定と運用時の確認

- **受入SQLより先に再ダンプする。** 受入SQLではテスト用手続きを作成し、一時的に業務データを書き換える。ロールバック後も採番値が進むことがある。エラー、ハッシュ不一致、件数差があれば切替を保留し、元DBを維持する。
- `restore-acceptance.out` の `passed` が31件あること、完了マーカーがあることを確認する。`restore-read_paths.out` は各 `EXPLAIN` の次の行で `actual time` に続く `rows` と `loops` を照合する。計測時間は実行ごとに変わるため照合しない。出欠・成績・旧予約・応募履歴などの代表値も確認する。
- `student.photo_key`、`resume_photo.storage_key`、`profile_image.image_path` から実ファイルを照合する。今回の同梱画像は `app/src/main/webapp/WEB-INF/student-photos/demo` と `app/src/main/webapp/assets/images/profile` にある。保存キーは許可した相対パス内に限定し、重複を除いて別ディレクトリへ退避・復元する。取得時と復元時の `Get-FileHash -Algorithm SHA256`、写真の所有者と `resume_photo.byte_size` を突き合わせる。
- 運用時はアップロードした学籍写真と履歴書写真も同一時点で退避する。保存場所は `mms.student.photos` と `mms.resume.photos`、未設定なら `app.local.config` と同じディレクトリ配下の `student-photos` と `resume-photos`。利用者権限、関数・手続き・ビューの定義者、接続設定と鍵の保管および復旧は別途管理する。
- 学校の運用ではバックアップ後の更新を復元できるログや保管方式、保管先の分離、権限制限と復旧訓練を別途確認する。バックアップ頻度は要件で固定されていない。復旧後はログイン、本人以外の情報へのアクセス制御、画面と帳票を確認し、障害中の紙の出席簿を教職員が転記する。既存記録の上書き警告を確認し、転記者本人が原本と照合する。
- 検証終了時は接続元のアプリを止め、専用サーバー識別情報を再確認してから、そのインスタンスに対してのみ `mysqladmin shutdown` を実行する。停止ログとプロセス終了を確認してから一時作業場所を片付ける。
