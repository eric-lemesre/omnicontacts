# Revue de code — sauvegarde et restauration (PR 32) — 2026-12-29

- **Périmètre** : branche `feat/sauvegarde` jusqu'à `4e9d767` : copie et
  relecture de la base dans le cœur, enveloppe chiffrée, archive, dossier des
  sauvegardes, restauration, écran. Non relus : les tests, la documentation
  hors ADR-0019 et exigences, `LignesReglage.kt`, le comportement réel des
  fournisseurs de documents en ligne.
- **Relecteur** : lecture indépendante, par un modèle différent de celui du
  code ; chaque constat vérifié ensuite dans le code avant verdict.
- **Verdict global** : approuvé avec réserves (essais sur l'appareil à jouer)

## Constats

| # | Sévérité | Constat | Verdict | Résolution |
| --- | --- | --- | --- | --- |
| 1 | haute | `Sauvegardes.kt` : une seconde restauration écrasait l'état d'origine, comme une restauration refusée ou une écriture interrompue | Corrigé | un état gardé par restauration, écrit à part puis renommé ; le premier n'est jamais retiré ; un refus retire le sien |
| 2 | haute | `Sauvegardes.kt` : l'élagage suivait l'heure inscrite dans les noms ; une horloge reculée retirait la copie à peine écrite, et un second téléphone évinçait les copies du premier | Corrigé | seules les copies que l'installation a écrites et relues se retirent, dans l'ordre des écritures, jamais la dernière ; essai |
| 3 | haute | Restauration sur un autre téléphone : les rangs de la SIM et les numéros de contacts locaux désignaient d'autres personnes, dont les valeurs entraient dans les fiches restaurées | Corrigé | `req~restauration-sur-un-autre-appareil~1` : archive marquée de son installation, copies de ces sources oubliées, doublons proposés à la lecture suivante ; essai |
| 4 | moyenne | Annuler une restauration ne rendait pas les mots de passe des sources | Corrigé | l'état précédent, dans l'espace privé, garde les secrets chiffrés par le Keystore ; essai |
| 5 | moyenne | Une copie tronquée (processus tué, refus du fournisseur) comptait comme une sauvegarde | Corrigé | copie en cours notée avant l'écriture, retirée à tout échec ou à la sauvegarde suivante |
| 6 | moyenne | `EcranSauvegarde.kt` : une rotation pendant une opération perdait son résultat et permettait d'en lancer une seconde | Corrigé | état de l'opération tenu par l'application |
| 7 | moyenne | Dossier en ligne : la relecture peut venir du cache, avant l'envoi au serveur | Corrigé | l'écran dit « écrite dans le dossier », sans promettre l'envoi ; plusieurs copies restent gardées |
| 8 | basse | Une sauvegarde pendant une restauration pouvait réunir la nouvelle base et les anciens réglages | Corrigé | base et réglages se lisent et se remplacent sous un même verrou |
| 9 | basse | Un fichier choisi démesuré, ou une mémoire insuffisante, arrêtait l'application | Corrigé | marque contrôlée dès les premiers octets, 200 Mo au plus, manque de mémoire rapporté ; la base reste chargée en mémoire ; essai |

## Points vérifiés hors constats

- Conformité EARS des exigences nouvelles : ok
- Absence de tag de complaisance (le code tagué réalise l'exigence) : ok
- Niveau de test conforme au Needs déclaré : ok ; la procédure `mtest` sur
  l'appareil reste à jouer
- Aucun secret de connexion dans le fichier écrit hors de l'application
