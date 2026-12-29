# Revue de code — identifiant de l'application — 2026-12-29

- **Périmètre** : branche `feat/identifiant-omnicontacts` à `fd5f729` :
  identifiant, compte Android, retour de Google, reconnaissance du téléphone,
  les deux applications installées ensemble. Non relus : la CI, le coffre, la
  lecture de la SIM, `ANDROID_ID` sur un appareil réel.
- **Relecteur** : lecture indépendante, par un modèle différent de celui du
  code ; chaque constat vérifié ensuite dans le code avant verdict.
- **Verdict global** : approuvé avec réserves (passage sur l'appareil à jouer)

## Constats

| # | Sévérité | Constat | Verdict | Résolution |
| --- | --- | --- | --- | --- |
| 1 | haute | `Sauvegardes.kt` : une sauvegarde de la 0.15 ne portait pas l'identifiant du téléphone ; au passage, les fiches de la SIM auraient perdu leur lien | Corrigé | identifiant écrit dès la 0.15, avant sa fusion |
| 2 | moyenne | La sauvegarde automatique ne suit pas dans la nouvelle application, sans que rien ne le dise | Corrigé | l'écran le propose après la restauration ; journal et procédure complétés |
| 3 | moyenne | Le client Google repris de l'ancienne application ne vaut pas pour le nouvel identifiant | Corrigé | dit au journal et dans la procédure |
| 4 | basse | `docs/verification-manuelle/android.md` attendait encore un compte « unicontacts » | Corrigé | procédure mise à jour |

## Points vérifiés hors constats

- Type de compte, filtre de retour, fournisseur de fichiers et raccourcis
  cohérents
- L'import du stockage local ignore le compte de l'ancienne application
- Essai sur émulateur : contact passé d'une application à l'autre
