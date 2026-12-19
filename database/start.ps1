param([switch]$Demo)
$ErrorActionPreference='Stop'
Set-Location "$PSScriptRoot/../backend"
foreach($line in Get-Content "$PSScriptRoot/../../SOS_Application/.env"){
 if($line -match '^(POSTGRES_DB|POSTGRES_USER|POSTGRES_PASSWORD|POSTGRES_PORT|SOS_CORS_ALLOWED_ORIGINS|SOS_JWT_SECRET)=(.*)$'){
   [Environment]::SetEnvironmentVariable($Matches[1],$Matches[2].Trim('"'),"Process")
 }
}
if($Demo){
 $name='sos-complete-demo-v2'
 if(!(docker ps -a --format '{{.Names}}' | Where-Object {$_ -eq $name})){
   docker run -d --name $name -p 127.0.0.1:55451:5432 -e POSTGRES_PASSWORD -e POSTGRES_USER -e POSTGRES_DB=sos_demo postgres:17-alpine
 }else{docker start $name}
 if($LASTEXITCODE){throw 'Docker'}
 $env:POSTGRES_DB='sos_demo'
 $env:POSTGRES_PORT='55451'
 $env:SOS_JWT_SECRET=[Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(64))
 Start-Sleep 5
}else{docker start sos_application-postgres-1}
$env:DB_URL="jdbc:postgresql://localhost:$($env:POSTGRES_PORT)/$env:POSTGRES_DB"
$env:SERVER_PORT='8080'
$env:JAVA_HOME='C:\Program Files\Java\jdk-21.0.12.1'
.\mvnw.cmd spring-boot:run
