# Exigences — domaine sauvegarde

**Statut : ACTIVE** — domaine acté le 2026-12-29 (D-2026-12-21) à l'ouverture
du lot 7.

## Sauvegarde chiffrée

`req~sauvegarde-chiffree~1`

**Statut : approuvée**

Quand une sauvegarde est écrite, le système DOIT y placer le référentiel
entier et les réglages de l'application, chiffrés par le mot de passe de
l'utilisateur, sans aucun secret de connexion d'une source.

Rationale:
Les fiches locales, relations et préférences n'existent nulle part ailleurs ;
le fichier peut finir dans un nuage ou sur une clé (ADR-0019).

Critères d'acceptation :

- Étant donné un référentiel qui use de toutes ses tables, quand il est
  copié puis relu, alors il est identique.
- Étant donné une source avec mot de passe ou jeton, quand la sauvegarde est
  écrite, alors ni l'un ni l'autre n'y figure.
- Étant donné un mot de passe faux ou un octet altéré, quand le fichier est
  ouvert, alors il est refusé.

Covers:

- feat~donnees-protegees~1

Needs: impl, utest

## Sauvegarde automatique

`req~sauvegarde-automatique~1`

**Statut : approuvée**

Tant que la sauvegarde est activée, le système DOIT en écrire une dans le
dossier choisi à la fréquence réglée, la relire, et ne garder que le nombre
de copies réglé.

Critères d'acceptation :

- Étant donné cinq copies gardées, quand la sixième est écrite, alors la plus
  ancienne est retirée, et aucun autre fichier du dossier.
- Étant donné une écriture qui échoue, quand elle s'achève, alors aucune
  copie n'est retirée et l'écran de sauvegarde montre le motif.

Covers:

- feat~donnees-protegees~1

Needs: impl, utest, mtest

## Restauration complète

`req~restauration-complete~1`

**Statut : approuvée**

Quand l'utilisateur confirme la restauration d'une sauvegarde dont le contenu
lui a été montré, le système DOIT remplacer le référentiel et les réglages par
les siens, d'un seul tenant, et permettre de revenir à l'état précédent.

Critères d'acceptation :

- Étant donné un fichier étranger, tronqué ou d'un schéma plus récent, quand
  sa restauration est demandée, alors elle est refusée et rien ne change.
- Étant donné une source dont l'adresse diffère dans la sauvegarde, quand elle
  est restaurée, alors le mot de passe présent sur l'appareil ne lui est pas
  donné.

Covers:

- feat~donnees-protegees~1

Needs: impl, utest, mtest
