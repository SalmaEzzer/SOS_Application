# SOS Admin Web

Fondation de l'interface d'administration SOS. Les pages `/resources`, `/categories`, `/cities`, `/users`, `/proposals`, `/reports`, `/emergency` et `/settings` sont des squelettes de navigation : elles n'affichent pas de données ou d'actions fictives.

## Prérequis et commandes

- Node.js 20.19+ ou 22.12+ et npm.
- `npm ci` installe les versions verrouillées dans `package-lock.json`.
- Depuis la racine `admin/`, `npm run dev` démarre Vite sur `http://localhost:5173`.
- `npm run build` vérifie TypeScript strict et construit le site dans `dist/`.
- `npm run lint` vérifie les règles ESLint.
- `npm test` exécute les tests Vitest.

En développement, Vite relaie `/api/v1` vers `http://localhost:8080`. Pour une API distante, définir `VITE_API_BASE_URL` à partir de `.env.example`; ne jamais mettre de jeton ni secret dans une variable Vite, car ces valeurs sont incorporées au bundle. Toute URL de production doit être HTTPS, directement ou via le proxy de même origine.

## Accès et session

La page de connexion utilise les endpoints backend existants. Après login, elle demande `GET /api/v1/admin/session`; une réponse autre que le rôle `ADMIN` n'ouvre pas l'interface et la session rejetée est révoquée. Les permissions backend restent obligatoires. Les tokens sont conservés uniquement en mémoire JavaScript et effacés à la déconnexion/au rechargement; aucun jeton ou mot de passe n'est journalisé.

Le frontend n'offre pas de création de comptes ou d'attribution de rôle. Le premier ADMIN doit être provisionné par l'opérateur autorisé avec la procédure sécurisée décrite dans [`docs/INSTALLATION.md`](../docs/INSTALLATION.md#créer-le-premier-administrateur).

## Organisation

`src/app` regroupe le shell, le routage, l'authentification et la langue; `components` les briques réutilisables; `pages` les écrans de navigation; `features` les modules métier à ajouter; `services` la session et HTTP; `hooks`, `types`, `utils` les aides communes. Les traductions initiales sont français `fr-MA` et arabe `ar-MA` avec direction RTL.
