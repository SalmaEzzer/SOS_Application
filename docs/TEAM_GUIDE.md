# Guide d’équipe (6 personnes, niveaux débutants)

## Répartition

La répartition est indicative ; chaque fonctionnalité reste revue par une autre personne.

| Domaine | Responsabilité |
|---|---|
| Android UI | Écrans Compose, navigation et thème partagé |
| Android data | API cliente, DTO, repositories et erreurs réseau |
| Android domaine | États, cas d’usage et coordination avec les contrats API |
| Backend API | Contrôleurs, DTO HTTP et validation |
| Backend métier/sécurité | Services, règles métier et Spring Security/JWT |
| Données/intégration | Migrations, PostgreSQL, documentation et intégration transverse |

Avant de se partager les routes, consulter `docs/API.md` et `docs/openapi/sos-v1.yaml`. Le contrat est la source commune pour Android et Admin Web; il ne prouve pas qu'une route existe dans le backend. Confirmer son implémentation dans l'inventaire API et par un test avant de brancher une page dessus. Health, auth, refresh/logout et profil fonctionnent déjà. L'envoi réel des emails de réinitialisation attend la configuration d'un fournisseur.

## Ajouter une feature Android connectée

La fondation commune se trouve sous `app/src/main/java/com/supmti/sos_application/core/network/`. Pour chaque feature, ajouter ses DTO dédiés et une interface Retrofit; réutiliser l'instance commune `SosApi`/client dans `SOSApplication.apiClient` plutôt que créer un OkHttp client concurrent. Les routes sont relatives à `/api/v1/`.

```kotlin
data class ResourceSummaryDto(val id: String, val name: String)

interface ResourceApi {
    @GET("resources")
    suspend fun listResources(@Query("page") page: Int = 0): ResourcePageDto
}

class ResourceRepository(private val api: ResourceApi) {
    suspend fun list(page: Int) = api.listResources(page)
}
```

Le repository traduit les exceptions avec `ApiErrorMapper` et retourne `NetworkResult<T>`; ne masque pas les erreurs et ne renvoie jamais les tokens ou données privées dans les messages. Un ViewModel appelle le repository dans `viewModelScope`, puis expose un `StateFlow<UiState<T>>` en lecture seule. L'écran Compose collecte cet état et affiche le chargement, le contenu, une erreur réseau, une erreur de validation ou un état session expirée avec les composants SOS existants.

Exemple de flux attendu :

```kotlin
private val _state = MutableStateFlow<UiState<ResourcePageDto>>(UiState.Loading)
val state: StateFlow<UiState<ResourcePageDto>> = _state.asStateFlow()

fun load(page: Int) = viewModelScope.launch {
    _state.value = UiState.Loading
    _state.value = when (val result = repository.listResult(page)) {
        is NetworkResult.Success -> UiState.Success(result.value)
        is NetworkResult.Failure -> UiState.Error(result.error)
    }
}
```

Garder une seule interface/repository/ViewModel par fonctionnalité, valider les DTO face à OpenAPI et ajouter des tests unitaires sur le résultat et les erreurs. Pour les nouvelles routes authentifiées, le client ajoute le JWT automatiquement; ne transmettez pas le refresh token aux repositories métier.

Faire tourner les rôles pour partager les connaissances. Aucun module n’appartient exclusivement à une personne.

## Conventions de nommage

- Kotlin : `UpperCamelCase` pour types, `lowerCamelCase` pour propriétés/fonctions, constantes `UPPER_SNAKE_CASE` seulement pour les constantes réellement globales.
- Java : `UpperCamelCase` pour types, `lowerCamelCase` pour membres ; packages en minuscules.
- Fichiers et répertoires : noms explicites en minuscules ; SQL `V<version>__<description_en_snake_case>.sql` (si Flyway est validé).
- Android : suffixer clairement `ViewModel`, `Repository`, `DataSource`, `Dto`, `Entity` selon la couche. Éviter les noms génériques `Manager`/`Utils` sans rôle précis.
- API : chemins de ressources au pluriel ; JSON `camelCase`.
- API : UUID issus des clés SQL; dates/instants ISO 8601 avec fuseau; `fr-MA`/`ar-MA`; pagination page zéro, taille max 50 et réponse commune. Ne pas ajouter un paramètre ou un statut local divergent du contrat sans le mettre à jour d'abord.

## Git et GitHub

- `main` contient un état intégrable ; elle est protégée contre les poussées directes lorsque les règles GitHub sont disponibles.
- Une branche courte par changement : `feat/description`, `fix/description`, `docs/description`, `refactor/description`, `chore/description`.
- Commits : format simple de type Conventional Commits, par exemple `feat(android): ajoute le shell de navigation`, `docs: précise le contrat API`. Un commit décrit une modification cohérente.
- Ouvrir une Pull Request vers `main`, expliquer contexte, changements, limites et vérifications ; lier l’issue si elle existe ; ajouter captures pour changement UI.
- Au moins une revue d’un coéquipier avant fusion ; auteur répond aux commentaires et garde la PR focalisée. Pas d’auto-approbation.
- Avant fusion : vérifier compilation et validations pertinentes, relire diff et secrets, migrations, accessibilité ou compatibilité API selon la portée. Ne pas affirmer une vérification qui n’a pas été exécutée.
- Résoudre les conflits avec compréhension du code et demander l’aide d’un coéquipier plutôt que supprimer des changements inconnus.

## Règles de développement

- Pas de logique métier dans l’UI ou le contrôleur HTTP ; respecter les frontières décrites dans `ARCHITECTURE.md`.
- Éviter la duplication : rechercher les composants/services existants avant d’en créer un nouveau. Extraire uniquement les abstractions qui clarifient un motif réel.
- Ne pas ajouter de dépendance sans besoin identifié et revue de version/licence/maintenance.
- Configurer secrets et environnements hors du code ; aucune donnée personnelle dans logs ou fixtures commitées.
- Toute modification de schéma inclut une migration additive relue et une note sur compatibilité.
- Contrôleurs exposent des DTO dédiés; ne jamais renvoyer une entité JPA, `passwordHash`, jeton, ou champ interne. Les listes privées sont filtrées par le propriétaire authentifié dans le service, pas seulement par le client.
- Ressource publique = publiée et approuvée. Un contact d'urgence public exige en plus vérification non expirée et source officielle active, vérifiées au moment de la lecture. Ne jamais ajouter de numéro, source ou ressource de démonstration aux données réelles.
- Les transitions de statuts documentées comme proposées doivent être validées par la responsable avant l'implémentation. Chaque décision de modération/vérification écrit son historique dans la même transaction.
- Les fonctionnalités d’urgence doivent être explicites sur leur fiabilité et leur couverture ; ne jamais laisser croire qu’un écran ou numéro non connecté est un service opérationnel.

## Admin Web (`admin/`)

- Installer avec `npm ci`, vérifier avec `npm run build`, `npm run lint` et `npm test`.
- Respecter les dossiers `src/app`, `components`, `pages`, `features`, `services`, `hooks`, `types` et `utils`; placer les composants métier dans leur feature plutôt que dans les composants communs.
- Ne stocker les access/refresh tokens ni dans `localStorage`, ni dans `sessionStorage`, ni dans IndexedDB; ne jamais journaliser identifiants secrets ou mots de passe.
- Protéger les écrans par la route et vérifier les rôles auprès du backend; l'autorisation backend prévaut toujours sur l'état React.
- Garder les données métier absentes des squelettes jusqu'à disponibilité d'API réelle. Tests UI/API avec fixtures explicitement synthétiques et tests serveur avec une base jetable.
- Conserver le support `fr-MA` et `ar-MA`, RTL, navigation clavier, focus visible et cibles tactiles d'au moins 44 px pour les commandes web.
