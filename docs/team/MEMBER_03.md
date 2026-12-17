# Membre 3 — Soufiane (@soufianeettanjy7-glitch)

## Mission et branche
**Branche :** feature/map-emergency. Carte, géolocalisation, proximité, itinéraires, SOS, contacts d'urgence et endpoints correspondants.

## Prérequis et commandes
Lire docs/INSTALLATION.md, API.md, DATABASE.md et DECISIONS.md. Créer depuis main synchronisée : git switch main; git pull --ff-only origin main; git switch -c feature/map-emergency. Android : .\gradlew.bat :app:assembleDebug. Tests backend depuis backend/ : .\mvnw.cmd test.

## Déjà disponible
MapScreen.kt et EmergencyScreen.kt existent comme écrans préparatoires. SOSNavigation.kt contient déjà les destinations; ne pas dupliquer. PostgreSQL possède les tables géographiques/urgences mais aucun contact officiel ni numéro n'est chargé. Les endpoints de localisation et urgence sont documentés, non implémentés.

## À réaliser
Carte et gestion permission localisation, ressources à proximité, navigation/itinéraire après validation du fournisseur, écran SOS et contacts officiels provenant exclusivement des APIs. Les écrans restent utilisables si permission refusée ou API vide. Le fournisseur cartographique est à valider avec Salma, sans bloquer le démarrage d'autres modules.

## Endpoints et tables
Public : GET /api/v1/locations/regions, /locations/regions/{regionId}/cities, /locations/cities/{cityId}, /locations/nearby; GET /api/v1/emergency/services, /emergency/contacts, /emergency/contacts/{contactId}. Admin du module : GET/POST/PATCH /api/v1/admin/locations/regions et /cities (routes de collection/détail précisées par OpenAPI); GET/POST/PATCH /api/v1/admin/emergency/contacts, vérification, statut, sources officielles et historique. ADMIN obligatoire.
Tables : regions/region_translations, cities/city_translations, emergency_services/translations, official_emergency_sources, emergency_contacts, emergency_contact_verifications, emergency_contact_status_history; resource coordinates/contacts pour proximité.

## Fichiers et dépendances
Android : features/map/, features/emergency/ et tests. Backend : location/, emergency/ et tests. M2 fournit ressources/catégories; M5 consomme les APIs d'administration; navigation, Design System, sécurité globale, OpenAPI et migrations sont coordonnés par Salma.

## Ordre et prompts Codex
1. « Inspecte code, contrat et décisions carte/SOS. Liste les choix nécessaires sans choisir à la place de l'équipe. »
2. « Implémente les endpoints de ville/proximité et les tests, sans modifier les migrations déjà appliquées. »
3. « Prépare UI permission refusée, liste vide, carte et itinéraire après validation fournisseur. »
4. « Implémente contacts officiels, filtre publication/vérification/expiration et endpoints Admin d'urgence. »
5. « Vérifie qu'aucun numéro non vérifié ou faux n'est exposé; exécute tests concernés et prépare PR. »

## Validation et PR
Tester coordonnées WGS84, permission refusée, proximité, locale, source officielle active et vérification non expirée. Pas d'action d'appel sans numéro vérifié. PR feature/map-emergency vers main avec choix fournisseur validé, résultats et captures.
