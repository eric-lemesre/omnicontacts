# Revue de code — choix des champs partagés — 2026-12-29

- **Périmètre** : branche `feat/champs-partages` à `a7f02eb` : carte et texte
  partagés, dialogue de choix. Non relus : les tests Kotlin, les documents.
- **Relecteur** : lecture indépendante, par un modèle différent de celui du
  code ; chaque constat vérifié ensuite dans le code avant verdict.
- **Verdict global** : approuvé avec réserves (essai sur le téléphone à jouer)

## Constats

| # | Sévérité | Constat | Verdict | Résolution |
| --- | --- | --- | --- | --- |
| 1 | haute | Mariage, fête et dates personnalisées partaient sans être proposés | Corrigé | une case par date, avec son test |
| 2 | haute | D'une fiche sans nom, la coordonnée décochée partait comme nom | Corrigé | « Contact » à la place |
| 3 | moyenne | Une valeur arrivée pendant le choix partait sans avoir été montrée | Corrigé | seul ce qui est retenu part, et non tout sauf l'exclu |
| 4 | basse | Deux champs au même libellé se cochaient ensemble | Corrigé | clé tirée du champ et de la valeur |

## Points vérifiés hors constats

- Note, groupes, relations et identifiant absents de la carte
- Essai sur émulateur : numéro décoché, absent de la carte écrite
