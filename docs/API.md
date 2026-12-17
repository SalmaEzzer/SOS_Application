# Contrat API SOS v1

Ce document et [OpenAPI](openapi/sos-v1.yaml) définissent le contrat cible. **Seul `GET /api/v1/health` est actuellement implémenté.** Toutes les autres routes ci-dessous sont spécifiées pour les clients Android et Admin Web, mais restent à développer. La sécurité actuelle refuse les autres routes. Les DTO décrits ici ne signifient pas que les parcours métier existent.

## Conventions communes

- Base : `/api/v1`; JSON UTF-8; clés JSON `camelCase`; chemins en minuscules/pluriel. UUID en chaînes canoniques, conformes aux clés `UUID` PostgreSQL.
- Authentification prévue : `Authorization: Bearer <accessToken>`. `USER` et `ADMIN` sont les rôles persistants. Les routes publiques déclarent explicitement `security: []`; tout le reste exige une session. Un propriétaire ne lit et ne modifie que ses propres données. Les routes `/admin/**` exigent `ADMIN`.
- Session cible : JWT d'accès `15 minutes`; refresh opaque aléatoire `7 jours`, hashé en base et tourné à chaque renouvellement. Un refresh déjà consommé déclenche la détection de réutilisation et la révocation de sa session/famille de jetons. Aucun jeton brut n'est journalisé ni persisté.
- Locale : `Accept-Language: fr-MA` ou `ar-MA`; `?locale=` peut la remplacer pour une requête. Locale non supportée : `400`. Si la traduction demandée manque, réponse en français; si la traduction française manque aussi, omettre le champ optionnel ou l'élément selon le schéma. Les écritures de traduction déclarent explicitement leur locale. Le sens de lecture (`Content-Language`) suit la traduction retenue.
- Date/heure : instants ISO 8601 RFC 3339 avec décalage (`2026-12-17T14:30:00Z`), stockés UTC; dates civiles `YYYY-MM-DD`; heures locales `HH:mm:ss`; `timeZone` IANA (par défaut de schéma `Africa/Casablanca`).
- Coordonnées : latitude puis longitude, nombres décimaux WGS84; latitude `[-90,90]`, longitude `[-180,180]`, fournies ensemble. Pour SOS, afficher le point seulement si les deux valeurs existent.
- Pagination : `page` zéro-based, défaut `0`; `size` défaut `20`, min `1`, max `50`; `sort=field,direction`, champs et défauts précisés dans la table ci-dessous, direction `asc|desc`. Champ de tri inconnu/invalide → `400`. Réponse `{content, page:{page,size,totalElements,totalPages,hasNext}}`.
- Les listes ne retournent que les enregistrements actifs et publiés destinés au public. Détails absents ou non publics → `404` pour ne pas révéler leur existence.
- Codes communs : `200`, `201` (avec `Location`), `202` demande acceptée, `204` sans corps, `400` validation/paramètre, `401` jeton absent/invalide (après JWT), `403` rôle interdit, `404` absent ou non visible, `409` conflit d'état/identifiant/version, `410` jeton d'action expiré ou révoqué, `429` limitation, `500` erreur générique, `503` service email indisponible. Les erreurs de sécurité actuelles restent `403` jusqu'à l'implémentation de l'authentification.
- Erreur : `ApiError {timestamp,status,error,message,path,fieldErrors}`; `timestamp` UTC; `fieldErrors` est une map champ → message sans valeur fournie ni détail interne. Exemple dans `openapi/examples/error.json`.

## DTO partagés

| DTO | Champs et règles |
|---|---|
| `ApiError` | `timestamp: date-time`, `status: integer`, `error`, `message`, `path`, `fieldErrors: object<string,string>`. Correspond au record Java existant. |
| `PageResponse<T>` | `content: T[]`, `page: PageMetadata`. `PageMetadata`: `page`, `size`, `totalElements`, `totalPages`, `hasNext`. Records Java communs préparés dans `com.sos.backend.common`. |
| `SupportedLocale` | Enum de contrôle. Mapper avec `languageTag()` (`fr-MA`, `ar-MA`) pour JSON/SQL; ne pas sérialiser le nom Java `FR_MA`/`AR_MA`. |
| `AuthSession` | `user`, `accessToken`, `accessTokenExpiresIn: 900`, `refreshToken`, `refreshTokenExpiresIn: 604800`; aucune empreinte de mot de passe. Valeurs de durée en secondes. |
| `FeeStatus` | Enum futur des ressources : `FREE`, `PAID`, `PARTIALLY_FREE`, `UNKNOWN`. `UNKNOWN` signifie non renseigné ou non confirmé. Pas encore présent en SQL. |
| `LocalizedText` | `locale: fr-MA\|ar-MA`, `name` obligatoire non blanc; `description`, `addressText`, `accessibilityNotes` optionnels selon le type. Pas d'entité JPA partagée avec l'API. |
| `Coordinates` | `latitude`, `longitude` en paire, bornes WGS84. |
| `ResourceSummary` | `id`, `name`, `description?`, `category[]`, `city`, `region`, `coordinates?`, `distanceKm?`, `feeStatus`, `publicationStatus`, `verificationStatus`, `contacts[]` filtrés, `openingHours?`, `updatedAt`. `feeStatus` cible est bloqué par la migration du module ressources; aucun contrat réel ne doit le déduire avant celle-ci. Pas de statut brouillon dans une réponse publique. |
| `ResourceDetail` | Résumé + `addressText?`, `accessibilityNotes?`, `timeZone`, catégories/traductions choisies, horaires et exceptions applicables. |
| `CategoryView` | `id`, `code`, `parentId?`, `name`, `description?`, `sortOrder`. Traduction choisie selon la règle de fallback. |
| `EmergencyContactView` | `id`, service traduit, portée région/ville, numéro, `verifiedAt`, `validUntil`, source officielle attribuable et `publicationStatus`. Réponse publique uniquement si publiée, approuvée, vérifiée, source active, et `validUntil > maintenant`; sinon aucune exposition. |

### Tri des listes

Les valeurs de `sort` sont des champs d'API autorisés, jamais des noms de colonnes SQL fournis par le client. Par défaut, chaque liste utilise le premier tri indiqué; les UUID servent de départage stable lorsque les valeurs sont égales.

| Listes | Champs acceptés (`asc` ou `desc`) | Défaut |
|---|---|---|
| `GET /resources`, `GET /locations/nearby` | `name`, `distanceKm`, `updatedAt` | `name,asc` (nearby : `distanceKm,asc`) |
| `GET /categories`, `GET /admin/categories` | `sortOrder`, `name` | `sortOrder,asc` |
| `GET /locations/regions/{regionId}/cities`, `GET /admin/locations/regions`, `GET /admin/locations/cities` | `name`, `code` | `name,asc` |
| `GET /emergency/contacts`, `GET /admin/emergency/contacts` | `validUntil`, `createdAt` | `validUntil,asc` (admin : `createdAt,desc`) |
| `GET /favorites` | `createdAt`, `name` | `createdAt,desc` |
| `GET /proposals`, `GET /admin/proposals` | `submittedAt`, `updatedAt` | `submittedAt,desc` |
| `GET /reports`, `GET /admin/reports` | `createdAt`, `updatedAt` | `createdAt,desc` |
| `GET /admin/resources` | `createdAt`, `updatedAt`, `name` | `updatedAt,desc` |
| `GET /admin/users` | `createdAt`, `status` | `createdAt,desc` |
| `GET /admin/emergency/sources` | `sourceName`, `authority` | `sourceName,asc` |

## Endpoints existants

| Méthode et route | Accès | État réel |
|---|---|---|
| `GET /api/v1/health` | Public | **Implémenté**; renvoie `{status:"UP",service:"sos-backend"}`. |
| `GET /v3/api-docs`, `GET /swagger-ui/**` | Développement | **Implémentés** par springdoc sous profil dev. |

## Contrats définis, à implémenter

Les erreurs listées s'ajoutent aux erreurs communes `400/401/403/404/409/500`. Les listes utilisent `PageResponse<T>`. Les champs d'écriture sont validés côté serveur, même si le client les contrôle aussi.

### Authentification et compte

| Méthode / route | DTO requête → réponse | Accès, validations et réponses spécifiques |
|---|---|---|
| `POST /auth/register` | `RegisterRequest {email,password,displayName?,preferredLocale?}` → `AuthSession {user,accessToken,accessTokenExpiresIn=900,refreshToken,refreshTokenExpiresIn=604800}` | Public; rôle initial USER non choisi par le client; email syntaxe valide, max 320, unicité sans casse; mot de passe longueur 12–128 proposée; `displayName` max 120; locale supportée. `201`, `409` email déjà utilisé. Jamais de hash en sortie. |
| `POST /auth/login` | `LoginRequest {email,password}` → `AuthSession` | Public; identifiants invalides → erreur générique `401` sans révéler l'existence du compte; compte suspendu/anonymisé refusé. `429` si limitation. |
| `POST /auth/refresh` | `RefreshRequest {refreshToken}` → `AuthSession` | Public au niveau HTTP; le refresh opaque est le justificatif. Validité 7 jours, hash seul stocké, rotation unique. Réutiliser un jeton consommé révoque sa session; `401/410`. Tables de session/jetons nécessaires en phase 6. |
| `POST /auth/logout` | `RefreshRequest {refreshToken}` → aucun | Public au niveau HTTP; preuve par refresh opaque; révoque la session et ses refresh tokens; `204`; idempotent. L'access token déjà émis reste cryptographiquement valide jusqu'à son expiration, au plus 15 minutes après la déconnexion, sauf contrôle de révocation `sid`/denylist. |
| `POST /auth/password-reset-requests` | `PasswordResetRequest {email}` → `PasswordResetAccepted {message}` | Public; si l'envoi est configuré, réponse générique `202`, identique pour email connu/inconnu. Si aucun fournisseur email n'est configuré, renvoyer une erreur générique `503` identique sans prétendre qu'un email est parti. Limiter le débit. Jeton temporaire aléatoire à usage unique, seul son hash est stocké. |
| `POST /auth/password-resets` | `PasswordResetConfirmRequest {token,newPassword}` → aucun | Public avec jeton temporaire; hash seul en DB, expiration et usage unique; `204`, `410` expiré/utilisé. Révoque toutes les sessions après le changement. |
| `GET /users/me` | aucun → `UserProfile {id,email,displayName?,phone?,preferredLocale,status,createdAt}` | `USER` ou `ADMIN`; propriétaire courant. Courriel/identifiants privés ne sont jamais publics. |
| `PATCH /users/me` | `UpdateProfileRequest {displayName?,phone?,preferredLocale?}` → `UserProfile` | Authentifié; champs autorisés uniquement, nom max 120, téléphone max 32, locale supportée. `200`. |
| `PUT /users/me/password` | `ChangePasswordRequest {currentPassword,newPassword}` → aucun | Authentifié; vérifie l'ancien mot de passe; `204`, `400/401`; révoque les autres sessions et la session courante après succès, nécessitant une nouvelle connexion. |
| `DELETE /users/me` | `AnonymizeAccountRequest {password,confirmation:"ANONYMIZE"}` → `{id,status,anonymizedAt}` | Propriétaire authentifié; confirmation et preuve; `200`. Anonymisation transactionnelle : supprimer email/hash et données de profil identifiantes, révoquer toutes les sessions; conserver UUID et contributions/historiques d'audit. Les comptes suspendus/anonymisés ne peuvent pas obtenir ou renouveler de jeton. |

### Catalogue, catégories et localisation

| Méthode / route | DTO / paramètres | Accès et règles |
|---|---|---|
| `GET /resources` | `q`, `categoryId`, `cityId`, `regionId`, `openNow`, `feeStatus?`, `verified`, `nearLatitude`, `nearLongitude`, `radiusKm`, pagination/tri, locale → page `ResourceSummary` | Public. `feeStatus` est un filtre exact parmi `FREE`, `PAID`, `PARTIALLY_FREE`, `UNKNOWN`; `UNKNOWN` reste visible seulement quand explicitement demandé, jamais assimilé à gratuit. Autres filtres: UUID validés, `near*` ensemble, rayon `0.1–100 km`, coordonnées WGS84, `openNow` calculé par heure locale/exceptions. Seules ressources `PUBLISHED`, approuvées et non archivées. |
| `GET /resources/{resourceId}` | UUID → `ResourceDetail` | Public; seulement publiées/approuvées; contacts publics seulement et vérification non expirée selon type. `404` si non visible. |
| `GET /categories` | `parentId?`, `locale?`, pagination/tri → page `CategoryView` | Public; catégories actives, traduites avec fallback. |
| `GET /categories/{categoryId}` | UUID → `CategoryView` | Public; active, sinon `404`. |
| `GET /locations/regions` | `locale?` → `RegionView[]` | Public; régions actives. |
| `GET /locations/regions/{regionId}/cities` | UUID, `locale?`, `page,size,sort` → page `CityView` | Public; villes actives de cette région. |
| `GET /locations/cities/{cityId}` | UUID, `locale?` → `CityView` | Public; ville active et sa région. |
| `GET /locations/nearby` | `latitude`, `longitude`, `radiusKm`, `categoryId?`, pagination/tri → page `ResourceSummary` | Public; mêmes bornes et filtre public que le catalogue; `radiusKm` obligatoire `0.1–100`; distance calculée, pas enregistrée. |

### Urgences et contributions

| Méthode / route | DTO / paramètres | Accès et règles |
|---|---|---|
| `GET /emergency/services` | `locale?` → `EmergencyServiceView[]` | Public; services actifs; aucun numéro n'est requis dans cette réponse. |
| `GET /emergency/contacts` | `regionId`, `cityId?`, `serviceId?`, `locale?`, pagination/tri → page `EmergencyContactView` | Public; filtre impératif `PUBLISHED + APPROVED + VERIFIED + validUntil > now` et source officielle active. Sinon exclure l'entrée. Pas de numéro de démonstration. |
| `GET /emergency/contacts/{contactId}` | UUID, `locale?` → `EmergencyContactView` | Public; mêmes contrôles stricts; `404` si un seul critère échoue. |
| `GET /favorites` | pagination, tri → page `ResourceSummary` | Compte authentifié; données du propriétaire uniquement; ne renvoie que les ressources actuellement publiques. |
| `PUT /favorites/{resourceId}` | UUID → `{resourceId,createdAt}` | Authentifié; cible publiée; idempotent; `201` ajouté ou `200` déjà présent, `404` cible non visible. |
| `DELETE /favorites/{resourceId}` | UUID → aucun | Authentifié, propriétaire uniquement; `204`, idempotent. |
| `POST /proposals` | `CreateProposalRequest {operation,targetResourceId?,baseResourceVersion?,schemaVersion,proposedData}` → `ProposalReceipt` | Authentifié; `CREATE` sans cible/version; `UPDATE` avec cible et version positive; données JSON objet, version de schéma connue, taille maximale à configurer. `201`. Le serveur valide les champs autorisés et conserve un instantané, sans publier. |
| `GET /proposals` | `status?`, pagination/tri → page `ProposalView` | Authentifié; USER voit ses propositions; ADMIN peut filtrer toutes. Les utilisateurs ne peuvent pas choisir un autre propriétaire. |
| `GET /proposals/{proposalId}` | UUID → `ProposalView` | Auteur propriétaire ou ADMIN; `404` pour un autre propriétaire. |
| `DELETE /proposals/{proposalId}` | UUID → aucun | Auteur; seulement `SUBMITTED`/`IN_REVIEW` si règles de modération permettent retrait; réponse `204`; statut final `WITHDRAWN` et historique conservés. |
| `POST /reports` | `CreateReportRequest {target:{targetType,id},reportType,description?}` → `ReportReceipt` | Authentifié; `targetType=RESOURCE` ou `EMERGENCY_CONTACT`, une seule cible typée; cible doit exister, même si suspendue; `reportType` dans enum SQL; description max 4000 proposée. `201`, pas d'effet direct sur l'objet. |
| `GET /reports` | `status?`, pagination/tri → page `ReportView` | USER voit ses signalements; ADMIN peut consulter la file globale. |
| `GET /reports/{reportId}` | UUID → `ReportView` | Auteur ou ADMIN; propriétaires seuls; `404` autrement. |

### Administration

Toutes ces routes exigent le rôle `ADMIN`, contrôles d'audit et validation serveur. Les DTO de traduction utilisent `translations` indexé par `fr-MA`/`ar-MA`. Les changements d'état ajoutent l'événement d'historique dans la même transaction. Les suppressions définitives sont exclues : désactiver/archiver.

| Méthode / route | DTO / paramètres → réponse | Règles |
|---|---|---|
| `GET /admin/stats` | `AdminStatsView` | Agrégats seulement : ressources par statut, propositions et signalements en attente, contacts urgents à vérifier; aucune donnée personnelle inutile. |
| `GET /admin/resources` | `publicationStatus?`, `cityId?`, `categoryId?`, pagination/tri → page `AdminResourceView` | Inclut brouillons/suspendus, filtres validés. |
| `POST /admin/resources` | `AdminResourceCreateRequest` (ville, coordonnées?, fuseau, traductions, catégories, contacts, horaires) → `AdminResourceView` | `201`; validations DB/API; statut initial `DRAFT/PENDING/UNVERIFIED`; ne pas accepter de statut `PUBLISHED` depuis création. |
| `GET /admin/resources/{resourceId}` | UUID → `AdminResourceView` | Accès admin, tous statuts. |
| `PATCH /admin/resources/{resourceId}` | `AdminResourceUpdateRequest` champs éditables + `expectedVersion?` → `AdminResourceView` | `409` concurrence; chaque changement publié crée version snapshot et audit. |
| `PUT /admin/resources/{resourceId}/status` | `ResourceStatusChangeRequest {publicationStatus,moderationStatus,verificationStatus,reason}` → vue | Transition autorisée, commentaire de raison; publier exige modération approuvée, données requises et statut de vérification distinct. La combinaison de statuts est validée. |
| `GET /admin/categories` | pagination/tri, `active?` → page `AdminCategoryView` | Inclut inactives. |
| `POST /admin/categories` | `AdminCategoryWriteRequest {code,parentId?,sortOrder,translations,isActive}` → vue | code unique non blanc; translations avec noms non blancs. `201`, `409` code. |
| `PATCH /admin/categories/{categoryId}` | même schéma partiel → vue | pas de suppression; désactivation; parent différent de soi-même. |
| `GET /admin/locations/regions` | pagination/tri → page `AdminRegionView` | inclut inactives. |
| `POST /admin/locations/regions` | `AdminRegionWriteRequest {code,translations,isActive}` → vue | code unique, traductions valides. |
| `PATCH /admin/locations/regions/{regionId}` | même schéma partiel → vue | pas de suppression; désactivation. |
| `GET /admin/locations/cities` | `regionId?`, `active?`, pagination/tri → page `AdminCityView` | inclut inactives. |
| `POST /admin/locations/cities` | `AdminCityWriteRequest {regionId,code,translations,isActive}` → vue | région existante; code unique par région. |
| `PATCH /admin/locations/cities/{cityId}` | schéma partiel → vue | pas de suppression; changement de région interdit après rattachement de ressources/contacts. |
| `GET /admin/users` | `status?`, `q?`, pagination/tri → page `AdminUserSummary` | Recherche limitée; jamais `passwordHash`; email protégé aux admins autorisés et masqué dans les exports. |
| `GET /admin/users/{userId}` | UUID → `AdminUserSummary` | Pas de hash ni secret. |
| `PUT /admin/users/{userId}/status` | `{status:"ACTIVE"|"SUSPENDED",reason}` → vue | Ne peut pas annuler `ANONYMIZED`; action auditée; rôle ADMIN non auto-attribuable via cette route. |
| `GET /admin/emergency/contacts` | filtres publication/modération/vérification/région/service, pagination/tri → page `AdminEmergencyContactView` | File admin, inclut non vérifiés mais clairement marqués. |
| `POST /admin/emergency/contacts` | `EmergencyContactWriteRequest {serviceId,regionId,cityId?,phoneNumber}` → vue admin | Contact créé non publié/non vérifié. Source et échéance sont portées par l'événement de vérification distinct, pas par l'enregistrement initial; aucun numéro n'est seedé. |
| `PATCH /admin/emergency/contacts/{contactId}` | mêmes champs partiels → vue | Toute modification du numéro invalide l'ancienne vérification et requiert un nouvel événement; audit obligatoire. |
| `POST /admin/emergency/contacts/{contactId}/verifications` | `EmergencyVerificationRequest {officialSourceId,outcome,checkedAt,validUntil,referenceNote}` → historique + vue | Source active; résultat enum SQL; `validUntil > checkedAt`; confirme entraîne statut vérifié jusqu'à expiration; historique append-only. |
| `PUT /admin/emergency/contacts/{contactId}/status` | `EmergencyStatusChangeRequest {publicationStatus,moderationStatus,verificationStatus,reason}` → vue | Publication permise seulement si approuvée, vérifiée, date future et source officielle active. |
| `GET /admin/emergency/sources` | `active?`, pagination/tri → page `OfficialEmergencySourceView` | Référentiel de sources officielles; ADMIN uniquement. |
| `POST /admin/emergency/sources` | `OfficialEmergencySourceWriteRequest {sourceName,authority,sourceUrl?,officialReference?,isActive}` → vue | Enregistre une source; ne constitue pas à elle seule une vérification. |
| `PATCH /admin/emergency/sources/{sourceId}` | champs partiels → vue | Désactivation possible; historique existant conservé. |
| `POST /admin/resources/{resourceId}/verifications` | `ResourceVerificationRequest {sourceId,outcome,checkedAt,validUntil?,notes?}` → événement + vue | Source présente, résultat enum SQL; historique append-only. |
| `POST /admin/resources/{resourceId}/contacts/{contactId}/verifications` | `ResourceContactVerificationRequest {sourceId,outcome,checkedAt,validUntil?,notes?}` → événement + contact | Vérifie que le contact appartient à la ressource; l'historique spécifique est append-only dans `resource_contact_verifications`. |
| `GET /admin/proposals` | `status?`, pagination/tri → page `ProposalView` | File de modération. |
| `POST /admin/proposals/{proposalId}/review` | `ProposalReviewRequest {decision:"IN_REVIEW"|"ACCEPTED"|"REJECTED",reason,expectedResourceVersion?}` → vue | Raisons obligatoires pour rejet; accepte correction seulement si version attendue correspond. Acceptation de création n'implique publication qu'après validation/admin. `409` version obsolète. |
| `GET /admin/reports` | `status?`, `reportType?`, pagination/tri → page `ReportView` | File de traitement. |
| `POST /admin/reports/{reportId}/review` | `ReportReviewRequest {status:"IN_REVIEW"|"RESOLVED"|"DISMISSED",resolutionNote?}` → vue | résolution/fermeture horodatée et historisée; le signalement ne change pas automatiquement la ressource. |

### Exemples

Les exemples JSON sous `docs/openapi/examples/` sont des **exemples synthétiques explicitement non réels** : [inscription](openapi/examples/register-request-demo.json), [proposition](openapi/examples/proposal-create-demo.json), [page vide](openapi/examples/empty-page.json), [contacts d'urgence vides](openapi/examples/emergency-contacts-empty.json) et [erreur](openapi/examples/error.json). Ils n'incluent aucun numéro de téléphone d'urgence. Les exemples sont des formes de contrat, jamais des enregistrements de référence ni des fixtures de contenu.

Pour `AdminResourceWriteRequest`, chaque contact comprend `type` (`PHONE|EMAIL|WEBSITE`), `value` non blanc (max 500 caractères), `label?` (max 120), `isPublic`; toute vérification est distincte et possède son historique. `openingHours[]` contient `dayOfWeek` ISO 1–7, `opensAt`, `closesAt`, avec `closesAt > opensAt`; un horaire qui traverse minuit est séparé entre les deux jours. Les exceptions comprennent `exceptionDate`, `closedAllDay`, et, si ouvert, une ou plusieurs plages positives. Les doublons de locale dans `translations` sont refusés. Coordonnées absentes ensemble ou présentes ensemble.

### DTO métier attribués aux modules

Ces DTO sont des contrats à créer par les responsables de modules lors de la phase 6; seuls les DTO partagés Java de pagination/locale existent déjà.

| Module | DTO requête | DTO réponse / pagination | Responsabilité |
|---|---|---|---|
| `auth` | `RegisterRequest`, `LoginRequest`, `RefreshRequest`, `LogoutRequest`, `PasswordResetRequest`, `PasswordResetConfirmRequest` | `AuthSession`, `TokenPair`, `PasswordResetAccepted` | Émission/rotation/révocation, réponse générique de reset; tokens bruts seulement au client visé. |
| `user` | `UpdateProfileRequest`, `ChangePasswordRequest`, `AnonymizeAccountRequest`, `UserStatusChangeRequest` | `UserProfile`, `AnonymizedAccount`, `AdminUserSummary`, `PageResponse<AdminUserSummary>` | Propriétaire, données privées, désactivation/anonymisation; aucun hash. |
| `resource` | `ResourceSearchQuery`, `AdminResourceCreateRequest`, `AdminResourceUpdateRequest`, `ResourceStatusChangeRequest`, `ResourceVerificationRequest`, `ResourceContactWrite`, `OpeningHoursWrite`, `ScheduleExceptionWrite` | `ResourceSummary`, `ResourceDetail`, `AdminResourceView`, `PageResponse<ResourceSummary>` | Recherche/tri, gratuité, versionnement, horaires, contacts et historique. Le champ SQL `fee_status` nécessite une migration future. |
| `category` | `AdminCategoryWriteRequest` | `CategoryView`, `AdminCategoryView`, `PageResponse<CategoryView>` | Hiérarchie et traductions fr-MA/ar-MA. |
| `location` | `AdminRegionWriteRequest`, `AdminCityWriteRequest`, `NearbySearchQuery` | `RegionView`, `CityView`, `PageResponse<CityView>` | Référentiels et calcul de proximité; mêmes UUID que SQL. |
| `emergency` | `EmergencyContactWriteRequest`, `EmergencyVerificationRequest`, `EmergencyStatusChangeRequest`, `OfficialEmergencySourceWriteRequest` | `EmergencyContactView`, `AdminEmergencyContactView`, `PageResponse<EmergencyContactView>` | Vérification officielle, date de validité, filtrage strict de la lecture publique. |
| `favorite` | identifiant ressource dans l'URL | `FavoriteReceipt`, `PageResponse<ResourceSummary>` | Écriture propriétaire et ressources encore publiques. |
| `proposal` | `CreateProposalRequest`, `ProposalReviewRequest` | `ProposalReceipt`, `ProposalView`, `PageResponse<ProposalView>` | Validation versionnée de `proposedData`, workflow modération. |
| `report` | `CreateReportRequest`, `ReportReviewRequest` | `ReportReceipt`, `ReportView`, `PageResponse<ReportView>` | Une seule cible, propriété et historique append-only. |
| `admin` | `AdminStatsQuery` (si filtres ajoutés) | `AdminStatsView` | Agrégats et orchestration d'administration; réutiliser les DTO des modules plutôt que créer des copies. |

## Sessions, désactivation et tokens

La prochaine migration additive, à réaliser en phase 6, doit permettre au minimum de conserver `auth_sessions` (UUID, user, dates de création/expiration/révocation) et `auth_refresh_tokens` (session/famille, hash unique, dates d'émission/expiration/consommation/révocation, lien vers le successeur), ainsi que `password_reset_tokens` (user, hash unique, dates d'émission/expiration/consommation). Ce sont des propositions de tables, non présentes dans V1–V7. Un SHA-256 d'un token opaque aléatoire de forte entropie peut être recherché sans enregistrer le token brut. Les enregistrements consommés doivent être gardés pendant la période de détection de réutilisation; un refresh consommé présenté une seconde fois révoque toute sa famille/session et renvoie `401` générique. La rotation émet un nouveau refresh valable 7 jours à compter de son émission; la limite absolue maximale d'une session reste à fixer.

Après déconnexion, un JWT d'accès déjà délivré peut rester cryptographiquement valide pendant au plus ses 15 minutes résiduelles. L'API vérifie le statut utilisateur `ACTIVE` et les rôles côté serveur à chaque requête protégée afin qu'un compte suspendu/anonymisé ou rétrogradé soit bloqué dès la mise à jour du compte. Pour une révocation immédiate à la déconnexion, vérifier aussi l'identifiant de session `sid` dans un stockage partagé, ou maintenir une denylist de `jti`; sinon la fenêtre maximale d'acceptation de l'access token est 15 minutes. Cette décision de coût/disponibilité doit être appliquée à tous les nœuds.

Le reset ne retourne jamais si le courriel existe. Si le service email est absent, le backend répond `503` de façon identique pour tous les emails et indique que le canal n'est pas configuré; il ne prétend pas avoir envoyé de message et ne renvoie jamais le jeton dans la réponse ou les logs.

## Statuts et transitions proposées

Les statuts sont repris des contraintes SQL V2–V7. La matrice est une proposition de politique métier à valider avant codage; les contraintes SQL restent obligatoires et aucune route ne doit contourner les historiques append-only V7.

Seuls `USER` et `ADMIN` existent en base; le terme modérateur ci-dessous désigne un administrateur explicitement habilité, pas un troisième rôle. Pour les ressources, les changements publication/modération sont écrits dans `resource_status_history`, tandis que les contrôles de vérification sont ajoutés dans `resource_verifications` ou `resource_contact_verifications` (ces événements sont append-only); le champ d'état courant est mis à jour dans la même transaction. Pour les contacts d'urgence, les contrôles vont dans `emergency_contact_verifications` et les changements des trois axes dans `emergency_contact_status_history`. Propositions et signalements inscrivent les changements dans leurs propres tables d'historique. Une ligne historique déjà créée ne se modifie ni ne se supprime.

### Ressources — publication (`DRAFT`, `PUBLISHED`, `SUSPENDED`, `ARCHIVED`)

| État initial → cible | Acteur | Conditions nécessaires | Interdit |
|---|---|---|---|
| Création → `DRAFT` | ADMIN; proposition CREATE acceptée est convertie en brouillon par l'API | Traductions/données vérifiables; auteur si compte | Création directe publique ou initialisation `PUBLISHED` |
| `DRAFT` → `PUBLISHED` | ADMIN | Modération `APPROVED`, `published_at`, ville active, traduction française requise à valider, champs métier complets | Sans approbation; V3 l'interdit en SQL |
| `DRAFT` → `ARCHIVED` | ADMIN | Raison obligatoire; événement append-only | Suppression physique |
| `PUBLISHED` → `SUSPENDED` ou `ARCHIVED` | ADMIN; suspension automatique seulement selon règle à approuver | Motif et événement `resource_status_history`; archive renseigne `archived_at` | `PUBLISHED` avec modération `PENDING/REJECTED`; effacer l'historique |
| `SUSPENDED` → `PUBLISHED` | ADMIN | Cause levée, modération `APPROVED`, contrôle requis refait si pertinent; `published_at` | Réactivation automatique suite à un signalement |
| `ARCHIVED` → n'importe quel état | Aucun (interdit) | Créer une nouvelle ressource liée si réintroduction nécessaire, décision métier à préciser | Toute réouverture directe |

### Ressources — modération (`PENDING`, `APPROVED`, `REJECTED`)

| État initial → cible | Acteur | Conditions nécessaires | Interdit |
|---|---|---|---|
| Création → `PENDING` | Système transactionnel | Événement initial ajouté à `resource_status_history` | Commencer approuvée sans contrôle |
| `PENDING` → `APPROVED` ou `REJECTED` | ADMIN/modérateur habilité | Décision et motif audités; approbation exige les champs nécessaires | USER décide sa propre proposition; modifier l'événement après coup |
| `REJECTED` → `PENDING` | ADMIN après correction nouvelle version | Nouvelle version/raison, nouveau cycle de revue | Réutiliser l'ancienne approbation sans revue |
| `APPROVED` → `PENDING` | ADMIN | La ressource est d'abord passée de `PUBLISHED` à `SUSPENDED` ou `DRAFT`; changement substantiel soumis à revue | La garder publiée avec état modération non approuvé (contrainte V3) |

### Ressources — vérification (`UNVERIFIED`, `PENDING`, `VERIFIED`, `EXPIRED`)

| État initial → cible | Acteur | Conditions nécessaires | Interdit |
|---|---|---|---|
| `UNVERIFIED`/`EXPIRED` → `PENDING` | ADMIN/initiateur de vérification | Créer un événement de vérification en attente ou déclencher le contrôle | Présenter comme vérifiée pendant l'attente |
| `PENDING` → `VERIFIED` | Vérificateur ADMIN habilité | `outcome=CONFIRMED`, source référencée, date de contrôle; historique append-only | Auteur de contribution qui s'auto-vérifie |
| `PENDING` → `UNVERIFIED` | ADMIN après `NOT_CONFIRMED`/`UNREACHABLE` | Historique de résultat | Assimiler absence de preuve à vérification positive |
| `VERIFIED` → `EXPIRED` | Système au terme d'une validité ou ADMIN invalide | Dernier contrôle expiré/invalide; enregistrer transition | Garder `VERIFIED` comme preuve fraîche après échéance |
| `VERIFIED` → `PENDING` | ADMIN | Nouveau contrôle nécessaire, historique d'invalidation | Effacer/remplacer les vérifications précédentes |

### Contacts d'urgence — règles supplémentaires

| État initial → cible | Acteur | Conditions nécessaires | Interdit |
|---|---|---|---|
| Création → `DRAFT/PENDING/UNVERIFIED` | ADMIN | Aucun numéro n'est public; source/preuve ajoutée dans l'historique séparé | Import/publication sans source officielle |
| Vérification → `VERIFIED` | Vérificateur ADMIN habilité | Dernier résultat `CONFIRMED`, source officielle active, `valid_until > checked_at` et `valid_until > maintenant`; statut et `emergency_contact_status_history` en même transaction | Sources `RESOURCE_OPERATOR/OTHER`, date échue ou événement absent |
| Tout contact → `PUBLISHED` | ADMIN | Publication `APPROVED`, statut `VERIFIED`, source officielle active, validité future, `published_at`; le filtre public répète ces tests à chaque lecture | Publier si un seul critère manque; rendre un contact expiré public |
| `PUBLISHED` → `SUSPENDED/ARCHIVED` | ADMIN ou système à l'expiration selon politique approuvée | Historique append-only, motif; retrait public immédiat | Supprimer historique; continuer à exposer après expiration même si la mise à jour batch est en retard |
| Changement du numéro | ADMIN | Réinitialiser l'état de vérification et republier seulement après une nouvelle preuve officielle | Conserver la vérification de l'ancien numéro |

### Propositions (`SUBMITTED`, `IN_REVIEW`, `ACCEPTED`, `REJECTED`, `WITHDRAWN`)

| État initial → cible | Acteur | Conditions nécessaires | Interdit |
|---|---|---|---|
| Création → `SUBMITTED` | USER authentifié | `CREATE` sans cible/base version; `UPDATE` avec cible et `base_resource_version`; historique initial | Soumission visiteur ou JSON non objet |
| `SUBMITTED` → `IN_REVIEW` | ADMIN/modérateur | Attribution/revue et historique append-only | Auteur seul décide |
| `SUBMITTED` → `WITHDRAWN` | Auteur; ADMIN si action motivée | Pas encore de décision finale; historiser | Retirer une proposition acceptée/rejetée |
| `IN_REVIEW` → `ACCEPTED` | ADMIN/modérateur | Vérification de `base_resource_version`; accepted exige `reviewed_by_user_id` et `reviewed_at` (V5); application atomique, proposition CREATE produit un brouillon | Publication directe sans revue complète; accepter une version obsolète |
| `IN_REVIEW` → `REJECTED` | ADMIN/modérateur | Motif et champs reviewer requis par V5; historique | Décision anonyme/non historisée |
| `IN_REVIEW` → `WITHDRAWN` | Auteur avec autorisation de retrait confirmée, ou ADMIN | Politique et motif à approuver, événement de statut | Modification directe de l'historique |
| `ACCEPTED/REJECTED/WITHDRAWN` → autre état | Aucun (interdit) | Nouvelle contribution si besoin | Réécrire état terminal ou supprimer audit |

### Signalements (`OPEN`, `IN_REVIEW`, `RESOLVED`, `DISMISSED`)

| État initial → cible | Acteur | Conditions nécessaires | Interdit |
|---|---|---|---|
| Création → `OPEN` | USER authentifié | Exactement une cible; auteur conservé; historique initial | Signalement anonyme ou deux cibles |
| `OPEN` → `IN_REVIEW` | ADMIN/modérateur | Attribution facultative; événement de statut | USER change l'état de traitement |
| `OPEN/IN_REVIEW` → `RESOLVED` | ADMIN/modérateur | Résolution et `resolved_at`; événement append-only | Clôturer sans résultat ni historique |
| `OPEN/IN_REVIEW` → `DISMISSED` | ADMIN/modérateur | Motif; `resolved_at`; historique | Rejeter sans raison d'audit |
| `RESOLVED/DISMISSED` → autre état | Aucun (interdit par ce contrat) | Nouveau signalement si nouveau problème; éventuelle réouverture à valider | Modifier l'événement passé |
| Tout signalement → mutation de la cible | Personne via cette route | Un ADMIN traite séparément la ressource/contact avec ses propres règles | Le rapport ne suspend ni vérifie ni publie automatiquement sa cible |

## Décisions/prérequis avant implémentation métier

1. La responsable a validé les durées et règles de tokens ci-dessus; la migration de session/refresh/reset reste à implémenter en phase 6, avant les parcours d'authentification. La durée exacte du token de reset et la durée de session maximale restent à décider.
2. Valider la politique de mot de passe proposée (12–128 caractères), la limitation de débit et le stockage sécurisé des tokens Android.
3. Valider la matrice de transition ci-dessus, notamment qui attribue ADMIN et le comportement d'anonymisation d'un administrateur.
4. Fixer le schéma détaillé/versionné de `proposedData` et les limites de taille; fixer les champs de ressource nécessaires à la publication.
5. Choisir la stratégie de distance (requête PostgreSQL sphérique ou PostGIS), le champ `openNow` (calcul à la demande) et les règles d'arrondi des distances.
6. Valider si `GET /admin/users` expose le courriel aux administrateurs et selon quel audit; aucun hash de mot de passe ne peut être exposé.
7. Le module `resource` devra ajouter par migration additive `resources.fee_status VARCHAR(20) NOT NULL DEFAULT 'UNKNOWN'` et `CHECK (fee_status IN ('FREE','PAID','PARTIALLY_FREE','UNKNOWN'))`; filtre exact `feeStatus=...`. N'appliquer aucun fallback qui assimile `UNKNOWN` à `FREE` ou `PARTIALLY_FREE`.

La spec OpenAPI est la source machine-readable, mais toute route reste à implémenter et tester avant d'être annoncée comme disponible.
