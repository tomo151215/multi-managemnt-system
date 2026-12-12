[CmdletBinding()]
param(
    [string]$Database = 'multi_management_system',
    [string]$User = 'root',
    [string]$Server = 'localhost',
    [int]$Port = 3306,
    [switch]$ResetDatabase
)

$ErrorActionPreference = 'Stop'
$ddlRoot = $PSScriptRoot
$password = Read-Host "MySQL password for $User" -AsSecureString
$passwordText = [Runtime.InteropServices.Marshal]::PtrToStringBSTR(
    [Runtime.InteropServices.Marshal]::SecureStringToBSTR($password))
$configFile = Join-Path ([IO.Path]::GetTempPath()) "mysql-$([guid]::NewGuid()).cnf"

function Invoke-SqlFile([string]$file) {
    Write-Host "Executing $(Split-Path $file -Leaf)"
    $quotedFile = '"' + $file + '"'
    $args = "--defaults-extra-file=`"$configFile`" --default-character-set=utf8mb4 --database=$Database < $quotedFile"
    Push-Location $ddlRoot
    try { cmd.exe /d /c "mysql $args" }
    finally { Pop-Location }
    if ($LASTEXITCODE -ne 0) { return $false }
    return $true
}

try {
    $config = @"
[client]
user=$User
password=$passwordText
host=$Server
port=$Port
"@
    [IO.File]::WriteAllText($configFile, $config, [Text.UTF8Encoding]::new($false))

    if ($ResetDatabase) {
        Write-Host "Resetting database '$Database'..." -ForegroundColor Yellow
        $resetSql = "DROP DATABASE IF EXISTS ``$Database``; CREATE DATABASE ``$Database`` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
        cmd.exe /d /c "mysql --defaults-extra-file=`"$configFile`" --default-character-set=utf8mb4 -e `"$resetSql`""
        if ($LASTEXITCODE -ne 0) { throw 'Database reset failed.' }
    } else {
        $createSql = "CREATE DATABASE IF NOT EXISTS ``$Database`` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
        cmd.exe /d /c "mysql --defaults-extra-file=`"$configFile`" --default-character-set=utf8mb4 -e `"$createSql`""
        if ($LASTEXITCODE -ne 0) { throw 'Database creation failed.' }
    }

    # create_features.sql is the schema master file. It uses SOURCE commands
    # and must be executed by the mysql client, not as an ordinary SQL file.
    $baseFiles = @(
        'tables/create_profile_image_table.sql',
        'tables/create_account_table.sql',
        'tables/create_student_table.sql',
        'tables/create_staff_table.sql'
    )
    foreach ($name in $baseFiles) {
        $file = Join-Path $ddlRoot $name
        if (-not (Invoke-SqlFile $file)) { throw "Failed: $name" }
    }

    # create_features.sql is an ordered manifest. Execute each SOURCE target
    # directly because SOURCE is a mysql-client command, not SQL syntax.
    $featuresFile = Join-Path $ddlRoot 'create_features.sql'
    $featureTargets = Get-Content -LiteralPath $featuresFile |
        Where-Object { $_ -match '^\s*SOURCE\s+(.+?)\s*$' } |
        ForEach-Object { $Matches[1].Trim() }
    foreach ($target in $featureTargets) {
        $file = Join-Path $ddlRoot $target
        if (-not (Test-Path -LiteralPath $file)) { throw "Missing schema file: $target" }
        if (-not (Invoke-SqlFile $file)) { throw "Failed: $target" }
    }

    Write-Host 'All tables were created successfully.' -ForegroundColor Green
    $fixtureFiles = Get-ChildItem (Join-Path $ddlRoot 'test_data') -Filter '*.sql' -File | Sort-Object Name
    $fixtureSql = Join-Path ([IO.Path]::GetTempPath()) "mysql-fixtures-$([guid]::NewGuid()).sql"
    try {
        $fixtureParts = foreach ($fixture in $fixtureFiles) {
            "-- $($fixture.Name)"
            [IO.File]::ReadAllText($fixture.FullName)
        }
        [IO.File]::WriteAllText($fixtureSql, ($fixtureParts -join [Environment]::NewLine), [Text.UTF8Encoding]::new($false))
        Write-Host 'Loading test data...'
        $quotedFixture = '"' + $fixtureSql + '"'
        cmd.exe /d /c "mysql --defaults-extra-file=`"$configFile`" --default-character-set=utf8mb4 --database=$Database < $quotedFixture"
        if ($LASTEXITCODE -ne 0) { throw 'Test data loading failed.' }
        Write-Host 'All tables and test data were prepared successfully.' -ForegroundColor Green
    }
    finally {
        if (Test-Path $fixtureSql) { Remove-Item $fixtureSql -Force }
    }
}
finally {
    $passwordText = $null
    if (Test-Path $configFile) { Remove-Item $configFile -Force }
}
