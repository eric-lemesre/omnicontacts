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
- Étant donné une copie d'un autre téléphone dans le même dossier, quand une
  sauvegarde est écrite, alors elle n'est ni comptée ni retirée.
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
- Étant donné deux restaurations de suite, quand elles sont annulées l'une
  après l'autre, alors les contacts, réglages et mots de passe d'origine
  reviennent.

Covers:

- feat~donnees-protegees~1

Needs: impl, utest, mtest

## Corbeille de trente jours

`req~corbeille-de-trente-jours~1`

**Statut : approuvée**

Quand une fiche est supprimée, par l'utilisateur, par une source dont les
suppressions se propagent ou par le retrait d'une source, le système DOIT la
garder trente jours dans une corbeille d'où l'utilisateur peut l'effacer,
seule ou avec toutes les autres.

Critères d'acceptation :

- Étant donné une fiche supprimée depuis moins de trente jours, quand la
  corbeille s'ouvre, alors elle y figure avec le temps qui lui reste ; à
  trente jours, elle n'y est plus.
- Étant donné une fiche à la corbeille, quand les contacts sont listés,
  cherchés ou publiés, alors elle n'y paraît pas.
- Étant donné une suppression encore à envoyer à une source, quand la
  corbeille est vidée, alors la suppression part tout de même.

Covers:

- feat~donnees-protegees~1

Needs: impl, utest, mtest

## Modifications récentes

`req~modifications-recentes~1`

**Statut : approuvée**

Quand un champ d'une fiche change, par l'utilisateur ou par une source, le système
DOIT garder trente jours ses valeurs d'avant et d'après, avec la date, et les
montrer pour une fiche ou pour toutes.

Rationale:
D-2027-02-15. Une saisie malheureuse ou une source qui écrase une valeur ne se voit
souvent que des jours plus tard.

Critères d'acceptation :

- Étant donné un numéro remplacé, alors la modification montre l'ancien et le nouveau.
- Étant donné une fiche créée, ou enregistrée sans changement, alors rien ne s'ajoute.
- Étant donné une modification de plus de trente jours, ou une fiche effacée, alors
  ses valeurs passées ne sont plus gardées.

Relations et groupes n'y figurent pas : ils se corrigent sur leur propre écran.

Covers:

- feat~donnees-protegees~1

Needs: impl, utest, mtest

## Annuler une modification

`req~annuler-une-modification~1`

**Statut : approuvée**

Quand l'utilisateur annule une modification récente, le système DOIT rendre aux
champs qu'elle a touchés leurs valeurs d'avant, sans toucher aux autres champs, et
traiter ce retour comme une modification de l'utilisateur.

Rationale:
D-2027-02-15. Un retour qui ne serait pas une modification ordinaire serait défait par
la source à la synchronisation suivante.

Critères d'acceptation :

- Étant donné un numéro changé puis une note ajoutée, quand le changement de numéro
  est annulé, alors l'ancien numéro revient et la note reste.
- Étant donné une annulation, alors elle figure parmi les modifications et s'annule.

Covers:

- feat~donnees-protegees~1

Needs: impl, utest, mtest

## Restauration d'une fiche

`req~restauration-d-une-fiche~1`

**Statut : approuvée**

Quand l'utilisateur restaure une fiche de la corbeille, le système DOIT la
rendre sous son identifiant, avec ses valeurs, ses canaux, ses relations dans
les deux sens et ses liens, et recréer sa copie sur les sources en écriture
d'où elle a été supprimée.

Critères d'acceptation :

- Étant donné une suppression pas encore envoyée, quand la fiche est
  restaurée, alors le référentiel est tel qu'avant la suppression.
- Étant donné une copie déjà supprimée sur une source en écriture, quand la
  fiche est restaurée, alors la synchronisation suivante l'y recrée.
- Étant donné deux fiches liées, supprimées toutes les deux, quand elles sont
  restaurées dans un ordre quelconque, alors leur relation revient.

Covers:

- feat~donnees-protegees~1

Needs: impl, utest, mtest

## Restauration sur un autre appareil

`req~restauration-sur-un-autre-appareil~1`

**Statut : approuvée**

Quand une sauvegarde écrite sur un autre appareil est restaurée, le
système DOIT garder les fiches venues de la carte SIM et du stockage local
sans les rattacher aux entrées de même identifiant de l'appareil présent.

Rationale:
Le rang d'une entrée de SIM et le numéro d'un contact local ne valent que sur
l'appareil où ils ont été lus ; ailleurs, ils désignent quelqu'un d'autre.

Critères d'acceptation :

- Étant donné une fiche venue du rang 3 d'une SIM, quand elle est restaurée
  ailleurs et que le rang 3 y porte un autre contact, alors la fiche garde ses
  valeurs et l'autre contact a la sienne.

Covers:

- feat~donnees-protegees~1

Needs: impl, utest

## Export vCard complet

`req~export-vcard-complet~1`

**Statut : approuvée**

À la demande de l'utilisateur, le système DOIT écrire tous les contacts dans un
fichier vCard, au format complet (4.0) ou compatible (3.0), avec leurs photos,
groupes, relations, clés publiques et propriétés non interprétées, et avertir que
ce fichier n'est pas chiffré.

Rationale:
D-2027-02-06, ADR-0030. On ne confie ses contacts qu'à une application dont on
peut repartir avec tout.

Critères d'acceptation :

- Étant donné un contact qui use de tous les champs, quand il est exporté au
  format complet puis importé dans une installation vide, alors il est identique.
- Étant donné une propriété que le système n'interprète pas, portée par deux
  sources, alors elle figure une fois dans le fichier.

Covers:

- feat~donnees-protegees~1

Needs: impl, utest, mtest

## Import d'un fichier vCard

`req~import-d-un-fichier-vcard~1`

**Statut : approuvée**

Quand l'utilisateur choisit un fichier vCard (2.1, 3.0 ou 4.0), le système DOIT
annoncer ce que l'import ferait, puis, après accord, y verser les contacts par la
détection des doublons, sans remplacer ce que les fiches portent déjà.

Critères d'acceptation :

- Étant donné son propre export, quand il est importé sur le même téléphone, alors
  aucune fiche n'est créée ni changée.
- Étant donné une carte illisible, alors les autres sont importées et elle est
  comptée.
- Étant donné un fichier sans contact, alors il est refusé et rien ne change.

Covers:

- feat~donnees-protegees~1

Needs: impl, utest, mtest

## Verrouillage

`req~verrouillage~1`
**Statut : approuvée**

Quand l'utilisateur a activé le verrouillage, le système DOIT faire vérifier la
personne par le téléphone avant de montrer un écran, à l'ouverture et après une
minute d'absence.

Rationale:
D-2026-12-20, D-2027-02-11. Android vérifie l'empreinte, le visage ou le code ;
l'application n'en apprend que l'issue. Les contacts partagés avec Android, les
rappels et les widgets ne sont pas protégés, et l'écran le dit.

Critères d'acceptation :

- Étant donné une première ouverture, alors le verrouillage est éteint ; l'activer
  demande une vérification réussie.
- Étant donné une saisie en cours, quand l'application se verrouille puis s'ouvre,
  alors la saisie est retrouvée.
- Étant donné un téléphone sans code ni empreinte, alors le verrouillage ne s'active
  pas et n'enferme pas dehors.
- Étant donné une sauvegarde restaurée, alors le réglage de ce téléphone ne change pas.

Covers:

- feat~donnees-protegees~1

Needs: impl, utest, mtest

## Captures d'écran interdites

`req~captures-interdites~1`
**Statut : approuvée**

Quand l'utilisateur a interdit les captures d'écran, le système DOIT empêcher celles
de l'application, et masquer son aperçu parmi les applications récentes.

Rationale:
D-2026-12-20, D-2027-02-11.

Covers:

- feat~donnees-protegees~1

Needs: impl, utest, mtest
