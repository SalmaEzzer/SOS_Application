# Guide d’équipe (5 membres, niveaux débutants)

## Répartition

Les missions principales sont attribuées à cinq membres; les changements partagés sont coordonnés par Salma et relus par un autre membre.

| Membre | Branche | Responsabilité |
|---|---|---|
| 1 — SalmaEzzer | feature/auth-profile-integration | Auth Android, profil, favoris, paramètres, langues, fichiers communs et intégration |
| 2 — Aya Elmouslih | feature/resources-search | Accueil, ressources, catégories, recherche et APIs publiques/Admin ressources |
| 3 — Soufiane | feature/map-emergency | Carte, localisation, proximité, itinéraires, SOS et APIs urgences/localisation |
| 4 — Aya Qasmi | feature/contributions | Propositions, signalements, suivi et APIs publiques/Admin contributions |
| 5 — Narizki | feature/admin-dashboard | Dashboard, statistiques, utilisateurs et intégration Admin des autres modules |

Avant de se partager les routes, consulter `docs/API.md` et `docs/openapi/sos-v1.yaml`. Le contrat est la source commune pour Android et Admin Web; il ne prouve pas qu'une route existe dans le backend. Confirmer son implémentation dans l'inventaire API et par un test avant de brancher une page dessus. Health, auth, refresh/logout et profil fonctionnent déjà. L'envoi réel des emails de réinitialisation attend la configuration d'un fournisseur.

## Ajouter une feature Android connectée

### Langue des requêtes SOS

Pour Aya Elmouslih, Soufiane et Aya Qasmi, chaque service créé via `SOSApplication.apiClient.createService(...)` reçoit automatiquement `Accept-Language` à chaque appel, y compris après changement de langue. Les valeurs sont `fr-MA` (par défaut) et `ar-MA`. Ne recréez pas Retrofit. Un paramètre explicite `@Query("locale")` prévu par le contrat reste inchangé. Pour les listes déjà chargées, observez `SOSApplication.languages.language` et rechargez le contenu localisé si nécessaire. Utilisez `stringResource` dans Compose et des ressources dans `values/` et `values-ar/`. Les fournisseurs cartographiques externes restent séparés du client SOS.

Le choix invité est local et sert à la création du compte. À la connexion, la langue du compte prévaut. Une sélection en session est immédiatement appliquée sur l’appareil puis envoyée par PATCH. Si la synchronisation échoue, le choix reste local et l’utilisateur peut réessayer dans les paramètres.

### Création du service

Déclarez l'interface Retrofit et les DTO dans `features/<module>/data/`, avec des routes relatives à `/api/v1/` (sans barre initiale). Dans une Activity, créez le service du module une fois et transmettez-le au repository. Remplacez `MonModuleApi` par votre interface.

```kotlin
val client = (application as SOSApplication).apiClient
val service = client.createService(MonModuleApi::class.java)
```

La fabrique utilise le même Retrofit et le même client OkHttp que `client.api`. Les appels publics fonctionnent en invité. Le service suit la connexion, le renouvellement et la déconnexion via la session commune. Un autre client authentifié risquerait de lancer des renouvellements concurrents. Laissez `client.authRepository` gérer la connexion et la déconnexion.

Le client SOS accepte uniquement l'origine configurée (protocole, hôte et port), refuse les en-têtes `Host` personnalisés et ne suit aucune redirection. Utilisez des URL directes. MapLibre, les tuiles et les itinéraires externes doivent utiliser un client distinct ou une application externe, sans jeton SOS.

```kotlin
data class ResourceSummaryDto(val id: String, val name: String)

interface ResourceApi {
    @GET("resources")
    suspend fun listResources(@Query("page") page: Int = 0): ResourcePageDto
}

class ResourceRepository(private val api: ResourceApi) {
    suspend fun list(page: Int) = api.listResources(page)
}
```

Le repository traduit les exceptions avec `ApiErrorMapper` et retourne `NetworkResult<T>`; ne masque pas les erreurs et ne renvoie jamais les tokens ou données privées dans les messages. Un ViewModel appelle le repository dans `viewModelScope`, puis expose un `StateFlow<UiState<T>>` en lecture seule. L'écran Compose collecte cet état et affiche le chargement, le contenu, une erreur réseau, une erreur de validation ou un état session expirée avec les composants SOS existants.

Exemple de flux attendu :

```kotlin
private val _state = MutableStateFlow<UiState<ResourcePageDto>>(UiState.Loading)
val state: StateFlow<UiState<ResourcePageDto>> = _state.asStateFlow()

fun load(page: Int) = viewModelScope.launch {
    _state.value = UiState.Loading
    _state.value = when (val result = repository.listResult(page)) {
        is NetworkResult.Success -> UiState.Success(result.value)
        is NetworkResult.Failure -> UiState.Error(result.error)
    }
}
```

Garder une seule interface/repository/ViewModel par fonctionnalité, valider les DTO face à OpenAPI et ajouter des tests unitaires sur le résultat et les erreurs. Pour les nouvelles routes authentifiées, le client ajoute le JWT automatiquement; ne transmettez pas le refresh token aux repositories métier.

Faire tourner les rôles pour partager les connaissances. Aucun module n’appartient exclusivement à une personne.

## Conventions de nommage

- Kotlin : `UpperCamelCase` pour types, `lowerCamelCase` pour propriétés/fonctions, constantes `UPPER_SNAKE_CASE` seulement pour les constantes réellement globales.
- Java : `UpperCamelCase` pour types, `lowerCamelCase` pour membres ; packages en minuscules.
- Fichiers et répertoires : noms explicites en minuscules ; SQL `V<version>__<description_en_snake_case>.sql` (si Flyway est validé).
- Android : suffixer clairement `ViewModel`, `Repository`, `DataSource`, `Dto`, `Entity` selon la couche. Éviter les noms génériques `Manager`/`Utils` sans rôle précis.
- API : chemins de ressources au pluriel ; JSON `camelCase`.
- API : UUID issus des clés SQL; dates/instants ISO 8601 avec fuseau; `fr-MA`/`ar-MA`; pagination page zéro, taille max 50 et réponse commune. Ne pas ajouter un paramètre ou un statut local divergent du contrat sans le mettre à jour d'abord.

## Git et GitHub

- `main` contient un état intégrable ; elle est protégée contre les poussées directes lorsque les règles GitHub sont disponibles.
- Une branche courte par changement : `feat/description`, `fix/description`, `docs/description`, `refactor/description`, `chore/description`.
- Commits : format simple de type Conventional Commits, par exemple `feat(android): ajoute le shell de navigation`, `docs: précise le contrat API`. Un commit décrit une modification cohérente.
- Ouvrir une Pull Request vers `main`, expliquer contexte, changements, limites et vérifications ; lier l’issue si elle existe ; ajouter captures pour changement UI.
- Au moins une revue d’un coéquipier avant fusion ; auteur répond aux commentaires et garde la PR focalisée. Pas d’auto-approbation.
- Avant fusion : vérifier compilation et validations pertinentes, relire diff et secrets, migrations, accessibilité ou compatibilité API selon la portée. Ne pas affirmer une vérification qui n’a pas été exécutée.
- Résoudre les conflits avec compréhension du code et demander l’aide d’un coéquipier plutôt que supprimer des changements inconnus.

## Règles de développement

- Pas de logique métier dans l’UI ou le contrôleur HTTP ; respecter les frontières décrites dans `ARCHITECTURE.md`.
- Éviter la duplication : rechercher les composants/services existants avant d’en créer un nouveau. Extraire uniquement les abstractions qui clarifient un motif réel.
- Ne pas ajouter de dépendance sans besoin identifié et revue de version/licence/maintenance.
- Configurer secrets et environnements hors du code ; aucune donnée personnelle dans logs ou fixtures commitées.
- Toute modification de schéma inclut une migration additive relue et une note sur compatibilité.
- Contrôleurs exposent des DTO dédiés; ne jamais renvoyer une entité JPA, `passwordHash`, jeton, ou champ interne. Les listes privées sont filtrées par le propriétaire authentifié dans le service, pas seulement par le client.
- Ressource publique = publiée et approuvée. Un contact d'urgence public exige en plus vérification non expirée et source officielle active, vérifiées au moment de la lecture. Ne jamais ajouter de numéro, source ou ressource de démonstration aux données réelles.
- Les transitions de statuts documentées comme proposées doivent être validées par la responsable avant l'implémentation. Chaque décision de modération/vérification écrit son historique dans la même transaction.
- Les fonctionnalités d’urgence doivent être explicites sur leur fiabilité et leur couverture ; ne jamais laisser croire qu’un écran ou numéro non connecté est un service opérationnel.

## Admin Web (`admin/`)

- Installer avec `npm ci`, vérifier avec `npm run build`, `npm run lint` et `npm test`.
- Respecter les dossiers `src/app`, `components`, `pages`, `features`, `services`, `hooks`, `types` et `utils`; placer les composants métier dans leur feature plutôt que dans les composants communs.
- Ne stocker les access/refresh tokens ni dans `localStorage`, ni dans `sessionStorage`, ni dans IndexedDB; ne jamais journaliser identifiants secrets ou mots de passe.
- Protéger les écrans par la route et vérifier les rôles auprès du backend; l'autorisation backend prévaut toujours sur l'état React.
- Garder les données métier absentes des squelettes jusqu'à disponibilité d'API réelle. Tests UI/API avec fixtures explicitement synthétiques et tests serveur avec une base jetable.
- Conserver le support `fr-MA` et `ar-MA`, RTL, navigation clavier, focus visible et cibles tactiles d'au moins 44 px pour les commandes web.

## Phase 9 — Répartition opérationnelle

Fiches détaillées : docs/team/MEMBER_01.md à MEMBER_05.md. Instructions ChatGPT : docs/team/CHATGPT_PROJECT_INSTRUCTIONS.md. Suivi : docs/team/PROGRESS.md. Audit sur main au commit 6425309 (PR #7). Les cinq branches prévues après fusion du guide sont feature/auth-profile-integration, feature/resources-search, feature/map-emergency, feature/contributions et feature/admin-dashboard; elles partiront de main à jour et ne sont pas encore créées.

### État vérifié

- Android Compose, Design System, navigation 5 onglets et galerie debug existent. HomeScreen utilise DemoResource locales; recherche, carte, urgences et favoris sont préparatoires; pas d'UI login/register finale, profil ou contributions.
- Réseau Android Retrofit/OkHttp, SosApi, AuthRepository, session chiffrée et renouvellement existent; métier non branché.
- Endpoints backend actifs : GET /api/v1/health; POST /api/v1/auth/register, login, refresh, logout, password-reset-requests, password-resets; GET/PATCH/DELETE /api/v1/users/me; PUT /api/v1/users/me/password; GET /api/v1/admin/session. Le fournisseur email reset n'est pas configuré. Les routes ressources, catégories, localisation, urgences, favoris, propositions, signalements et Admin métier sont au contrat uniquement.
- Migrations V1–V8 et tables de fondation présentes, sans catalogue réel ni numéros d'urgence chargés.
- Admin Web possède login, session mémoire, shell et états vides. Statistiques et pages métier ne sont pas connectées.

La présence d'un test dans le dépôt ne signifie pas qu'il a été relancé pour la branche. Chaque PR doit indiquer les commandes et résultats réels.

### Installation et démarrage

Cloner le dépôt avec `git clone https://github.com/SalmaEzzer/SOS_Application.git`, puis installer Android Studio/SDK, les JDK nécessaires (Java 21 backend), Node.js 20.19+ ou 22.12+ et Docker Desktop. Les détails de versions sont dans docs/INSTALLATION.md.

À la racine, vérifier si .env existe (PowerShell : Test-Path .env). S'il est absent, copier .env.example vers .env, puis configurer des valeurs locales et SOS_JWT_SECRET selon INSTALLATION.md. Ne jamais partager ni commiter le fichier ou un secret.

Démarrer la base : docker compose up -d postgres; vérifier docker compose ps jusqu'à healthy. Depuis backend/, lancer .\mvnw.cmd test puis .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev". Vérifier http://localhost:8080/api/v1/health. Pour les tests d'intégration, utiliser uniquement la base temporaire documentée.

Dans Android Studio ouvrir le dépôt, synchroniser Gradle, choisir la configuration app et démarrer un émulateur. Dans admin/, exécuter npm ci puis npm run dev; lancer avant PR npm test, npm run lint et npm run build. PostgreSQL s'arrête sans perte avec docker compose stop postgres; ne jamais utiliser down -v.

### Git, branches et conflits

Avant travail : git status --short --branch, git branch --show-current et git log -5 --oneline. Préserver tout changement inconnu dans .idea/. Après fusion de l'onboarding : git switch main; git pull --ff-only origin main; git switch -c feature/<branche attribuée>. Vérifier le nom de branche.

Avant commit : git diff --check, git diff, git status; indexer les chemins explicitement, puis relire git diff --cached. Commits Conventional Commits; push uniquement de la branche personnelle et PR vers main. Pas de push direct sur main. En conflit, comprendre les deux modifications et consulter les propriétaires; ne pas résoudre en supprimant le travail de l'autre ni par git reset --hard.

### Propriétaires des fichiers communs

| Zone | Coordination | Prévention |
|---|---|---|
| Android core/navigation/SOSNavigation.kt | Membre 1, Salma | Changements de route coordonnés et revus |
| Android core/ui/theme et components | Membre 1 | Réutiliser, extensions via PR commune |
| Gradle et dépendances | Membre 1 | Pas de versions modifiées par branches concurrentes |
| Android core/network | Membre 1 | Client/session communs; API métier dans features |
| Backend SecurityConfig | Salma/intégration | Règles proposées par modules, tests d'accès requis |
| OpenAPI et API.md | Salma consolide | Les propriétaires proposent leur domaine, édition coordonnée |
| Flyway | Numéro attribué par Salma, contenu au module concerné | Une migration à la fois; aucun changement V1–V8 |
| Admin routes, app shell, composants et client/session | Membre 5 coordonne, revue sécurité Salma | Code métier dans admin/src/features |

V9 est réservée au membre 2 pour la migration additive fee_status du module ressources. FREE, PAID, PARTIALLY_FREE et UNKNOWN ne sont pas encore stockés en SQL; UNKNOWN signifie non renseigné/non confirmé. Salma coordonne et attribue les numéros de toutes les migrations suivantes. Une migration unique à la fois, additive, relue et testée sur PostgreSQL vierge; ne jamais toucher aux volumes locaux.

M1 fournit les sessions et la base profil/favoris; M2 fournit ressources/catégories à M1, M3 et M5; M3 fournit localisation/urgences à M5; M4 fournit les APIs contributions/modération à M5. M5 peut construire le shell/états vides en parallèle et intègre ces APIs lorsqu'elles sont prêtes. M5 possède /admin/stats et /admin/users/** sous revue de sécurité de Salma. Le fournisseur cartographique sera validé par Salma avec M3 sans bloquer les autres tâches.

### Sécurité

Pas de secrets, .env, local.properties, .idea personnel, node_modules, dist, target, APK ou données personnelles dans une PR. Aucun jeton dans storage navigateur persistant ou dans les logs. Le backend vérifie le rôle ADMIN. Ressource publique = publiée et approuvée; contact d'urgence public = publié, approuvé, vérifié non expiré et source officielle active. Pas de numéro inventé. Ne supprimer ni migration appliquée ni volume PostgreSQL.
