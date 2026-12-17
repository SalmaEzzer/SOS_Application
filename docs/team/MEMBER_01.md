# Membre 1 — Salma Ezzer (@SalmaEzzer)

## Mission et branche
**Branche :** feature/auth-profile-integration. Authentification Android, profil, favoris, paramètres, langues, coordination technique, revues et intégration finale.

## Prérequis et commandes
Lire docs/INSTALLATION.md, docs/API.md et docs/DESIGN_SYSTEM.md. Depuis main synchronisée : git switch main; git pull --ff-only origin main; git switch -c feature/auth-profile-integration. Android depuis la racine : .\gradlew.bat :app:assembleDebug et .\gradlew.bat :app:testDebugUnitTest. Backend depuis backend/ : .\mvnw.cmd test.

## Déjà disponible
Compose/Material 3, navigation SOSNavigation.kt, composants SOSComponents.kt, couche core/network (SosApi, ApiClient, AuthRepository, SessionManager, EncryptedTokenStore, refresh) et tests existent. DebugAuthScreen.kt est un diagnostic en debug, pas l'écran final. Backend auth et endpoints /users/me sont implémentés. Écrans profil/favoris finaux absents; FavoritesScreen est préparatoire.

## À réaliser
Écrans inscription/connexion, parcours invité, profil, édition, paramètres et langue FR/AR RTL; favoris branchés au backend; gestion de session réutilisant le réseau existant. Le reset ne doit pas confirmer l'envoi réel : le fournisseur email est indisponible. Coordonner et relire les PR, intégrer les branches après validation.

## Écrans, API et données
Écrans : features/auth/, features/profile/, features/favorites/. Endpoints existants à réutiliser : POST /api/v1/auth/register, login, refresh, logout, password-reset-requests, password-resets; GET/PATCH/DELETE /api/v1/users/me; PUT /api/v1/users/me/password. Favoris encore contractuels : GET /api/v1/favorites, PUT/DELETE /api/v1/favorites/{resourceId}. Tables : users, roles, user_roles, user_sessions, refresh_tokens, password_reset_tokens, favorites.

## Fichiers et dépendances
Propriétaire fonctionnel des features ci-dessus et coordinateur des fichiers communs : core/navigation/SOSNavigation.kt, core/ui/theme/, core/ui/components/, Gradle, core/network/, backend SecurityConfig et consolidation OpenAPI. Ne créer ni client réseau ni gestion de token concurrente. Dépend de M2 pour ResourceSummary, de M2/M3/M4 pour les endpoints métier et de chacun pour les PR.

## Ordre et prompts Codex
1. « Audite le dépôt et les flux existants d'auth/session/profil/favoris; ne modifie rien et distingue actif de contractuel. »
2. « Crée les écrans Compose auth/profil en réutilisant core/network et le Design System; limite les modifications aux features. »
3. « Branche les favoris aux endpoints confirmés, ajoute état invité, loading, erreur, session expirée et RTL. »
4. « Vérifie les tests Android/backend pertinents, puis relis les PR et intègre les changements sans écraser les travaux des autres. »

## Tests et critères de validation
Tester validation UI, invité, connexion/inscription, refresh/logout concurrent, profil, favoris filtrés par propriétaire, paramètres et affichage RTL. Aucun token/mot de passe en log; aucun stockage parallèle ou email simulé. Tests réels et résultats consignés.

## Pull Request
PR feature/auth-profile-integration vers main. Décrire écrans, endpoints réutilisés, tests et captures. Exclure .idea/, local.properties, .env et fichiers générés. Salma fusionne seulement après revue et validation de l'équipe.
