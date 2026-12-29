# Revue de code — « Qui recontacter ? » — 2026-12-29

- **Périmètre** : branche `feat/recontacter` à `284045e` : échéance, report,
  schéma 8, écran, échange noté à l'ouverture d'un canal. Non relus : les tests
  Kotlin, la documentation, la sauvegarde chiffrée.
- **Relecteur** : lecture indépendante, par un modèle différent de celui du
  code ; chaque constat vérifié ensuite dans le code avant verdict.
- **Verdict global** : approuvé avec réserves (essai sur le téléphone à jouer)

## Constats

| # | Sévérité | Constat | Verdict | Résolution |
| --- | --- | --- | --- | --- |
| 1 | moyenne | Appeler par un raccourci ou une notification ne notait pas l'échange | Corrigé | passage par `Relais` ; un raccourci déjà posé est à refaire |
| 2 | moyenne | Écrire depuis une sélection ne notait rien | Corrigé | chaque personne suivie jointe est notée |
| 3 | moyenne | Au retour du composeur, la fiche montrait l'ancien échange | Corrigé | relue à la reprise |
| 4 | moyenne | On pouvait se voir proposé à soi-même | Corrigé | fiche « moi » écartée |
| 5 | basse | Un report plus court que l'attente ne faisait rien | Corrigé | il n'est plus proposé |
| 6 | basse | Après minuit, « Aujourd'hui » notait la veille | Corrigé | jour lu au toucher |
| 7 | basse | À la réunion de deux fiches, un vieux report survivait à un échange plus récent | Corrigé | le report suit le dernier échange |

## Points vérifiés hors constats

- Migration, corbeille ; aucune donnée ne part vers une source ou une carte
- Essai sur émulateur, corrections comprises : rythme, report, SMS et appel notés,
  notification
