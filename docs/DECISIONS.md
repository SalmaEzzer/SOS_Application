# Décisions techniques et métier

Les éléments marqués **validés** sont des exigences de la responsable du projet. Les choix de schéma sont consignés dans `DATABASE.md` et les migrations Flyway correspondantes.

## Décisions validées

| Sujet | Décision |
|---|---|
| Consultation | Le catalogue publié est consultable sans compte. Le visiteur est anonyme et n'est pas un rôle stocké. |
| Compte | Compte obligatoire pour les favoris, propositions de ressources et signalements d'erreurs. Courriel et mot de passe sont requis; seul le hash du mot de passe est stocké. |
| Rôles | Deux rôles persistants : `USER` et `ADMIN`. Ce sont des données de référence insérées par V2; aucun compte administrateur n'est précréé et aucun JWT n'est implémenté. |
| Anonymisation | Anonymiser les identifiants de connexion d'un utilisateur tout en conservant les références d'audit et contributions modérées. |
| Contributions | Les propositions sont modérées avant publication; un signalement ne modifie pas seul la ressource. |
| Langues | Français et arabe; codes locaux utilisés dans les traductions : `fr-MA`, `ar-MA`. |
| Couverture | Première livraison dans Rabat-Salé-Kénitra; le schéma de région/ville est extensible au Maroc. Aucun référentiel géographique non sourcé n'est préchargé. |
| Urgence | Contacts d'urgence issus exclusivement de sources officielles vérifiées; aucun numéro n'est inclus dans les migrations. |
| Administration | Dashboard web séparé de l'application mobile et du backend commun; dossier `admin/` reste réservé. |
| PostgreSQL | PostgreSQL via Docker Compose et Flyway. V1 est conservée; Hibernate est en `ddl-auto=validate`. |

## Choix de conception appliqués

| Sujet | Choix appliqué | Conséquence |
|---|---|---|
| Identifiants | UUID générés par PostgreSQL | Identifiants opaques, indépendants des séquences exposées. |
| Traductions | Tables séparées avec clé `(objet_id, locale)` | Le schéma accepte l'une ou les deux traductions; la règle de complétude avant publication relève du service de modération à implémenter. |
| Statuts | Publication, modération et vérification séparées | Un badge de vérification ne vaut pas autorisation de publication; l'API doit combiner les statuts pour le rendu public. |
| Historique | Tables d'événements et snapshots versionnés; ressources archivées | Pas de suppression en cascade; les services futurs doivent écrire l'objet et son historique dans la même transaction. |
| Horaires | Intervalles hebdomadaires ISO avec exceptions par date | Les plages traversant minuit se divisent entre deux jours; fuseau horaire stocké par ressource. |
| Propositions | JSONB objet avec `schema_version`, opération de création/correction et version de base | DTO et validation de ce document à définir avant implémentation de l'API. |
| Signalements | Cible exactement une ressource ou un contact d'urgence; auteur requis | Le signalement anonyme n'est pas autorisé dans ce modèle. |
| Suppression | FK en `ON DELETE RESTRICT`, statut d'archivage et anonymisation | Les parcours ordinaires n'effacent pas les objets d'audit ni les ressources historiques. |

## Points restant à décider avant le code métier

- Source officielle, formats et codes de régions/communes à charger; taxonomie des catégories et services d'urgence.
- Qui peut attribuer `ADMIN`, modérer, publier, suspendre et vérifier; détail des permissions d'administration.
- Validation de la complétude bilingue à la publication, comportement en cas de traduction manquante et règles de fallback côté API.
- Liste des champs modifiables dans une proposition, pièces jointes éventuelles et règles de retrait.
- Durées de conservation, politique de sauvegarde et procédure de purge conforme aux exigences applicables.
- Flux de connexion, hachage/rotation et récupération du mot de passe, émission/renouvellement/révocation JWT et stockage sécurisé côté Android.
- Contrats DTO, filtres, pagination, tri, règles de recherche et disponibilité/ouverture calculée.
- Source cartographique et précision de localisation; les coordonnées restent facultatives dans le schéma.
- Technologie, utilisateurs, pages, audit de modération et intégration du dashboard dans `admin/`.

Ne pas coder ces règles au choix d'une seule personne : obtenir une décision de la responsable et consigner les évolutions importantes avant leur implémentation.
