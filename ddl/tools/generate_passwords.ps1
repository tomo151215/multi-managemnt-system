# Run only to refresh the bundled bcrypt hashes, not on every DB installation.
[CmdletBinding()]
param()
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '../..')).Path
$war = Join-Path $root 'app/target/multi-management-system/WEB-INF'
& mvn.cmd -q -f (Join-Path $root 'app/pom.xml') '-DskipTests' package
if ($LASTEXITCODE -ne 0) { throw 'Maven build failed.' }
$sql = @(& java.exe -cp "$war/classes;$war/lib/*" jp.m.multi.tools.PasswordHashCli --demo-accounts)
if ($LASTEXITCODE -ne 0 -or $sql.Count -ne 72 -or
    @($sql -match "^    \('STUDENT',").Count -ne 60 -or @($sql -match "^    \('STAFF',").Count -ne 10) {
    throw 'Demo hash generation failed. Existing SQL was not overwritten.'
}
$target = Join-Path $root 'ddl/seed/01_passwords.sql'
[IO.File]::WriteAllLines($target, [string[]]$sql, [Text.UTF8Encoding]::new($false))
Write-Host 'Generated 70 bcrypt hashes.'
