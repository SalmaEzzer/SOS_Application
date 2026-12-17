# Base de données SOS

## État implémenté

PostgreSQL est la source de vérité et n'est accessible qu'au backend. La migration V1 existante est préservée. Les migrations V2 à V8 créent le schéma relationnel ci-dessous. Elles ne chargent aucune région, ville, catégorie, ressource, source de vérification ni numéro d'urgence. Les seules lignes de référence insérées sont les deux rôles convenus `USER` et `ADMIN`.

Les tables et contraintes sont exécutées par Flyway depuis `backend/src/main/resources/db/migration/`. Les entités JPA `User`, `Role` et sessions, leurs repositories ainsi que les parcours d'authentification sont implémentés. Les entités et endpoints métier des ressources, urgences et contributions restent à développer.

## Conventions

- UUID générés par `gen_random_uuid()` pour les identifiants techniques.
- Schéma PostgreSQL `sos`, objets en `snake_case`, noms de tables au pluriel.
- Dates stockées en `TIMESTAMPTZ` (UTC); heures d'ouverture en heure locale avec fuseau IANA porté par la ressource.
- Locales acceptées : `fr-MA` et `ar-MA`; une traduction est une ligne par locale et par objet.
- Les statuts sont des `VARCHAR` bornés par `CHECK`, afin qu'une évolution exige une migration revue.
- Les clés étrangères utilisent `ON DELETE RESTRICT`; aucun effacement en cascade n'est configuré.
- Les colonnes `updated_at` sont initialisées par défaut; les futurs services devront les mettre à jour à chaque modification.
- Les tables d'historique reçoivent des entrées par les futurs services dans la même transaction que la décision correspondante. V7 refuse en base les mises à jour et suppressions de leurs événements.

## Tables créées

### V2 — identité, géographie et catégories

| Table | Contenu et règles principales |
|---|---|
| `regions` | Référentiels extensibles par code, actif et dates. Aucun code de région n'est fourni sans source approuvée. |
| `region_translations` | Nom par locale; clé primaire `(region_id, locale)`. |
| `cities` | Ville rattachée à une région; code unique dans la région. La clé `(id, region_id)` permet de contrôler la cohérence région/ville. |
| `city_translations` | Nom par locale; clé primaire `(city_id, locale)`. |
| `categories` | Code unique, catégorie parente facultative, ordre et statut actif. |
| `category_translations` | Nom et description par locale; clé primaire `(category_id, locale)`. |
| `users` | Courriel unique sans distinction de casse, hash de mot de passe, nom d'affichage facultatif, téléphone facultatif, préférence linguistique, statut et dates. L'anonymisation efface courriel et hash, conserve les références d'audit et requiert `anonymized_at`. |
| `roles` | Référentiel contraint à `USER` et `ADMIN`; ces deux codes sont créés par V2. Aucun compte administrateur n'est créé. |
| `user_roles` | Association plusieurs-à-plusieurs avec date et auteur facultatif de l'attribution; couple utilisateur/rôle unique. |

Un utilisateur actif ou suspendu possède courriel et hash; un utilisateur anonymisé n'en possède plus. Le visiteur public n'est pas représenté par une ligne ou un rôle.

### V3 — ressources, horaires et vérification

| Table | Contenu et règles principales |
|---|---|
| `resources` | Ressource localisée dans une ville; latitude/longitude facultatives mais toujours conjointes et bornées; fuseau horaire; auteurs et dates. Publication, modération et vérification ont des colonnes distinctes. Une ressource publiée doit être approuvée et avoir `published_at`. |
| `resource_translations` | Nom, description, adresse textuelle et notes d'accessibilité en français/arabe. Une traduction ne peut exister qu'une fois par ressource et locale. |
| `resource_categories` | Liaison plusieurs-à-plusieurs sans doublon. |
| `resource_contacts` | Téléphone, courriel ou site web; visibilité, statut et dates de vérification indépendants. |
| `resource_opening_hours` | Intervalles hebdomadaires par jour ISO (1=lundi à 7=dimanche). Les intervalles nocturnes se représentent par deux lignes, une de chaque côté du changement de jour. |
| `resource_schedule_exceptions_legacy` | Ancienne représentation conservée par V7 sans suppression de données; les nouveaux horaires exceptionnels utilisent les deux tables normalisées ci-dessous. |
| `verification_sources` | Références de source pour la vérification des ressources, avec type, nom, autorité et URL/référence facultatifs. |
| `resource_verifications` | Résultat horodaté, source, vérificateur éventuel, validité et note. L'historique ne remplace pas le statut courant de la ressource. |
| `resource_contact_verifications` (V6) | Historique distinct pour chaque téléphone, courriel ou site web; résultat, source, validité et vérificateur éventuel. |
| `resource_versions` | Snapshot JSONB versionné de l'état publié; unicité du numéro de version par ressource. À alimenter lors d'une publication ou modification publiée. |
| `resource_status_history` | Transitions publication/modération, acteur, date et motif. |
| `resource_schedule_exception_days` (V7) | Un en-tête unique par ressource/date indiquant fermeture complète ou journée ouverte exceptionnelle. |
| `resource_schedule_exception_intervals` (V7) | Une ou plusieurs plages pour une journée ouverte; une clé étrangère composite interdit les plages sur une journée déclarée fermée. |

Statuts de ressource : publication `DRAFT`, `PUBLISHED`, `SUSPENDED`, `ARCHIVED`; modération `PENDING`, `APPROVED`, `REJECTED`; vérification `UNVERIFIED`, `PENDING`, `VERIFIED`, `EXPIRED`. Les coordonnées sont nulles ensemble ou toutes deux valides. La région d'une ressource se déduit de sa ville.

### V4 — contacts d'urgence et sources officielles

| Table | Contenu et règles principales |
|---|---|
| `emergency_services` | Types de service par code stable; aucun code métier préchargé. |
| `emergency_service_translations` | Noms/descriptions français et arabes. |
| `official_emergency_sources` | Registre de source officielle, autorité, URL ou référence; vide jusqu'à approbation d'une source. |
| `emergency_contacts` | Numéro textuel pour conserver les formats locaux, service, région et ville facultative. La FK composite empêche une ville d'appartenir à une autre région. Statuts de publication, modération et vérification distincts. Une entrée publiée doit être approuvée et vérifiée, avec dates de vérification et d'expiration. |
| `emergency_contact_verifications` | Historique de contrôles reliés obligatoirement à une source de la table officielle; résultat, date, expiration et vérificateur éventuel. |
| `emergency_contact_status_history` | Historique des transitions des trois axes de statut, acteur, date et raison. |

Le backend devra refuser l'affichage et l'appel d'un contact dont la vérification est expirée (`valid_until <= maintenant`), même si son statut enregistré est encore `VERIFIED`. Le schéma ne contient aucun numéro d'urgence.

### V5 — favoris et contributions

| Table | Contenu et règles principales |
|---|---|
| `favorites` | Favori par couple utilisateur/ressource; clé composée évitant les doublons. L'API devra réserver cette opération aux utilisateurs authentifiés et ne favoriser que des ressources publiées. |
| `resource_proposals` | Proposition authentifiée de création (`CREATE`, sans cible) ou correction (`UPDATE`, cible et numéro de version de base obligatoires), données proposées JSONB versionnées et statut de modération. |
| `resource_proposal_status_history` | Historique des changements de statut, acteur, date et motif. |
| `reports` | Signalement authentifié ciblant exactement une ressource ou un contact d'urgence; statut, attribution et résolution. |
| `report_status_history` | Historique des décisions de traitement et motifs. |

Les statuts de contribution sont distincts du statut de publication de l'objet cible. Une proposition acceptée ne doit être appliquée qu'après contrôle de concurrence et validation/modération par l'API. Un signalement ne modifie jamais directement l'information visée.

### V8 — sessions et jetons d'authentification

| Table | Contenu et règles principales |
|---|---|
| `user_sessions` | Session liée à un utilisateur; créée avec expiration absolue maximale à 30 jours. `revoked_at` et `revocation_reason` sont cohérents et la session n'est jamais supprimée lors d'une déconnexion. |
| `refresh_tokens` | Une ligne par refresh émis; `token_hash` SHA-256 hexadécimal unique, jamais la valeur opaque. `used_at` conserve la preuve d'utilisation pour détecter le replay; `revoked_at` marque la révocation de famille. Chaque jeton expire au plus tard 7 jours après émission et pas après la session. |
| `password_reset_tokens` | Jeton associé à l'utilisateur, seul le hash SHA-256 est stocké; expiration à 30 minutes et `used_at` garantit l'usage unique. Un succès invalide également les autres demandes ouvertes. |

Les trois tables utilisent UUID, dates UTC, contraintes de cohérence et index d'accès par utilisateur/session/échéance. Le nettoyage physique des jetons expirés n'est pas encore automatisé : une future tâche de rétention devra garder les empreintes consommées assez longtemps pour détecter la réutilisation et préserver les données d'audit requises. Aucune migration V1–V7 n'a été modifiée.

## Relations principales

- Une région contient plusieurs villes; une ville appartient à une seule région.
- Les régions, villes, catégories, ressources et services d'urgence peuvent avoir une traduction par locale (`fr-MA` et `ar-MA`).
- Les catégories peuvent avoir une hiérarchie; les ressources et catégories sont reliées plusieurs-à-plusieurs.
- Une ressource possède plusieurs contacts, plages horaires, exceptions, contrôles, versions et événements de statut.
- Un service d'urgence possède plusieurs contacts, chaque contact couvrant une région et éventuellement une ville de cette même région.
- Chaque contrôle d'un numéro d'urgence référence une source officielle enregistrée.
- Un utilisateur peut posséder les rôles qui lui ont été attribués, enregistrer plusieurs favoris et soumettre plusieurs propositions/signalements.
- Un utilisateur possède plusieurs sessions; chaque session conserve les hashes des refresh tokens émis successivement. Un reset réussi consomme aussi les autres jetons reset encore actifs de cet utilisateur.
- Les références historiques vers les utilisateurs sont conservées pour audit; l'anonymisation évite la suppression physique du compte.

## Index et intégrité

Les migrations ajoutent des index sur région/ville active, hiérarchie et ordre de catégorie, ville/statut de publication, catégorie/ressource, contacts et horaires par ressource, contrôles et versions chronologiques, file de modération, file de signalements, favoris inversés et historiques. Les index partiels ciblent les entrées publiées ou les cibles présentes. Les clés étrangères nécessaires aux jointures et suppressions sont indexées par des index explicites quand la charge de recherche le demande.

Les contraintes couvrent les locales, statuts, identifiants non blancs, unicités, coordonnées, intervalles horaires, cible unique d'un signalement, cohérence région/ville, cohérence entre opération/cible d'une proposition, expiration et usage des jetons. Aucun FK ne supprime en cascade les données de contribution, session ou audit.

## Historique et conservation

Les ressources sont archivées au lieu d'être supprimées. Chaque publication ou modification publiée devra ajouter un snapshot versionné; les changements de statut et contrôles devront ajouter un événement dans leur table d'historique dans la même transaction. V7 installe des déclencheurs PostgreSQL qui refusent UPDATE/DELETE sur les snapshots, vérifications et historiques de statut/modération. Une correction se fait par un nouvel événement.

La rétention légale, la purge éventuelle des signalements/propositions rejetés, le délai de conservation des snapshots et le procédé de sauvegarde restent à définir avant mise en production. L'anonymisation d'un compte supprime ses identifiants de connexion tout en conservant les références d'audit et les contributions modérées.

## Données initiales

V2 insère uniquement les lignes de référence `USER` et `ADMIN`. Les régions, villes, catégories, services d'urgence, sources officielles, ressources et numéros restent vides. Ajouter ces référentiels uniquement à partir de fichiers ou sources approuvés et avec une migration de données dédiée, distincte des migrations de structure.

## Prochaines migrations

V1 est préservée. V2–V7 couvrent l'identité, les données géographiques/métier et l'intégrité historique; V8 ajoute les sessions et jetons d'authentification. Les futures évolutions doivent être additives; ne jamais modifier une migration déjà appliquée sur une branche partagée. Hibernate reste en `ddl-auto=validate`. La future migration `fee_status` appartient au module ressources et n'est pas incluse.

## Contrats encore nécessaires

Avant les endpoints métier, fixer les schémas DTO de lecture/recherche et d'écriture, les règles de pagination/tri, la locale et le fallback de traduction, les validations des horaires et coordonnées, les filtres de publication/vérification, les transitions de modération, les erreurs HTTP, et la représentation/version du JSON `proposed_data`. Les endpoints devront interdire au public toute ressource non publiée et tout contact d'urgence non vérifié ou expiré.
