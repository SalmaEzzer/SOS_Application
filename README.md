# SOS

Socle technique d’une application mobile d’assistance permettant de rechercher des ressources et services, consulter leurs informations, signaler des problèmes et accéder à des contacts d’urgence. Ce dépôt prépare l’architecture ; il ne contient pas encore ces fonctionnalités ni un catalogue réel de ressources.

## Modules

| Répertoire | Responsabilité | État |
|---|---|---|
| [`app/`](app) | Application Android Kotlin, Jetpack Compose, Material 3 et Navigation Compose (M1 à M5 intégrés et validés). | Production / Soutenance |
| [`backend/`](backend) | API REST Java 21 / Spring Boot, Spring Security, Spring Data JPA/PostgreSQL (Migrations V1–V9, Auth, Nearby, Contributions, Admin). | Production / Soutenance |
| [`admin/`](admin) | Interface React/TypeScript d'administration (Dashboard, Gestion des ressources, villes, régions, modération). | Production / Soutenance |
| [`database/`](database) | Conventions PostgreSQL ; migrations Flyway exécutables dans `backend/src/main/resources/db/migration/`. | Schéma fondation V1–V8, sans catalogue réel |
| [`docs/`](docs) | Architecture, API, installation, décisions et guides. | Initial |

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [Base de données](docs/DATABASE.md)
- [API](docs/API.md)
- [Design system](docs/DESIGN_SYSTEM.md)
- [Installation](docs/INSTALLATION.md)
- [Guide d’équipe](docs/TEAM_GUIDE.md)
- [Décisions à valider](docs/DECISIONS.md)

## Principes

- Garder les dépendances orientées vers le domaine et séparer UI, logique métier et accès aux données.
- Ne jamais versionner secrets, jetons, mots de passe, données personnelles ou fichiers locaux Android.
- Aucune donnée fictive ne doit être présentée comme une information réelle. Utiliser des jeux de test clairement identifiés et isolés.
- Toute évolution passe par une branche et une Pull Request relue.

Voir [INSTALLATION.md](docs/INSTALLATION.md) pour l’état actuel et les prérequis.

L'application web d'administration a ses propres instructions dans [admin/README.md](admin/README.md).

## Démarrer le backend

Le backend utilise Java 21 et Maven Wrapper. PostgreSQL se lance avec Docker Compose. Les commandes détaillées et expliquées figurent dans [docs/INSTALLATION.md](docs/INSTALLATION.md).
