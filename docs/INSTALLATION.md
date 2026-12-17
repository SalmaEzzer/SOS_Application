# Installation et démarrage

## État du dépôt

L'application Android (`app/`), la fondation backend (`backend/`) et la fondation Admin React (`admin/`) sont présentes. PostgreSQL se lance avec Docker Compose. Les modules métier d'administration restent préparatoires. Aucune ressource SOS réelle ou donnée métier n'est fournie.

## Admin Web

Prérequis : Node.js 20.19+ (ou 22.12+) et npm. Ouvre un terminal dans `admin/` :

```powershell
npm ci
npm run dev
```

`npm ci` installe exactement les versions du lockfile. `npm run dev` lance l'interface sur `http://localhost:5173` et relaie `/api/v1` vers le backend local sur le port 8080; démarre PostgreSQL et Spring Boot comme indiqué ci-dessous. La page de connexion n'accepte que les comptes auxquels le backend a confirmé le rôle ADMIN.

Vérifications du frontend :

```powershell
npm run build
npm run lint
npm test
```

Pour une autre API en développement, copie `.env.example` vers `.env.local` dans `admin/` et renseigne `VITE_API_BASE_URL`. Les variables `VITE_*` sont publiques une fois intégrées au site : n'y place aucun secret, mot de passe ou jeton. En production, l'interface et l'API doivent utiliser HTTPS; configure une URL d'API HTTPS ou un proxy same-origin sécurisé. Ne déploie pas le serveur Vite comme serveur de production.

## Android

1. Installer Android Studio et le JDK 17 minimum utilisé par Android Gradle Plugin 9.5. Le wrapper utilise Gradle 9.6.0 ; sa configuration de daemon demande Java 25.
2. Ouvrir la racine du dépôt dans Android Studio et laisser Gradle synchroniser les dépendances.
3. Fournir le chemin du SDK Android dans la configuration locale Android Studio ou `local.properties` (ce fichier reste local et ne doit pas être commité).
4. Lancer la configuration `app` sur un émulateur ou appareil de développement.

La configuration du dépôt utilise Android Gradle Plugin 9.5.2 avec Kotlin intégré à AGP 9, Compose Compiler 2.4.10, Compose BOM 2026.09.00, Navigation Compose 2.10.2 et SDK Android compile/target 37 (min 24). En cas de message Java incompatible, sélectionner le JDK 25 configuré pour Gradle dans Android Studio : **Settings > Build, Execution, Deployment > Build Tools > Gradle > Gradle JDK**.

Pour lancer dans Android Studio : ouvrir la racine `SOS_Application`, attendre « Sync Project with Gradle Files », sélectionner la configuration `app`, choisir un émulateur/API 24+ ou appareil, puis cliquer sur Run. La première compilation requiert le téléchargement des dépendances et les SDK API 37/Build Tools requis.

En ligne de commande PowerShell, depuis la racine :

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:connectedDebugAndroidTest
```

La dernière commande demande un appareil ou émulateur connecté. L’APK debug se trouve après compilation dans `app/build/outputs/apk/debug/app-debug.apk`.

### Tester la connexion au backend

Le backend doit écouter sur le port 8080 et PostgreSQL doit être démarré selon les instructions ci-dessous. Pour l'émulateur Android standard, l'adresse de l'hôte est déjà configurée : `http://10.0.2.2:8080/api/v1/`. Lance le backend, démarre un AVD, puis ouvre l'application debug et touche l'icône nuage de la page d'accueil pour accéder au diagnostic réseau. Cet écran n'est disponible que dans les builds debug.

Depuis cet écran, vérifie `GET /health`, inscris un compte de test avec une adresse dédiée et un mot de passe de test d'au moins 12 caractères, connecte-toi, charge le profil, renouvelle la session puis déconnecte-toi. N'utilise pas le compte ou le mot de passe d'une personne réelle. Après déconnexion, l'état doit redevenir « Invité ». Pour vérifier l'indisponibilité, arrête seulement le processus Spring Boot puis relance le test health : l'écran doit signaler l'absence de connexion et conserver la session si elle était active. Relance ensuite le backend. Ne supprime aucun volume Docker pour ces vérifications.

Pour un appareil physique, le téléphone et l'ordinateur doivent être sur le même réseau local. Fournis l'adresse IPv4 privée de l'ordinateur, par exemple avec une propriété Gradle temporaire :

```powershell
.gradlew.bat :app:installDebug -PSOS_API_BASE_URL_DEBUG=http://192.168.1.25:8080/api/v1/
```

Remplace l'adresse d'exemple par l'adresse locale réelle et autorise le port 8080 dans le pare-feu du poste si nécessaire. La configuration debug refuse HTTP pour les hôtes publics. Pour une release, définis `SOS_API_BASE_URL_RELEASE=https://<hote-api>/api/v1/` dans la configuration locale Gradle; le build release échoue si la propriété est absente ou ne commence pas par HTTPS, et l'application vérifie aussi l'URL au démarrage. Ne place aucun secret dans les propriétés d'URL.

Le diagnostic est une aide de développement, pas un écran final d'inscription/connexion. Les mots de passe ne sont pas conservés par le repository ou le stockage de session.

## Backend et PostgreSQL

### Prérequis

- JDK 21. Vérifier la version utilisée par Maven avec `mvn -version` ; la ligne `Java version` doit indiquer 21. Le backend contient Maven Wrapper, donc Maven n'a pas besoin d'être installé pour la suite.
- Docker Desktop avec le moteur Linux démarré. Vérifier avec `docker info` et `docker compose version`.
- Git pour récupérer le dépôt.
- Une clé JWT locale en Base64 d'au moins 32 octets; elle est obligatoire pour démarrer le backend.

### Préparer la configuration locale

Depuis la racine du dépôt, vérifie d'abord si le fichier local existe :

```powershell
Test-Path .env
```

Si la commande répond `False`, copie le modèle :

```powershell
Copy-Item .env.example .env
```

Si elle répond `True`, garde le fichier existant et ne relance pas `Copy-Item`. Ouvre `.env` et remplace la valeur exemple de `POSTGRES_PASSWORD` par un mot de passe local fort. Ce fichier est ignoré par Git. Ne partage pas son contenu et ne mets jamais de secret dans `.env.example`.

Génère une clé JWT locale dans PowerShell :

```powershell
$jwtBytes = [System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32)
$jwtSecret = [Convert]::ToBase64String($jwtBytes)
$jwtSecret
```

Copie la valeur affichée dans la variable `SOS_JWT_SECRET` du fichier `.env` local. Ne la colle pas dans un ticket, un chat, Git ou `.env.example`. L'application refuse de démarrer si la variable est vide, invalide ou trop courte.

### Démarrer PostgreSQL

Toujours depuis la racine du dépôt :

```powershell
docker compose up -d postgres
```

Cette commande télécharge l'image si nécessaire et démarre PostgreSQL en arrière-plan. Le volume Docker `sos-postgres-data` conserve les données après l'arrêt du conteneur. Vérifie l'état et le contrôle de disponibilité :

```powershell
docker compose ps
docker compose logs postgres
```

Dans `docker compose ps`, attends l'état `healthy`. La commande `logs` affiche les messages du serveur pour diagnostiquer un problème de démarrage.

### Compiler et tester le backend

Depuis le dossier `backend` :

```powershell
cd backend
.\mvnw.cmd test
.\mvnw.cmd package
```

`mvnw.cmd` est le Maven Wrapper versionné du projet; il installe Maven 3.9.16 au premier lancement. `test` compile le code et exécute les tests unitaires. `package` construit aussi le JAR dans `backend/target/`. Utilise Java 21; vérifie le JDK actif avec `mvn -version` si Maven ne démarre pas.

Les neuf tests d'intégration auth/PostgreSQL sont activés à la demande contre une base **jetable en mémoire**. Dans un premier terminal, depuis n'importe quel dossier, démarre une base sans volume :

```powershell
docker run --rm --name sos-auth-pg-test -e POSTGRES_DB=sos_auth_test -e POSTGRES_USER=sos_test -e POSTGRES_PASSWORD=auth-test-only -p 55432:5432 --tmpfs /var/lib/postgresql/data postgres:17-alpine
```

Dans un deuxième terminal, depuis `backend`, exécute :

```powershell
.\mvnw.cmd test "-Dsos.integration=true"
```

Flyway applique V1 à V8 sur cette base vierge et Hibernate vérifie le mapping. Après le test, `Ctrl+C` dans le terminal Docker arrête et supprime le conteneur jetable et ses données en mémoire. Cette procédure n'utilise pas le volume persistant `sos-postgres-data` du projet.

### Lancer l'API en développement

Dans le dossier `backend`, lance :

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Le profil `dev` active Swagger et les origines CORS de développement. Le backend lit le fichier `.env` à la racine pour se connecter à PostgreSQL. Vérifie l'API dans un deuxième terminal :

```powershell
Invoke-RestMethod http://localhost:8080/api/v1/health
```

La réponse attendue est `status: UP` et `service: sos-backend`. Swagger est disponible à <http://localhost:8080/swagger-ui/index.html> et OpenAPI à <http://localhost:8080/v3/api-docs>.

Au premier démarrage, Flyway applique les migrations V2 à V8 après V1. Vérifie l'historique et la liste des tables depuis la racine du dépôt :

```powershell
docker compose exec -T postgres psql -U sos_app -d sos -c "SELECT version, description, success FROM sos.flyway_schema_history ORDER BY installed_rank;"
docker compose exec -T postgres psql -U sos_app -d sos -c "SELECT tablename FROM pg_tables WHERE schemaname = 'sos' ORDER BY tablename;"
```

Les rôles `USER` et `ADMIN` sont les seules lignes de référence ajoutées. Les tables de régions, villes, catégories, ressources, services/contacts d'urgence, sources officielles, favoris, propositions et signalements commencent vides. Aucun numéro d'urgence n'est livré.

Pour arrêter l'API, utilise `Ctrl+C` dans son terminal. Pour arrêter PostgreSQL sans supprimer les données : depuis la racine, lance `docker compose stop postgres`. Pour arrêter et retirer le conteneur en conservant le volume, utilise `docker compose down`. Ne lance pas `docker compose down -v` sauf si tu veux supprimer définitivement les données locales du volume.

### Profils et sécurité de configuration

- `dev` : Swagger disponible ; CORS limité par défaut aux origines locales `localhost:3000` et `localhost:5173`.
- `test` : configuration isolée pour les tests, migration Flyway active.
- `prod` : Swagger désactivé et messages d'erreur masqués. Fournir les paramètres DB/CORS par variables d'environnement et utiliser une base dédiée. Sans `SOS_CORS_ALLOWED_ORIGINS`, aucune origine navigateur n'est autorisée.

La clé HMAC de JWT est lue depuis `SOS_JWT_SECRET` et ne doit pas être ajoutée à une image, un fichier versionné ou une capture. Les mots de passe sont hachés par BCrypt (coût 12). Les sessions durent au plus 30 jours; les refresh tokens sont rotatifs et hashés. Le fournisseur email n'est pas configuré : la demande de reset renvoie `503` sans révéler si le compte existe.

Hibernate est configuré en `ddl-auto=validate` dans tous les profils. Flyway est la source de vérité du schéma; V1 crée le schéma `sos`, V2 à V7 créent les tables métier et V8 les sessions et jetons décrits dans [DATABASE.md](DATABASE.md). V7 préserve l'ancienne table d'exceptions horaires sous un nom legacy lors du passage aux tables normalisées. Flyway maintient également `sos.flyway_schema_history`. Les migrations déjà appliquées ne doivent pas être modifiées; toute évolution crée une nouvelle migration.

### Dépannage du backend

- `docker info` ne répond pas : démarrer Docker Desktop et attendre que le moteur soit prêt.
- Port `5432` déjà utilisé : arrêter le service PostgreSQL local ou changer `POSTGRES_PORT` dans `.env` (et conserver la même valeur pour l'URL `DB_URL` si elle est configurée).
- Échec d'authentification PostgreSQL après modification du mot de passe : un volume existant conserve l'ancien mot de passe. Pour repartir à zéro, sauvegarde d'abord les données ; la suppression du volume est destructive.
- `mvnw.cmd` ne trouve pas Java : installer un JDK 21 et définir `JAVA_HOME` vers ce JDK.
- Les endpoints métier ressources, urgences, favoris, contributions et administration restent à implémenter. Toutes les routes non explicitement publiques ou autorisées aux rôles sont refusées.
- `SOS_JWT_SECRET` manquant : générer une clé Base64 locale comme indiqué plus haut et renseigner `.env`.
- Les compteurs de tentative de connexion sont en mémoire; ils ne sont pas partagés entre plusieurs instances backend.

### Créer le premier administrateur

Il n'existe aucun compte ni mot de passe administrateur par défaut. Inscris d'abord le compte concerné avec `POST /api/v1/auth/register`, puis, depuis une session PostgreSQL d'administration, ajoute le rôle `ADMIN` au compte actif voulu (en remplaçant l'adresse) :

```sql
BEGIN;
INSERT INTO sos.user_roles (user_id, role_id)
SELECT u.id, r.id
FROM sos.users u CROSS JOIN sos.roles r
WHERE lower(u.email) = lower('administratrice@example.com')
  AND u.status = 'ACTIVE'
  AND r.code = 'ADMIN'
ON CONFLICT DO NOTHING;
COMMIT;
```

Vérifie l'adresse et le statut avant d'exécuter. L'attribution directe est réservée à l'opérateur PostgreSQL autorisé; aucune route publique ne permet de choisir `ADMIN`. Le compte devra se reconnecter pour recevoir les permissions actualisées.

## Dépannage

- Échec de synchronisation Gradle : vérifier accès aux dépôts Maven/Google, JDK Gradle et version Android SDK requise par le projet.
- SDK introuvable : installer le SDK depuis Android Studio puis définir le chemin localement.
- Ne pas partager `local.properties`, clés de signature, jetons ou fichiers `.env` dans une issue/PR.
