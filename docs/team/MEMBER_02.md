# Membre 2 — Aya Elmouslih (@ayaelmouslih39-hash)

## Mission et branche
**Branche :** feature/resources-search. Accueil, ressources, catégories, recherche, filtres, détails et endpoints publics et administratifs correspondants.

## Prérequis et commandes
Lire docs/INSTALLATION.md, API.md, DATABASE.md et DESIGN_SYSTEM.md. Branche depuis main à jour : git switch main; git pull --ff-only origin main; git switch -c feature/resources-search. Android : .\gradlew.bat :app:assembleDebug. Backend, depuis backend/ : .\mvnw.cmd test. Tests DB sur PostgreSQL temporaire seulement.

## Déjà disponible
HomeScreen.kt affiche demoResources locales, pas des services réels. SearchScreen.kt est préparatoire. SOSResourceCard et autres composants communs sont dans core/ui/components/SOSComponents.kt. Tables SQL ressources/catégories existent, sans catalogue réel ni contrôleurs métier. Endpoints OpenAPI sont contractuels.

## À réaliser et écrans
Connecter l'accueil à l'API; développer recherche, filtres/tri/pagination, catégories et détail; états chargement/vide/erreur; vues et endpoints Admin ressources/catégories. N'afficher aucune ressource comme réelle/ouverte/vérifiée sans réponse de données validée.

## Endpoints et tables
Public : GET /api/v1/resources, GET /api/v1/resources/{resourceId}, GET /api/v1/categories, GET /api/v1/categories/{categoryId}. Admin à développer par M2 : GET/POST /api/v1/admin/resources, GET/PATCH /api/v1/admin/resources/{resourceId}, PUT /admin/resources/{resourceId}/status, POST /admin/resources/{resourceId}/verifications, POST /admin/resources/{resourceId}/contacts/{contactId}/verifications; GET/POST /api/v1/admin/categories, PATCH /admin/categories/{categoryId}. Toutes les routes admin requièrent ADMIN.
Tables : resources, resource_translations, resource_categories, resource_contacts, resource_opening_hours, resource_schedule_exception_days/intervals, resource_verifications, resource_versions, resource_status_history, resource_contact_verifications, categories et category_translations; lectures liées à cities/regions.

Gratuité : fee_status n'existe pas en SQL. Valeurs convenues au contrat : FREE, PAID, PARTIALLY_FREE, UNKNOWN. Réserver V9 au champ fee_status; M2 propose une migration additive et la fait vérifier par Salma avant implémentation. UNKNOWN = non renseigné/non confirmé; ne pas inférer une valeur des descriptions.

## Fichiers et dépendances
Android : features/home/, features/search/ et nouvelles classes de feature. Backend : packages resource/ et category/ et tests. Endpoints admin de ces modules sont à sa charge. M5 consomme ces APIs dans Admin; M3 dépend des ressources/catégories; M1/M4 consomment les détails/favoris. Navigation, composants, Gradle, réseau commun, SecurityConfig, OpenAPI et migrations restent coordonnés par Salma.

## Ordre et prompts Codex
1. « Audite écrans, SQL et contrats ressources; distingue démo et code métier, sans modifier. »
2. « Implémente les endpoints ressources/catégories, DTO et contrôles de publication; toute migration attend l'approbation de Salma. »
3. « Ajoute API Android/repository/ViewModel sous les features, puis recherche paginée/filtres. »
4. « Connecte l'accueil et le détail; aucune donnée synthétique dans le parcours réel. »
5. « Ajoute les routes Admin ressources/catégories et tests ADMIN; prépare le rapport PR. »

## Validation et PR
Tester pagination/tri/filtre, fr-MA/ar-MA et fallback, ressources publiques seulement, statuts/historiques et accès admin. PR feature/resources-search vers main, indiquer migration V9 et résultats observés. Pas de push direct main.
