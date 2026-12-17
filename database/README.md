# PostgreSQL et migrations

Les migrations SQL Flyway versionnées se trouvent dans `../backend/src/main/resources/db/migration/` afin d'être embarquées dans le JAR. V1 crée le schéma `sos`; V2 à V7 créent la fondation des tables métier décrite dans [`../docs/DATABASE.md`](../docs/DATABASE.md). Seuls les rôles `USER` et `ADMIN` sont préchargés; aucune ressource, ville, source officielle ou numéro d'urgence n'est inséré. Ne modifie pas une migration déjà appliquée : ajoute une nouvelle migration additive.
