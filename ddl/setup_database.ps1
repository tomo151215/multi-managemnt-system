# Windows PowerShell 5.1 / PowerShell 7. Local development databases only.
[CmdletBinding(DefaultParameterSetName='Install')]
param(
    [ValidatePattern('^[A-Za-z][A-Za-z0-9_]{0,63}$')]
    [string]$Database = 'multi_management_system',
    [ValidatePattern('^[A-Za-z0-9_.-]+$')]
    [string]$User = 'root',
    [ValidateSet('localhost','127.0.0.1')]
    [string]$Server = '127.0.0.1',
    [ValidateRange(1,65535)]
    [int]$Port = 3306,
    [SecureString]$Password,
    [Parameter(ParameterSetName='Install')][switch]$ResetDatabase,
    [Parameter(ParameterSetName='Test',Mandatory)][switch]$CheckOnly,
    [Parameter(ParameterSetName='Connect',Mandatory)][switch]$TestConnection
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
if ($Database -in @('mysql','sys','information_schema','performance_schema','ndbinfo')) {
    throw 'System databases are not valid targets.'
}
$client = (Get-Command mysql.exe -CommandType Application -ErrorAction Stop | Select-Object -First 1).Source
$utf8 = [Text.UTF8Encoding]::new($false,$true)

# Resolve the schema manifest before connecting. Feeding a single batch makes
# errors inside included files fatal, including client versions that continue on SOURCE.
function Read-SchemaBatch {
    $Manifest = 'schema/install.sql'
    $lines = [IO.File]::ReadAllLines((Join-Path $PSScriptRoot $Manifest),$utf8)
    $includes = @{}
    $batch = foreach ($line in $lines) {
        if ($line -match '^SOURCE (schema/(?:tables/)?[a-z0-9_]+\.sql)$') {
            $name = $Matches[1]
            if ($includes.ContainsKey($name)) { throw "Duplicate SOURCE in ${Manifest}: $name" }
            $includes[$name] = $true
            "-- $name"
            [IO.File]::ReadAllText((Join-Path $PSScriptRoot $name),$utf8)
        } elseif ($line -match '^\s*SOURCE\b') {
            throw "Invalid include in $Manifest"
        } else {
            $line
        }
    }
    # An unlisted SQL file would silently be left out of every rebuild.
    $directory = Join-Path $PSScriptRoot (Split-Path -Parent $Manifest)
    foreach ($file in Get-ChildItem -LiteralPath $directory -File -Recurse -Filter '*.sql') {
        $relative = $file.FullName.Substring($PSScriptRoot.Length + 1).Replace('\','/')
        if ($relative -ne $Manifest -and !$includes.ContainsKey($relative)) {
            throw "Missing SOURCE in ${Manifest}: $relative"
        }
    }
    return $batch -join [Environment]::NewLine
}

function Invoke-LocalMySql([string]$Sql) {
    $info = [Diagnostics.ProcessStartInfo]::new()
    $info.FileName = $client
    # Older mysql clients cannot parse --no-login-paths. Point their login file
    # at an unused path so saved credentials and connection options stay disabled.
    $info.EnvironmentVariables['MYSQL_TEST_LOGIN_FILE'] = Join-Path ([IO.Path]::GetTempPath()) ([IO.Path]::GetRandomFileName())
    $info.Arguments = "--no-defaults --protocol=tcp --host=$Server --port=$Port --user=$User --connect-timeout=5 --skip-reconnect --batch --skip-column-names --default-character-set=utf8mb4"
    $info.UseShellExecute = $false
    $info.CreateNoWindow = $true
    $info.RedirectStandardInput = $true
    $info.RedirectStandardOutput = $true
    $info.RedirectStandardError = $true
    $info.StandardOutputEncoding = [Text.Encoding]::UTF8
    $info.StandardErrorEncoding = [Text.Encoding]::UTF8
    $process = [Diagnostics.Process]::new()
    try {
        # Only this mysql client inherits the password. No command-line secret or option file.
        $info.EnvironmentVariables['MYSQL_PWD'] = [Net.NetworkCredential]::new('',$Password).Password
        $process.StartInfo = $info
        [void]$process.Start()
        $info.EnvironmentVariables.Remove('MYSQL_PWD')
        $output = $process.StandardOutput.ReadToEndAsync()
        $errors = $process.StandardError.ReadToEndAsync()
        $bytes = $utf8.GetBytes($Sql + [Environment]::NewLine)
        $writeError = $null
        try { $process.StandardInput.BaseStream.Write($bytes,0,$bytes.Length) }
        catch [IO.IOException] { $writeError = $_ }
        finally { $process.StandardInput.Close() }
        $process.WaitForExit()
        $result = $output.GetAwaiter().GetResult().Trim()
        $reason = $errors.GetAwaiter().GetResult().Trim()
        if ($process.ExitCode -ne 0) {
            if ($result) { Write-Host $result }
            throw "mysql failed. $reason"
        }
        if ($writeError) { throw $writeError }
        return $result
    } finally {
        $process.Dispose()
    }
}

function Get-TargetStatus {
    $row = Invoke-LocalMySql @"
SELECT CONCAT_WS('|',@@server_uuid,@@port,@@read_only,
 (SELECT COUNT(*) FROM information_schema.schemata WHERE schema_name='$Database'),
 (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='$Database'),
 (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='$Database' AND table_name IN ('account','student','staff')),
 (SELECT COUNT(*) FROM information_schema.routines WHERE routine_schema='$Database'),
 (SELECT COUNT(*) FROM information_schema.events WHERE event_schema='$Database'));
"@
    $fields = $row.Split('|')
    if ($fields.Length -ne 8 -or $fields[0] -notmatch '^[a-f0-9-]{36}$' -or
        [int]$fields[1] -ne $Port -or $fields[2] -ne '0') { throw 'Unexpected MySQL server or port, or read-only server.' }
    return $fields
}

$schema = Read-SchemaBatch
$staff = [IO.File]::ReadAllText((Join-Path $PSScriptRoot 'initial_staff.sql'),$utf8)
$initial = [IO.File]::ReadAllText((Join-Path $PSScriptRoot 'verify/initial.sql'),$utf8)
$acceptance = [IO.File]::ReadAllText((Join-Path $PSScriptRoot 'verify/acceptance.sql'),$utf8)
if ($schema -notmatch 'CREATE TABLE' -or $staff -notmatch 'INSERT INTO staff' -or
    $initial -notmatch 'initial_ok' -or $acceptance -notmatch 'acceptance_ok') {
    throw 'Incomplete installation SQL.'
}
$install = "$schema`nSTART TRANSACTION;`n$staff`n$initial`nCOMMIT;"
if ("$install`n$acceptance" -match '(?im)^\s*(SOURCE\b|USE\s|(?:DROP|CREATE)\s+(?:DATABASE|SCHEMA)\b)') {
    throw 'Unexpected database or include command in installation SQL.'
}
Write-Host "MySQL client: $client"
if ($ResetDatabase) {
    Write-Host "RESET: $Server port $Port / $Database. All existing data will be deleted. No backup." -ForegroundColor Yellow
}
if (!$PSBoundParameters.ContainsKey('Password')) {
    $Password = Read-Host "MySQL password for $User on $Server port $Port" -AsSecureString
}
$status = Get-TargetStatus
if ($TestConnection) {
    Write-Host "Connected to $Server port $Port. Target: $Database. No changes made."
    return
}
$exists = $status[3] -eq '1'
$populated = [int]$status[4] + [int]$status[6] + [int]$status[7] -gt 0
if (!$CheckOnly -and $populated) {
    if (!$ResetDatabase) { throw "Database $Database is not empty. See ddl/README.md before using -ResetDatabase." }
    if ($status[5] -ne '3') { throw 'Target does not look like a local multi-management database. No changes made.' }
}

$charset = 'CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci'
# Do not drop or modify anything on an unexpected server, or while the app is using the target.
$guard = @"
SET @ready = IF(@@server_uuid='$($status[0])' AND @@port=$Port AND @@read_only=0
 AND GET_LOCK('mms-setup-local',0)=1, 'DO 0', 'ABORT_SERVER_CHANGED_OR_SETUP_BUSY');
PREPARE preflight FROM @ready;
EXECUTE preflight;
DEALLOCATE PREPARE preflight;
"@

if ($CheckOnly -or ($ResetDatabase -and $exists)) {
    $trial = 'mms_setup_' + [guid]::NewGuid().ToString('N')
    Write-Host 'Checking the schema, initial staff and first registrations in an isolated database...'
    Invoke-LocalMySql "$guard`nCREATE DATABASE $trial $charset;" | Out-Null
    try {
        $report = Invoke-LocalMySql "$guard`nUSE $trial;`n$install`n$acceptance"
        if (!$report.Contains('initial_ok') -or !$report.Contains('acceptance_ok')) {
            throw 'Preflight tests did not finish.'
        }
        Write-Host 'Preflight passed.'
    } finally {
        Invoke-LocalMySql "$guard`nDROP DATABASE $trial;" | Out-Null
    }
    if ($CheckOnly) { return }
}

if ($ResetDatabase -and $exists) {
    $latest = Get-TargetStatus
    if (($status -join '|') -ne ($latest -join '|')) { throw 'Server or target schema changed. Run setup again.' }
    Write-Host "Rebuilding $Database on $Server port $Port. No backup will be created." -ForegroundColor Yellow
    $prepare = @"
SET @idle = IF(NOT EXISTS(SELECT 1 FROM information_schema.processlist
  WHERE db='$Database' AND id<>CONNECTION_ID() AND command<>'Sleep')
  AND NOT EXISTS(SELECT 1 FROM information_schema.innodb_trx WHERE trx_mysql_thread_id<>CONNECTION_ID()),
  'DO 0','ABORT_CLOSE_ACTIVE_DB_SESSIONS');
PREPARE check_idle FROM @idle;
EXECUTE check_idle;
DEALLOCATE PREPARE check_idle;
DROP DATABASE ``$Database``;
CREATE DATABASE ``$Database`` $charset;
"@
} elseif (!$exists) {
    $prepare = "CREATE DATABASE ``$Database`` $charset;"
} else {
    $prepare = ''
}
Write-Host "Installing the schema and one staff account in $Database..."
$report = Invoke-LocalMySql "$guard`n$prepare`nUSE ``$Database``;`n$install"
if (!$report.Contains('initial_ok')) { throw 'Initial state verification did not finish.' }
Write-Host $report
Write-Host "Installed $Database. Students 0 / staff 1." -ForegroundColor Green
