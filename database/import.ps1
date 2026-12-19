param([switch]$Demo)
$ErrorActionPreference = 'Stop'
[Console]::InputEncoding = [Text.UTF8Encoding]::new($false)
[Console]::OutputEncoding = [Text.UTF8Encoding]::new($false)
$OutputEncoding = [Text.UTF8Encoding]::new($false)

if ($Demo) {
    $container = 'sos-complete-demo-v2'
    $db = 'sos_demo'
    $script = 'seed-demo.sql'
    $user = 'postgres'
} else {
    $container = 'sos_application-postgres-1'
    $db = $env:POSTGRES_DB
    if (-not $db) { $db = 'sos' }
    $user = $env:POSTGRES_USER
    if (-not $user) { $user = 'sos_app' }
    $script = 'seed-national.sql'
}

$sqlPath = Join-Path $PSScriptRoot $script
$sqlContent = [System.IO.File]::ReadAllText($sqlPath, [System.Text.Encoding]::UTF8)
$sqlContent | docker exec -i $container sh -c "psql -v ON_ERROR_STOP=1 -U $user -d $db"
if ($LASTEXITCODE) { throw "Import SQL interrompu pour $script" }
Write-Host "Import réussi pour $script sur la base $db"
