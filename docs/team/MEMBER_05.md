# Membre 5 — Narizki (@narizki-spec)

## Mission et branche
**Branche :** feature/admin-dashboard. Dashboard Admin Web, statistiques, utilisateurs, ressources, catégories, villes, propositions, signalements et urgences. Implémenter également /admin/stats et /admin/users/**. Revue de sécurité obligatoire par Salma.

## Prérequis et commandes
Lire docs/INSTALLATION.md, docs/API.md, docs/openapi/sos-v1.yaml et admin/README.md. Créer depuis main synchronisée : git switch main; git pull --ff-only origin main; git switch -c feature/admin-dashboard. Node.js 20.19+ ou 22.12+, npm : dans admin/, npm ci puis npm run dev. Validation : npm test, npm run lint, npm run build. Backend depuis backend/ : .\mvnw.cmd test.

## Déjà disponible
React/TypeScript strict, Vite, React Router, Tailwind, Vitest, shell et composants communs. Login réel et GET /api/v1/admin/session existent; jetons en mémoire. Pages métiers et statistiques sont des squelettes vides. Les APIs Admin métier du contrat OpenAPI restent à implémenter par les propriétaires des modules.

## À réaliser
Construire dashboard avec statistiques réelles et pages de gestion des utilisateurs, ressources, catégories, villes, contributions et urgences. Implémenter GET /api/v1/admin/stats, GET /api/v1/admin/users, GET /api/v1/admin/users/{userId}, PUT /api/v1/admin/users/{userId}/status, sous contrôle ADMIN. Réutiliser les APIs Admin de M2 (ressources/catégories), M3 (villes/urgences) et M4 (propositions/signalements), ne pas les dupliquer. Aucun faux chiffre/record présenté comme réel; états vides tant qu'une API n'est pas prête.

## Fichiers et dépendances
Frontend : admin/src/pages/, admin/src/features/, services propres et tests. Shell, admin/src/app/, composants communs, httpClient/sessionStore, types et routes partagés sous coordination M5; revue de sécurité par Salma. Backend : admin/ et tests pour stats/users uniquement. Aucune connexion directe à PostgreSQL depuis le navigateur. Les APIs métier doivent exposer DTO OpenAPI, audit et autorisations; ne jamais stocker token dans localStorage/sessionStorage.

## Dépendances et ordre recommandé
M2 fournit API ressources/catégories; M3 villes/urgences; M4 propositions/signalements. Le shell, tableaux, filtres et états vides peuvent avancer immédiatement sans attendre ces endpoints.
1. Auditer app Admin et OpenAPI.
2. Créer shell/pages et états vides FR/AR RTL.
3. Implémenter statistiques et endpoints users, avec revue de Salma.
4. Intégrer progressivement les endpoints de M2/M3/M4 après confirmation de tests.
5. Exécuter tests frontend et backend; faire revue permissions et accessibilité.

## Prompts Codex progressifs
1. « Audite admin/ et les APIs existantes; distingue endpoints réellement implémentés des routes OpenAPI futures. »
2. « Prépare les pages et composants Admin avec états vides/loading/erreur, sans données métier fictives. »
3. « Implémente /admin/stats et /admin/users/** avec rôle ADMIN, validation, tests serveur et revue sécurité demandée à Salma. »
4. « Intègre les APIs des membres 2, 3 et 4 sans dupliquer leurs services backend; garde l'écran vide si l'endpoint n'est pas prêt. »
5. « Exécute npm test/lint/build et tests Maven pertinents; vérifie aucun token persistant et prépare PR détaillée. »

## Validation et PR
Vérifier restrictions visiteur/USER/ADMIN, statistiques calculées depuis SQL, filtres/états vides, RTL, navigation clavier et appels réels. PR feature/admin-dashboard vers main avec captures, endpoints, tests observés; demander revue sécurité à Salma. Exclure .env, node_modules, dist et fichiers .idea/.
