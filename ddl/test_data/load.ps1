[CmdletBinding(DefaultParameterSetName = 'Password')]
param(
    [string]$Database = 'multi_management_system',
    [Parameter(Mandatory = $true, ParameterSetName = 'LoginPath')]
    [string]$LoginPath,
    [Parameter(ParameterSetName = 'Password')]
    [string]$User = 'root',
    [string]$Server = 'localhost',
    [int]$Port = 3306
)

# バッチ入力を1接続で処理する。途中のSQLエラーでmysqlが終了すると未確定分はロールバックされる。
$ErrorActionPreference = 'Stop'
$OutputEncoding = [System.Text.UTF8Encoding]::new($false)
[string[]]$connection = if ($PSCmdlet.ParameterSetName -eq 'LoginPath') {
    @("--login-path=$LoginPath")
} else {
    @("--user=$User", '--password')
}
if ($PSCmdlet.ParameterSetName -eq 'Password' -or $PSBoundParameters.ContainsKey('Server')) {
    $connection += "--host=$Server"
}
if ($PSCmdlet.ParameterSetName -eq 'Password' -or $PSBoundParameters.ContainsKey('Port')) {
    $connection += "--port=$Port"
}
$files = Get-ChildItem -LiteralPath $PSScriptRoot -Filter '*.sql' -File | Sort-Object Name
$files | ForEach-Object { [System.IO.File]::ReadAllText($_.FullName) } |
    & mysql @connection '--skip-force' '--skip-reconnect' '--default-character-set=utf8mb4' "--database=$Database"
if ($LASTEXITCODE -ne 0) {
    throw "mysql exited with status $LASTEXITCODE. The fixture transaction was rolled back."
}
