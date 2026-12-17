# Décisions techniques et métier

Les éléments marqués **validés** sont des exigences de la responsable du projet. Les choix de schéma sont consignés dans `DATABASE.md` et les migrations Flyway correspondantes.

## Décisions validées

| Sujet | Décision |
|---|---|
| Consultation | Le catalogue publié est consultable sans compte. Le visiteur est anonyme et n'est pas un rôle stocké. |
| Compte | Compte obligatoire pour les favoris, propositions de ressources et signalements d'erreurs. Courriel et mot de passe sont requis; seul le hash du mot de passe est stocké. |
| Rôles | Deux rôles persistants : `USER` et `ADMIN`, insérés par V2. L'inscription publique attribue uniquement `USER`; aucun compte administrateur ni mot de passe par défaut n'est précréé. |
| Anonymisation | Anonymiser les identifiants de connexion d'un utilisateur tout en conservant les références d'audit et contributions modérées. |
| Contributions | Les propositions sont modérées avant publication; un signalement ne modifie pas seul la ressource. |
| Langues | Français et arabe; codes locaux utilisés dans les traductions : `fr-MA`, `ar-MA`. |
| Couverture | Première livraison dans Rabat-Salé-Kénitra; le schéma de région/ville est extensible au Maroc. Aucun référentiel géographique non sourcé n'est préchargé. |
| Urgence | Contacts d'urgence issus exclusivement de sources officielles vérifiées; aucun numéro n'est inclus dans les migrations. |
| Administration | Dashboard web séparé de l'application mobile et du backend commun; dossier `admin/` reste réservé. |
| PostgreSQL | PostgreSQL via Docker Compose et Flyway. V1 est conservée; Hibernate est en `ddl-auto=validate`. |
| API v1 | Le contrat cible est défini sous `/api/v1`; seules les routes listées comme « implémentées » dans `API.md` sont réputées disponibles. Phase 6 fournit health, authentification et profil personnel; les modules métier restent futurs. |
| Pagination API | `page` indexé depuis zéro, défaut 0; `size` défaut 20, borné à 50; enveloppe `content` + métadonnées stables; tri explicitement autorisé par route. |
| Locale API | `Accept-Language`/`locale` accepte `fr-MA` et `ar-MA`; fallback de lecture français. Le choix du fallback est retenu pour le contrat, la complétude bilingue à la publication reste à décider. |
| API publique | Routes publiques uniquement pour lecture des contenus publiés; détail non public renvoyé comme 404. Favoris et contributions exigent un compte; la propriété est contrôlée côté service. |
| DTO | Contrats HTTP et modèles Java DTO séparés des entités JPA; types communs de pagination/locale sous `common`. Aucun hash de mot de passe dans une réponse. |
| Contacts d'urgence publics | La sortie publique exige état publié, modération approuvée, vérification `VERIFIED`, échéance future et source officielle active; ces conditions sont contrôlées à chaque requête, pas uniquement au moment de la publication. |
| Access Token | JWT d'accès valable 15 minutes. |
| Refresh Token | Opaque, aléatoire, valable 7 jours; le serveur stocke son hash uniquement et le fait tourner à chaque renouvellement. La réutilisation d'un jeton révoqué déclenche la révocation de la famille/session. |
| Session absolue | Une session expire au plus tard après 30 jours; chaque refresh dure au plus 7 jours et jamais au-delà de l'échéance absolue. |
| Révocation des sessions | Chaque access JWT porte un `sid`; le backend consulte son état et celui du compte à chaque requête. Déconnexion, anonymisation et changement/réinitialisation de mot de passe révoquent immédiatement les sessions et jetons. |
| Reset mot de passe | Jeton de 30 minutes à usage unique; hash uniquement en base; changement réussi invalide tous les resets et sessions. Sans fournisseur email, l'endpoint renvoie `503` uniforme et ne simule aucun envoi. |
| Clé JWT | HMAC HS256; clé Base64 d'au moins 32 octets fournie par `SOS_JWT_SECRET` hors dépôt. L'application échoue au démarrage si elle est absente ou trop courte. |
| Limitation connexion | Huit échecs par fenêtre de 15 minutes par compte et par adresse IP. Compteurs en mémoire, donc protection locale au processus; le déploiement multi-instance demandera un stockage partagé. |
| Gratuité ressources | Valeurs futures `FREE`, `PAID`, `PARTIALLY_FREE`, `UNKNOWN`; `UNKNOWN` = non renseignée/non confirmée. Filtre à correspondance exacte, `UNKNOWN` jamais assimilé à `FREE`. Migration additive future du module `resource`; aucune migration actuelle ne change. |
| Android réseau | Retrofit 3 + OkHttp 5 et Gson, avec versions centralisées dans `gradle/libs.versions.toml`; aucun framework DI ajouté. Les routes Android doivent suivre les DTO OpenAPI/backend. |
| URL Android | Debug émulateur par défaut `http://10.0.2.2:8080/api/v1/`; URL de debug configurable par propriété Gradle et HTTP autorisé seulement vers les hôtes locaux. Release reçoit `SOS_API_BASE_URL_RELEASE` et exige HTTPS. Aucune URL réelle de production n'est inventée. |
| Tokens Android | Chiffrement AES-GCM des tokens dans les préférences privées; clé AES non exportable conservée par Android Keystore. Aucun mot de passe n'est écrit. |
| Refresh Android | L'intercepteur attache le JWT hors routes auth. L'authenticator et le refresh explicite partagent un verrou et un client sans authenticator; un 401/410 du refresh efface la session, une erreur réseau/5xx la conserve. Une requête ne peut être rejouée qu'une fois et les routes auth ne déclenchent pas un refresh automatique. |
| Logs réseau | Aucun interceptor de journalisation HTTP; ne jamais ajouter un log des headers Authorization, refresh tokens, mots de passe ou corps d'authentification. |

## Choix de conception appliqués

Phase 6 applique les règles de sécurité suivantes : BCrypt (coût 12), JWT HS256 `15 min`, refresh opaque hashé `7 jours` au plus, durée absolue de session `30 jours`, rotation à usage unique et contrôle de session en base sur chaque requête. La clé `SOS_JWT_SECRET` est fournie hors dépôt en Base64, au minimum 32 octets. Un compte désactivé est refusé même si son JWT n'a pas expiré. La déconnexion invalide immédiatement le `sid`; le changement/reset du mot de passe et l'anonymisation révoquent les sessions.

La limitation de connexion est dans le processus : maximum huit échecs sur 15 minutes par compte/adresse et adresse IP. Elle protège un déploiement unique; pour plusieurs instances, remplacer le stockage mémoire par un compteur partagé avant mise en production. L'email reset demeure indisponible jusqu'à la configuration d'un fournisseur réel; les requêtes donnent une `503` uniforme.

Le premier `ADMIN` se crée en promouvant explicitement par SQL un compte créé via inscription publique, depuis une connexion d'administration PostgreSQL sécurisée. Aucun compte ou secret prédéfini n'est livré. Les rôles USER et ADMIN restent tous deux attribués au compte promu.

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
- Politique de mot de passe complémentaire (longueur backend 12–128), déploiement multi-instance du limiteur de débit et configuration réelle du fournisseur e-mail.
- Matrice de transitions proposée dans `API.md` à approuver avant le code métier; désignation des modérateurs, attribution du rôle ADMIN et anonymisation d'un compte ADMIN.
- Schéma versionné détaillé de `proposedData`, limites et champs requis avant publication.
- Migration future pour `fee_status` et choix de son moment dans la phase ressources; filtre exact `feeStatus` décidé.
- Choix technique et précision du calcul proximité (PostgreSQL sphérique ou PostGIS), recherche, tri et disponibilité/ouverture calculée.
- Politique d'exposition/audit de l'email aux administrateurs.
- Source cartographique et précision de localisation; les coordonnées restent facultatives dans le schéma.
- Technologie, utilisateurs, pages et audit de modération du dashboard dans `admin/`.

Ne pas coder ces règles au choix d'une seule personne : obtenir une décision de la responsable et consigner les évolutions importantes avant leur implémentation.

## Sécurité des sessions côté Android (phase 7)

- Les access/refresh tokens sont chiffrés AES-GCM dans des préférences privées, avec une clé non exportable Android Keystore. Les préférences sont exclues des sauvegardes cloud et des transferts d'appareil (règles Android pré-31 et Android 12+).
- Aucun interceptor de journalisation HTTP n'est installé. Les erreurs présentées sont normalisées et ne contiennent ni corps de requête ni credentials.
- Un refresh ne peut sauvegarder sa réponse que si la génération de session et le refresh token initial sont toujours ceux attendus. Une déconnexion ou expiration concurrente invalide la sauvegarde tardive.
- L'URL release doit être définie comme propriété Gradle `SOS_API_BASE_URL_RELEASE` avec HTTPS, sinon la configuration release échoue. L'application vérifie aussi le schéma au démarrage.
- Le diagnostic réseau est enregistré dans le graphe Compose uniquement lorsque `BuildConfig.DEBUG` est vrai.
# Fondation Admin Web

- L'interface d'administration est un client React + TypeScript strict, construit par Vite et stylé avec Tailwind CSS; React Router assure la navigation et Vitest les tests UI/service.
- Les jetons d'accès et de renouvellement restent exclusivement en mémoire; pas de stockage persistant dans le navigateur. Le rôle est confirmé par `GET /api/v1/admin/session` et les autorisations sont toujours imposées côté serveur.
- En production, la page et son API doivent utiliser HTTPS. En développement, Vite transmet `/api/v1` vers le backend local.
- `fr-MA` est la langue initiale; `ar-MA` définit le sens RTL. L'interface ne présente aucune statistique, ressource ou opération simulée comme réelle.
- Les pages métier restent des squelettes jusqu'aux endpoints fonctionnels; aucun compte ADMIN par défaut n'est créé. Suivre la procédure de création sécurisée du premier ADMIN documentée dans `INSTALLATION.md`.
