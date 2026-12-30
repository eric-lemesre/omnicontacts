# Revue de code — comptes du téléphone et adresses — 2026-12-29

- **Périmètre** : `req~comptes-du-telephone~1` (branche
  `feat/comptes-du-telephone`) et `req~adresse-sans-repetition~1` (branche
  `fix/adresses-lisibles`). Non fait : essai de la version corrigée sur un
  téléphone.
- **Relecteur** : lecture indépendante, par un modèle différent de celui du
  code ; chaque constat vérifié ensuite dans le code avant verdict.
- **Verdict global** : approuvé avec réserves (essai sur le téléphone à jouer)

## Constats

| # | Sévérité | Constat | Verdict | Résolution |
| --- | --- | --- | --- | --- |
| 1 | haute | Un compte retiré puis rajouté revient sous des identifiants neufs : tout le carnet était dupliqué | Corrigé | une fiche dont la copie a quitté la source se rattache à la copie nouvelle, base gardée |
| 2 | moyenne | Une suppression propagée revenait d'un compte en lecture seule | Corrigé | copie inscrite parmi les ignorées |
| 3 | moyenne | Corriger la rue jetait une commune connue de la seule répétition | Corrigé | répétition gardée tant que la commune ou le code manque |
| 4 | moyenne | Une lecture partielle du téléphone passait pour des valeurs effacées | Corrigé | import abandonné, signalé, repris ensuite |
| 5 | basse | Deux sources pouvaient naître pour un même compte | Corrigé | « lire ou créer » sous un même verrou |
| 6 | basse | Un type de compte sans nom de service arrêtait l'application | Corrigé | le type tient lieu de nom |
| 7 | basse | Un compte inchangé était relu après chaque redémarrage ; un groupe renommé n'était pas suivi | Corrigé | état gardé, titres des groupes compris ; relu après une mise à jour |
| 8 | basse | Au premier import, une relation vers un contact du même lot restait sans fiche | Corrigé | seconde lecture après un premier import |
| 9 | basse | La carte partagée gardait la répétition d'une adresse | Corrigé | retirée si la commune et le code sont connus |
| 10 | basse | Deux homonymes que seule distingue une relation sans fiche sont réunis | Rejeté | les réunir ne perd rien : les deux relations restent lisibles (D-2027-01-04) |
| 11 | basse | « Lille France » passait pour une commune | Corrigé | France va au pays ; les autres pays restent à corriger à la main |
| 12 | basse | Compte retiré ou inchangé : critères sans test | Corrigé | `ComptesTelephoneTest` |

## Points vérifiés hors constats

- Aucune écriture dans un compte repris ; notre propre compte n'est pas relu
- Restauration sur un autre téléphone : sources reprises détachées
- Table des types de relation d'Android
