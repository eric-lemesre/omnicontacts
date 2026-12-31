# Revue de code — corbeille — 2026-12-29

- **Périmètre** : branche `feat/corbeille` à `9f1f3c3` : garde et retour d'une
  fiche dans le cœur, schéma 5 de la base, pont UniFFI, écran. Non relus : les
  tests, la documentation, l'écriture vCard en détail, le comportement réel de
  Google à la recréation d'une fiche.
- **Relecteur** : lecture indépendante, par un modèle différent de celui du
  code ; chaque constat vérifié ensuite dans le code avant verdict.
- **Verdict global** : approuvé avec réserves (essais sur l'appareil à jouer)

## Constats

| # | Sévérité | Constat | Verdict | Résolution |
| --- | --- | --- | --- | --- |
| 1 | haute | `corbeille.rs` : une copie laissée sur une source, puis effacée là-bas, faisait supprimer de nouveau la fiche restaurée, et ses autres copies avec elle | Corrigé | tout lien restauré demande la recréation de sa copie si elle manque ; essai |
| 2 | moyenne | `synchronisation.rs` : une suppression refusée par la source se reprogrammait alors que la fiche venait d'être restaurée | Corrigé | sans effet si une fiche en place porte la copie ; essai |
| 3 | moyenne | `corbeille.rs` : une fiche restaurée se détachait d'une source en lecture seule qui l'avait toujours, et y revenait en double | Corrigé | le lien est gardé ; essai |
| 4 | moyenne | `reliure.rs` : une relation rattachée à la main revenait avec sa forme sans fiche à côté d'elle | Corrigé | rattachements gardés dans la corbeille et refaits si la copie écrit toujours la relation ; essai |
| 5 | moyenne | `relations.rs` : une fusion de doublons ignorait la corbeille, et la relation se perdait au retour | Corrigé | fiches jetées, porteuses et rattachements redirigés comme les autres |
| 6 | basse | `synchronisation.rs` : l'échec d'une écriture n'était pas annulé sur une fiche supprimée entre-temps | Corrigé | annulé aussi dans la corbeille |
| 7 | basse | `groupes.rs` : un groupe renommé ou supprimé réapparaissait avec une fiche restaurée | Corrigé | appliqué aux fiches jetées ; essai |
| 8 | basse | `lib.rs` du pont : les fiches échues ne s'effaçaient qu'à l'ouverture de la corbeille, et restaient dans les sauvegardes | Corrigé | effacées à l'ouverture de l'application et avant chaque sauvegarde |

## Points vérifiés hors constats

- Conformité EARS des exigences nouvelles : ok
- Absence de tag de complaisance (le code tagué réalise l'exigence) : ok
- Niveau de test conforme au Needs déclaré : ok ; la procédure `mtest` sur
  l'appareil reste à jouer
- Passage du schéma 4 au schéma 5, unicité des liens à l'enregistrement
