param([switch]$Demo)
$ErrorActionPreference='Stop'
$OutputEncoding=[Text.UTF8Encoding]::new($false)
if($Demo){
 Get-Content -Raw -Encoding utf8 "$PSScriptRoot/seed-demo.sql" | docker exec -i sos-complete-demo-v2 sh -c 'psql -v ON_ERROR_STOP=1 -U $POSTGRES_USER -d sos_demo'
}else{
 Get-Content -Raw -Encoding utf8 "$PSScriptRoot/seed-rsk.sql" | docker exec -i sos_application-postgres-1 sh -c 'psql -v ON_ERROR_STOP=1 -U $POSTGRES_USER -d $POSTGRES_DB'
}
if($LASTEXITCODE){throw 'Import SQL interrompu'}
