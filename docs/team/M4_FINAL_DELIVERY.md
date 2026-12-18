# Livraison finale M4 — Contributions SOS

## État du dépôt

- Branche : `feature/contributions-integration`
- HEAD : `ea8f058a45a97ee2111d61dc27f5742023966e57` (`Merge main into contributions integration`)
- `origin/feature/contributions-integration` pointe sur ce même commit au moment de l’audit.
- Modifications locales préservées : `.idea/gradle.xml`, `.idea/misc.xml`.
- Fichiers non suivis préservés : `.idea/vcs.xml`, `BackendAuthSmokeTest.kt.backup`, `BackendNetworkDiagnosticTest.kt` et `M4_CONTRIBUTIONS_NAVIGATION_PROPOSAL.md`.

Ce rapport est une synthèse de livraison. Les changements locaux ci-dessus n’ont pas été modifiés. Aucun test n’a été lancé pendant sa rédaction ; les résultats ci-dessous proviennent uniquement des rapports déjà présents dans `target/` et `build/`.

## Objectifs et fonctionnalités réalisées

M4 fournit le parcours de propositions de ressources et de signalements : création, consultation personnelle, détail, retrait des propositions dans les états autorisés, modération Admin et historique des transitions. Le backend expose DTO, services, repositories et contrôleurs dédiés. L’application Android comprend les modèles réseau, l’API Retrofit, les repositories, ViewModels et écrans de Contributions.

## Endpoints Backend

### Propositions

- `POST /api/v1/proposals` — soumettre une proposition `CREATE` ou `UPDATE`.
- `GET /api/v1/proposals` — liste paginée de l’utilisateur connecté, avec filtre/tri.
- `GET /api/v1/proposals/{proposalId}` — détail soumis au contrôle de propriété.
- `DELETE /api/v1/proposals/{proposalId}` — retrait selon l’auteur, le rôle Admin et l’état.
- `GET /api/v1/admin/proposals` — file de modération Admin.
- `POST /api/v1/admin/proposals/{proposalId}/in-review` — passage à `IN_REVIEW`.
- `POST /api/v1/admin/proposals/{proposalId}/review` — décision `ACCEPTED` ou `REJECTED`.

### Signalements

- `POST /api/v1/reports` — créer un signalement visant une ressource ou un contact d’urgence.
- `GET /api/v1/reports` — liste paginée de l’utilisateur connecté.
- `GET /api/v1/reports/{reportId}` — détail soumis au contrôle de propriété.
- `GET /api/v1/admin/reports` — file Admin.
- `POST /api/v1/admin/reports/{reportId}/review` — traitement Admin selon les transitions définies.

## Migrations et données

- `V5__create_favorites_proposals_and_reports.sql` crée `sos.resource_proposals`, `sos.resource_proposal_status_history`, `sos.reports` et `sos.report_status_history`, avec références, contraintes métier et statuts SQL.
- `V7__harden_schedule_and_audit_integrity.sql` installe la protection append-only des historiques via trigger.
- Les migrations existantes n’ont pas été modifiées pour ajouter les fonctionnalités M4.

## Sécurité et règles métier

- L’identité du soumetteur vient du principal authentifié ; elle n’est pas fournie par le client.
- Les propositions et signalements personnels sont protégés par contrôle de propriété ; les routes Admin nécessitent le rôle `ADMIN`.
- Propositions : statuts `SUBMITTED`, `IN_REVIEW`, `ACCEPTED`, `REJECTED`, `WITHDRAWN`; les transitions sont contrôlées et les changements de statut/historique transactionnels.
- Signalements : statut initial `OPEN`, transitions vers `IN_REVIEW`, puis `RESOLVED` ou `DISMISSED`; notes et descriptions sont validées par le backend.
- Les historiques sont append-only. Accepter une proposition ne publie pas automatiquement la ressource.

## Android Contributions

- Écrans présents : `ProposalFormScreen`, `ProposalListScreen`, `ReportFormScreen`, `ReportListScreen`.
- Les ViewModels possèdent une protection de génération de session afin qu’une réponse d’un ancien compte ne mette pas à jour l’interface. Les événements de soumission sont consommés une seule fois.
- Les listes comprennent pagination, filtres, tri, états chargement/erreur/vide et consultation du détail. Le retrait d’une proposition demande confirmation et est limité aux statuts autorisés.
- Les textes Contributions ont des ressources françaises et arabes ; les UUID et champs JSON ont une direction de texte adaptée.
- `SOSNavigation.kt` contient les quatre routes Contributions et les points d’entrée profil/accueil. Les formulaires utilisent l’accès privé existant et la factory avec l’`ApiClient` partagé.
- La sélection de contact d’urgence et le préremplissage depuis un détail de ressource dépendent encore des contrats et modèles livrés par les modules concernés.

## Tests et résultats connus

Ces chiffres proviennent des rapports présents sur disque ; aucune suite n’a été relancée pendant cet audit.

### Backend — rapports Surefire

- `ProposalServiceTest` : 25 tests, 0 échec, 0 erreur, 0 ignoré.
- `ProposalControllerTest` : 7 tests, 0 échec, 0 erreur, 0 ignoré.
- `ProposalPostgresIntegrationTest` : 7 tests, 0 échec, 0 erreur, 0 ignoré.
- `ReportServiceTest` : 13 tests, 0 échec, 0 erreur, 0 ignoré.
- `ReportControllerTest` : 8 tests, 0 échec, 0 erreur, 0 ignoré.
- `ReportPostgresIntegrationTest` : 7 tests, 0 échec, 0 erreur, 0 ignoré.
- Des suites Auth/Location d’intégration apparaissent ignorées dans les rapports disponibles (26 tests ignorés au total sur les trois suites consultées).

### Android — rapports unitaires Gradle

Les XML de `app/build/test-results/testDebugUnitTest` totalisent 88 tests, 0 échec, 0 erreur et 0 ignoré. Ils comprennent 18 tests `ContributionSessionGuardTest`, 4 tests de sérialisation DTO et 8 tests API Retrofit. Il s’agit de résultats enregistrés, pas d’une exécution lancée pour ce rapport.

### Diagnostic réseau instrumenté récent

`BackendNetworkDiagnosticTest` a été réellement exécuté sur `Pixel_7 (AVD), Android 17` et a échoué pour ses deux requêtes vers `10.0.2.2:8080` :

- `HttpURLConnection` : `java.net.SocketTimeoutException`, message `failed to connect to /10.0.2.2 (port 8080) from /10.0.2.16 ... after 10000ms`.
- Retrofit/OkHttp : même classe d’exception et même timeout de connexion.

Les logs `SOS_NETWORK_DIAG` ne montrent ni erreur DNS, ni blocage cleartext, ni exception SSL. Les deux clients n’ont pas établi de connexion TCP. L’origine côté hôte (service non à l’écoute, pare-feu, forwarding ou réseau émulateur) n’a pas pu être départagée : la vérification complémentaire du port et des journaux serveur a été bloquée. Ce diagnostic ne valide pas la disponibilité actuelle du backend.

## État d’intégration et dépendances

- M4 est présente sur `feature/contributions-integration`, avec un merge de `main` dans l’historique.
- L’intégration de base à la navigation Android est présente.
- Les parcours déclenchés depuis un détail Ressource ou Contact attendent la coordination avec les modules Ressources (Aya) et Contacts d’urgence (M3).
- La connectivité émulateur/backend reste à vérifier séparément avant de s’appuyer sur les tests Auth instrumentés.

## Fichiers constituant le travail M4

### Backend

- `backend/src/main/java/com/sos/backend/proposal/` — entités, DTO, repositories, service, mapper et controllers.
- `backend/src/main/java/com/sos/backend/report/` — entités, DTO, repositories, service, mapper et controllers.
- `backend/src/test/java/com/sos/backend/proposal/` — tests service, MVC et PostgreSQL.
- `backend/src/test/java/com/sos/backend/report/` — tests service, MVC et PostgreSQL.
- Migrations de référence : `V5__create_favorites_proposals_and_reports.sql` et `V7__harden_schedule_and_audit_integrity.sql` (fichiers partagés, non modifiés pour M4).

### Android et contrats

- `app/src/main/java/com/supmti/sos_application/features/contributions/` — factory et ViewModels.
- `app/src/main/java/com/supmti/sos_application/features/contributions/data/` — DTO, API Retrofit et repositories.
- `app/src/main/java/com/supmti/sos_application/features/contributions/ui/` — quatre écrans.
- `app/src/main/res/values/contributions.xml` et `app/src/main/res/values-ar/contributions.xml`.
- `app/src/test/java/com/supmti/sos_application/features/contributions/` — tests unitaires, sérialisation et Retrofit.
- `app/src/main/java/com/supmti/sos_application/core/navigation/SOSNavigation.kt` — intégration des routes (fichier partagé à relire avec Salma).
- `docs/API.md` et `docs/openapi/sos-v1.yaml` — contrats M4 intégrés dans la documentation partagée.

### Fichiers locaux à préserver et exclure d’un dépôt automatique

`.idea/gradle.xml`, `.idea/misc.xml`, `.idea/vcs.xml`, `app/src/androidTest/java/com/supmti/sos_application/core/network/BackendAuthSmokeTest.kt.backup`, `app/src/androidTest/java/com/supmti/sos_application/core/network/BackendNetworkDiagnosticTest.kt` et `docs/team/M4_CONTRIBUTIONS_NAVIGATION_PROPOSAL.md`. Revérifier `git status` avant tout staging.

## Instructions pour déposer le travail

1. Relire `git status --short --untracked-files=all` et examiner chaque diff ; préserver les fichiers locaux indiqués ci-dessus.
2. Vérifier les commits et contrats API inclus dans la branche.
3. Relancer les tests Backend et Android dans un environnement maîtrisé si une validation fraîche est requise. Ne pas traiter les rapports historiques comme une nouvelle exécution.
4. Ajouter uniquement les fichiers M4 validés, puis exécuter `git diff --cached --check` et examiner `git diff --cached --stat` et `git status`.
5. Après revue et autorisation, créer un commit puis pousser explicitement vers `origin/feature/contributions-integration`. Ne pas inclure les fichiers temporaires ni locaux sans décision explicite.
