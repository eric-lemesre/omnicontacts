# Revue de code — croisement des signes — 2026-12-29

- **Périmètre** : branche `feat/croisement-des-signes` à `415855f` : 144
  formules, calcul, passage à l'application, affichage sur la fiche, exigence.
- **Relecteur** : lecture indépendante, par un modèle différent de celui du
  code ; chaque constat vérifié ensuite dans le code avant verdict. Les textes
  ont été relus et acceptés par le responsable du dépôt.
- **Verdict global** : approuvé avec réserves (affichage à voir sur l'appareil)

## Constats

| # | Sévérité | Constat | Verdict | Résolution |
| --- | --- | --- | --- | --- |
| 1 | basse | Aucun test ne vérifiait que seule une naissance reçoit une formule | Corrigé | test du pont, échec prouvé sur un mariage |
| 2 | basse | Le test des 144 paires acceptait un texte vide ou mal découpé | Corrigé | test sur la forme des textes |
| 3 | basse | La procédure manuelle oubliait les dates autres qu'une naissance | Corrigé | mariage ajouté au geste et au critère |

## Points vérifiés hors constats

- Année absente, 29 février, années hors de la table : aucune formule à tort
- « Dates à venir » garde les seuls signes ; le réglage masque aussi la formule
- Textes : ni doublon, ni genre supposé, ni faute relevée
