# SOS local — Windows, PowerShell 7

Utiliser le dossier C:\Users\user\SOS_Complete. La branche locale feature/sos-complete-integration contient des modifications non commitées. Garder le dossier voisin SOS_Application et son .env privé. Le script lit ses variables, sans les copier dans le dépôt.

## Démarrage de la démonstration

Ne pas démarrer deux serveurs sur 8080. Si le serveur tourne déjà, vérifier son mode avec (Invoke-RestMethod http://localhost:8080/api/v1/locations/regions).code. DEMO_RSK identifie la démonstration.

Terminal 1, après démarrage complet de Docker Desktop

~~~powershell
cd C:\Users\user\SOS_Complete
docker desktop start
pwsh -File .\database\start.ps1 -Demo
~~~

Le script utilise le conteneur sos-complete-demo-v2 sur 127.0.0.1:55451 et Spring Boot sur 8080. Flyway initialise le schéma. La clé de session de démonstration change au redémarrage. Se reconnecter si nécessaire.

Terminal 2, après le démarrage de Spring

~~~powershell
cd C:\Users\user\SOS_Complete
pwsh -File .\database\import.ps1 -Demo
pwsh -File .\database\demo-admin.ps1
cd admin
npm.cmd run dev
~~~

Le script demo-admin est facultatif. Il inscrit un nouveau compte de test à chaque exécution et lui affecte le rôle ADMIN uniquement dans sos_demo. Conserver son adresse affichée et le mot de passe choisi. Utiliser http://localhost:5173. Les dépendances sont installées. Si nécessaire, lancer npm.cmd ci dans admin.

Terminal 3, uniquement si Medium Phone est arrêté

~~~powershell
Start-Process "$env:LOCALAPPDATA\Android\Sdk\emulator\emulator.exe" -ArgumentList '-avd Medium_Phone -no-snapshot-load -no-snapshot-save -port 5554'
~~~

Après démarrage de Medium Phone API 37

~~~powershell
cd C:\Users\user\SOS_Complete
pwsh -File .\database\android-demo.ps1
~~~

Accepter la demande réseau locale en Debug si elle apparaît. Le profil 10 SOS-Integration isole les données Android. Android partage toutefois le binaire installé entre les profils du même émulateur. Pour revenir au profil initial, utiliser adb shell am switch-user 0. Le projet initial reste dans SOS_Application.

## Parcours

Accueil → Pharmacies → Pharmacie Atlas → fiche. Tester les favoris avec un compte inscrit sur ce serveur. Carte → Utiliser ma position et rechercher. Les ressources de démonstration sont fictives. Pour placer le GPS simulé à proximité, utiliser uniquement sur cet émulateur de test

~~~powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" -s emulator-5554 emu geo fix -6.84 34.02
~~~

Les distances affichées sont à vol d’oiseau. Les itinéraires ouvrent une application externe. SOS reste vide en l’absence de contacts officiels admissibles.

## Base locale hors démonstration

Arrêter uniquement le processus Spring de démonstration avant de changer de mode. Conserver les volumes. Dans deux terminaux distincts depuis le worktree

~~~powershell
pwsh -File .\database\start.ps1
~~~

~~~powershell
pwsh -File .\database\import.ps1
~~~

Le conteneur sos_application-postgres-1 utilise 5432. Les deux imports sont transactionnels et rejouables. Les coordonnées, contacts, horaires et validations absents sont laissés vides. L’import RSK conserve quatre établissements en brouillon. Les codes internes et les libellés traduits sont éditoriaux. Les références sont dans database/seed-rsk.sql.

- [HCP, région RSK](https://www.hcp.ma/region-rabat/docs/docs/Region%20RSK-3.pdf)
- [HCP, monographie arabe](https://www.hcp.ma/file/229633/)
- [CHU Ibn Sina, établissements cités en mars 2025](https://churabat.ma/actualites/visites-daccompagnement-pour-une-meilleure-coordination-des-structures-de-sante-de-la-region-rsk/)

## Tests

Les tests PostgreSQL nécessitent uniquement le conteneur isolé sos-complete-tests sur 55432 avec sos_auth_test et sos_m4_test. Ne pas substituer un autre serveur. Les suites Android instrumentées écrivent dans les sessions et sont réservées au profil isolé.

~~~powershell
cd C:\Users\user\SOS_Complete\backend
$env:JAVA_HOME='C:\Program Files\Java\jdk-21.0.12.1'
.\mvnw.cmd test "-Dsos.integration=true"
cd ..
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:assembleRelease '-PSOS_API_BASE_URL_RELEASE=https://example.invalid/api/v1/' --max-workers=1
cd admin
npm.cmd run build
npm.cmd test
npm.cmd run lint
~~~

L’URL HTTPS factice sert uniquement à vérifier la compilation Release. La distribution nécessite une URL réelle et une signature.
