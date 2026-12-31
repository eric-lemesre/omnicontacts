# Revue de code — sélection multiple — 2026-12-29

- **Périmètre** : branche `feat/selection-multiple` à `98689a4` : choix dans la
  liste, SMS et e-mail à plusieurs. Non relus : le comportement des
  applications destinataires, les documents.
- **Relecteur** : lecture indépendante, par un modèle différent de celui du
  code ; chaque constat vérifié ensuite dans le code avant verdict.
- **Verdict global** : approuvé avec réserves (essai sur le téléphone à jouer)

## Constats

| # | Sévérité | Constat | Verdict | Résolution |
| --- | --- | --- | --- | --- |
| 1 | haute | Sa propre fiche, filtrée ou favorite, était choisie par « Tous » | Corrigé | écartée par son identifiant, avec son test |
| 2 | moyenne | Une fiche masquée par un filtre redevenait choisie à son retrait | Corrigé | ce qui n'est plus montré n'est plus choisi |
| 3 | basse | Des milliers de destinataires pouvaient arrêter l'application | Corrigé | 200 au plus, avec un message |
| 4 | basse | La ligne « Mon profil » restait annoncée comme active | Corrigé | plus d'action en sélection |
| 5 | basse | Boutons muets sans rien de choisi | Corrigé | grisés |
| 6 | basse | La rotation fermait l'avertissement | Corrigé | gardé |

## Points vérifiés hors constats

- Numéros réduits à leurs chiffres : rien d'autre n'entre dans l'adresse SMS
- Essai sur émulateur : un SMS s'ouvre avec les deux numéros séparés par « ; »
