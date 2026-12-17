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
| API v1 | Le contrat cible est défini sous `/api/v1`; seules les routes listées comme « implémentées » dans `API.md` sont réputées disponibles. À cette phase, seule health est implémentée. |
| Pagination API | `page` indexé depuis zéro, défaut 0; `size` défaut 20, borné à 50; enveloppe `content` + métadonnées stables; tri explicitement autorisé par route. |
| Locale API | `Accept-Language`/`locale` accepte `fr-MA` et `ar-MA`; fallback de lecture français. Le choix du fallback est retenu pour le contrat, la complétude bilingue à la publication reste à décider. |
| API publique | Routes publiques uniquement pour lecture des contenus publiés; détail non public renvoyé comme 404. Favoris et contributions exigent un compte; la propriété est contrôlée côté service. |
| DTO | Contrats HTTP et modèles Java DTO séparés des entités JPA; types communs de pagination/locale sous `common`. Aucun hash de mot de passe dans une réponse. |
| Contacts d'urgence publics | La sortie publique exige état publié, modération approuvée, vérification `VERIFIED`, échéance future et source officielle active; ces conditions sont contrôlées à chaque requête, pas uniquement au moment de la publication. |
| Access Token | JWT d'accès valable 15 minutes. |
| Refresh Token | Opaque, aléatoire, valable 7 jours; le serveur stocke son hash uniquement et le fait tourner à chaque renouvellement. La réutilisation d'un jeton révoqué déclenche la révocation de la famille/session. |
| Révocation des sessions | Déconnexion, anonymisation et changement/réinitialisation sensible du mot de passe révoquent les sessions correspondantes. Les V1–V7 n'ont pas les tables nécessaires; elles seront ajoutées en migration de phase 6. |
| Reset mot de passe | Jeton temporaire à usage unique; hash uniquement en base; réponse générique anti-énumération. Sans fournisseur d'email, pas de faux succès ni d'affirmation d'envoi. |
| Gratuité ressources | Valeurs futures `FREE`, `PAID`, `PARTIALLY_FREE`, `UNKNOWN`; `UNKNOWN` = non renseignée/non confirmée. Filtre à correspondance exacte, `UNKNOWN` jamais assimilé à `FREE`. Migration additive future du module `resource`; aucune migration actuelle ne change. |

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
- Politique de mot de passe (longueur 12–128 proposée), limitation de débit et stockage sécurisé Android. Durées et règles refresh/reset sont désormais validées; leur support DB est à ajouter en phase 6.
- Matrice de transitions proposée dans `API.md` à approuver avant le code métier; désignation des modérateurs, attribution du rôle ADMIN et anonymisation d'un compte ADMIN.
- Schéma versionné détaillé de `proposedData`, limites et champs requis avant publication.
- Migration future pour `fee_status` et choix de son moment dans la phase ressources; filtre exact `feeStatus` décidé.
- Choix technique et précision du calcul proximité (PostgreSQL sphérique ou PostGIS), recherche, tri et disponibilité/ouverture calculée.
- Politique d'exposition/audit de l'email aux administrateurs.
- Source cartographique et précision de localisation; les coordonnées restent facultatives dans le schéma.
- Technologie, utilisateurs, pages et audit de modération du dashboard dans `admin/`.

Ne pas coder ces règles au choix d'une seule personne : obtenir une décision de la responsable et consigner les évolutions importantes avant leur implémentation.
