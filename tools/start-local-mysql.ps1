$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
$mysqlBin = 'C:\Program Files\MySQL\MySQL Server 8.4\bin'
$mysqlDir = Join-Path $projectRoot 'storage\mysql-local'
$serverConfig = Join-Path $mysqlDir 'my.ini'
$clientConfig = Join-Path $mysqlDir 'client.ini'
if (!(Test-Path -LiteralPath $serverConfig) -or !(Test-Path -LiteralPath $clientConfig)) {
    throw 'Local MySQL is not configured. See docs/MySQL-local.md.'
}
function Test-LocalDatabase {
    $ErrorActionPreference = 'SilentlyContinue'
    & "$mysqlBin\mysql.exe" "--defaults-file=$clientConfig" --connect-timeout=2 --batch --skip-column-names --execute='SELECT 1' 2>$null | Out-Null
    return $LASTEXITCODE -eq 0
}
if (Test-LocalDatabase) {
    Write-Host 'Local MySQL is ready on 127.0.0.1:3307.'
    exit 0
}
$listener = Get-NetTCPConnection -State Listen -LocalPort 3307 -ErrorAction SilentlyContinue
if ($listener) { throw 'Port 3307 is already in use. No existing server was changed.' }
Start-Process -FilePath "$mysqlBin\mysqld.exe" -ArgumentList "--defaults-file=`"$serverConfig`"" -WindowStyle Hidden
for ($attempt = 0; $attempt -lt 30; $attempt++) {
    Start-Sleep -Seconds 1
    if (Test-LocalDatabase) {
        Write-Host 'Local MySQL started on 127.0.0.1:3307.'
        exit 0
    }
}
throw 'Local MySQL did not become ready. Check storage/mysql-local/server.err.'
