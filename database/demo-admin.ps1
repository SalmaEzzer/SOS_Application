# Only provision a new local fixture. Existing accounts are never promoted.
$ErrorActionPreference = "Stop"
$base = "http://localhost:8080/api/v1"
if(-not ((Invoke-RestMethod "$base/locations/regions").code -contains "DEMO_RSK")){throw "Démarrez le backend de démonstration et importez ses données."}
$email = "dashboard-$([guid]::NewGuid())@example.invalid"
$secret = Read-Host "Nouveau mot de passe du compte ADMIN de démonstration (12 caractères minimum)" -AsSecureString
$payload = @{email=$email; password=[Net.NetworkCredential]::new("",$secret).Password} | ConvertTo-Json
$created = Invoke-RestMethod "$base/auth/register" -Method Post -ContentType application/json -Body $payload
$id = [guid]$created.user.id
if($created.user.email -ne $email){throw "Compte inattendu"}
$sql = "INSERT INTO sos.user_roles(user_id,role_id) SELECT u.id,r.id FROM sos.users u CROSS JOIN sos.roles r WHERE u.id='$id' AND u.email='$email' AND r.code='ADMIN' AND current_database()='sos_demo' RETURNING user_id;"
$result = $sql | docker exec -i sos-complete-demo-v2 sh -c 'psql -At -v ON_ERROR_STOP=1 -U $POSTGRES_USER -d sos_demo'
if($LASTEXITCODE -or $result -notcontains $id.ToString()){throw "Vérifiez le serveur de démonstration."}
Write-Host "Compte de démonstration : $email"
