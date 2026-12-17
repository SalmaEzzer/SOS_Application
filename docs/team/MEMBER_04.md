# Membre 4 — Aya Qasmi (@qasmiaya6-pixel)

## Mission et branche
**Branche :** feature/contributions. Propositions citoyennes, signalements, formulaires, historique, suivi des statuts et endpoints correspondants, y compris modération administrative de ces contributions.

## Prérequis et commandes
Lire docs/INSTALLATION.md, API.md, DATABASE.md et DECISIONS.md. Branche depuis main mise à jour : git switch main; git pull --ff-only origin main; git switch -c feature/contributions. Android : .\gradlew.bat :app:assembleDebug. Backend depuis backend/ : .\mvnw.cmd test.

## Déjà disponible
Aucun écran de contribution n'existe. Backend packages proposal/ et report/ sont des squelettes package-info; OpenAPI définit les routes, mais aucun endpoint métier n'est implémenté. Tables resource_proposals, resource_proposal_status_history, reports et report_status_history existent.

## À réaliser et écrans
Formulaire de proposition de ressource/correction, formulaire de signalement, historique et suivi de statut. Compte obligatoire; l'utilisateur consulte ses propres soumissions; toute modération exige ADMIN. Une proposition ne publie pas directement une ressource. Les statuts, transitions et audit existants dans DATABASE/API/DECISIONS priment; demander validation en cas d'écart.

## Endpoints et tables
Utilisateur : GET/POST /api/v1/proposals, GET/DELETE /api/v1/proposals/{proposalId}; GET/POST /api/v1/reports, GET /api/v1/reports/{reportId}. Admin M4 : GET /api/v1/admin/proposals et POST /admin/proposals/{proposalId}/review; GET /admin/reports et POST /admin/reports/{reportId}/review. Contrôle propriétaire et rôle côté serveur.
Tables : resource_proposals, resource_proposal_status_history, reports, report_status_history et FK users/resources/emergency_contacts.

## Fichiers et dépendances
Android : nouveau package features/contributions/ à proposer dans le graphe sans changer seule la navigation partagée. Backend : proposal/, report/, DTO/services/controllers et tests. M2 fournit ressources/versions; M3 fournit modèle des contacts d'urgence; M5 intègre les files Admin. Salma coordonne navigation, SecurityConfig, OpenAPI et toute migration.

## Ordre et prompts Codex
1. « Compare les statuts et contraintes SQL aux transitions documentées; relève toute contradiction et ne code pas. »
2. « Crée DTO, validation et endpoints de proposition avec historique transactionnel et contrôle propriétaire. »
3. « Ajoute signalements avec exactement une cible conforme au schéma et leurs transitions auditées. »
4. « Réalise formulaires Android et suivi; affiche des statuts du serveur sans simuler une publication. »
5. « Coordonne les pages Admin avec M5, teste visiteur/USER/ADMIN et prépare le résumé PR. »

## Validation et PR
Tester validation payload, propriétaire, transitions permises/interdites, append-only, transaction et accès Admin. PR feature/contributions vers main; décrire les tests et décisions restantes.
