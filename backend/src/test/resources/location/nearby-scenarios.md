# Scénarios d’intégration à activer après validation du catalogue

Ces cas ne sont pas exécutés par Maven. Utiliser MockMvc sans jeton, le profil test et
une transaction annulée après chaque cas sur PostgreSQL isolé. Ne jamais utiliser la
base de développement. Réutiliser les fixtures et le mapper ResourceSummary du membre 2.

## Jeu synthétique

Origine (0, 0), rayon 1 km. Créer deux catégories X et Y et une ville et une région
actives avec traductions fr-MA et ar-MA. Donner à chaque ressource admissible un nom
dans les deux langues et un feeStatus fourni par la future migration du catalogue.

| Ressource | Latitude | Longitude | Catégories | Attendu |
| --- | --- | --- | --- | --- |
| A | 0 | 0 | X et Y | distance nulle, une seule occurrence |
| B | 0 | 0.002 | Y | deuxième |
| C | 0 | 0.005 | X | troisième |
| D | 0 | 0.020 | X | hors rayon |
| E | NULL | NULL | X | exclue avant calcul |

Ajouter au centre des variantes brouillon en attente, refusée non publiée,
suspendue et archivée avec date d’archive. Toutes sont exclues du contenu et du total.
V3 interdit une ligne publiée non approuvée. Vérifier ce cas séparément sur le
prédicat du catalogue sans désactiver les contraintes SQL.

## Assertions HTTP à programmer

- GET /api/v1/locations/nearby?latitude=0&longitude=0&radiusKm=1 en invité donne
  200 et A, B, C. Vérifier chaque résumé contre le contrat commun, les contacts
  filtrés et les distances avant arrondi. Ne pas enregistrer la position de recherche.
- Avec size=2, page 0 donne A, B puis page 1 donne C. Vérifier totalElements=3,
  totalPages=2 et hasNext vrai puis faux. Avec X et size=1, obtenir A puis C,
  totalElements=2. Ajouter un ex æquo et vérifier la stabilité après choix du départage.
- Avec sort=distanceKm,desc obtenir C, B, A. Tester aussi name et updatedAt dans
  les deux sens avec des noms et des dates distincts.
- Avec une catégorie active vide, attendre 200, content vide, totalElements=0,
  totalPages=0 et hasNext faux.
- Comparer Accept-Language fr-MA et ar-MA, y compris ville, région et catégories.
  Retirer ensuite une traduction arabe et vérifier le repli français. Vérifier
  Content-Language selon la convention retenue pour les pages multilingues.
- Rejouer les entrées invalides de NearbySearchQueryTest via HTTP, attendre 400.
  Vérifier que les erreurs, journaux HTTP, traces SQL et métriques ne contiennent
  aucune coordonnée de recherche. Vérifier aussi la configuration du proxy.
