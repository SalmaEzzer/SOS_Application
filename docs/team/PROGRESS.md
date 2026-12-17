# Progression équipe SOS — cinq membres

Statuts initiaux : **À faire**. Les branches de fonctionnalités ne sont pas créées; elles partiront de main après fusion du guide d'onboarding.

| N° / membre | Branche | Mission | Statut | Dépendances et critères |
|---|---|---|---|---|
| 1 SalmaEzzer | feature/auth-profile-integration | Auth, profil, favoris, paramètres/langues, intégration | À faire | Base auth/session existe; utilise les APIs ressources de M2 et coordination de toutes les PR |
| 2 Aya Elmouslih | feature/resources-search | Accueil, ressources, catégories, recherche, gratuité, endpoints Admin du module | À faire | V9 fee_status; M1 pour favoris; M3 pour villes/proximité; M5 pour Dashboard |
| 3 Soufiane | feature/map-emergency | Carte, proximité, itinéraires, SOS/urgences, endpoints Admin du module | À faire | M2 pour modèles ressources; validation fournisseur cartographique; M5 pour Dashboard |
| 4 Aya Qasmi | feature/contributions | Propositions, signalements, formulaires, historique/suivi, endpoints Admin du module | À faire | M2 ressources, M3 contacts d'urgence; M5 pour modération Admin |
| 5 Narizki | feature/admin-dashboard | Dashboard, statistiques, utilisateurs, intégration gestion de tous les modules | À faire | Implémente stats/users sous revue de sécurité M1; M2/M3/M4 fournissent leurs routes Admin |

## Coordination confirmée
- M5 est propriétaire backend de /api/v1/admin/stats et /api/v1/admin/users/**; revue de sécurité par Salma.
- M2, M3 et M4 implémentent aussi les endpoints Admin relevant de leurs domaines. M5 les consomme et ne duplique pas leur logique.
- Réserver V9 à M2 pour fee_status. Toute migration ultérieure est attribuée et coordonnée par Salma; numéro unique, migration additive, séquence testée.
- Salma coordonne les fichiers communs Android, Gradle, réseau, SecurityConfig, OpenAPI, migrations et intégration finale.
- Soufiane et Salma valident le fournisseur cartographique; cette décision ne bloque pas les tâches indépendantes des membres 1, 2, 4 et 5.
- Les exemples de ressources/urgences restent explicitement synthétiques. Aucun contact non vérifié n'est publié.

## Suivi des PR
À chaque mise à jour, noter membre, PR, fichiers/endpoints/migrations touchés, statut (À faire, En cours, Bloqué, À relire, Terminé), commandes et résultats. « Terminé » signifie contrôles réussis et PR fusionnée dans main, pas seulement branche poussée.
