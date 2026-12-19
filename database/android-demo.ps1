$ErrorActionPreference='Stop'
Set-Location "$PSScriptRoot/.."
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
$adb="$env:ANDROID_HOME\platform-tools\adb.exe"
$serial='emulator-5554'
$pkg='com.supmti.sos_application'
if(-not ((Invoke-RestMethod 'http://localhost:8080/api/v1/locations/regions').code -contains 'DEMO_RSK')) {
 throw 'Importez les données dans le serveur de démonstration.'
}
if(-not ((& $adb -s $serial shell pm list users) -match 'UserInfo\{10:SOS-Integration:')) {
 throw 'Profil Android de démonstration introuvable sur Medium Phone.'
}
& $adb -s $serial shell am switch-user 10
Start-Sleep 5
if((& $adb -s $serial shell am get-current-user) -ne '10'){throw 'Profil non actif'}
& $adb -s $serial shell input keyevent KEYCODE_WAKEUP
& $adb -s $serial shell wm dismiss-keyguard
.\gradlew.bat :app:assembleDebug '-PSOS_API_BASE_URL_DEBUG=http://10.0.2.2:8080/api/v1/' --max-workers=2
if($LASTEXITCODE){throw 'Compilation interrompue'}
& $adb -s $serial install -r --user 10 app/build/outputs/apk/debug/app-debug.apk
if($LASTEXITCODE){throw 'Installation interrompue'}
& $adb -s $serial shell am start --user 10 -W -n "$pkg/.MainActivity"
