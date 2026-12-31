# Exigences — domaine synchronisation

**Statut : ACTIVE** — domaine acté le 2026-11-14 (D-2026-11-09) à l'ouverture
du lot 1, rédigé depuis la spécification v0.1 (§ 2 et 5). Seules les exigences
du lot 1 sont approuvées ; les autres le seront à l'ouverture de leur lot.

## Source CardDAV

`req~source-carddav~1`

**Statut : approuvée**

Le système DOIT synchroniser le référentiel avec un carnet d'adresses CardDAV
(Murena, Nextcloud), dans les deux sens par défaut.

Rationale:
Connecteur principal, premier mis en œuvre (§ 5.1).

Critères d'acceptation :

- Étant donné un serveur CardDAV de test et un référentiel vide, quand la
  source est synchronisée, alors chaque vCard du serveur donne une fiche
  maître liée à son UID et à son ETag.
- Étant donné une fiche modifiée dans le référentiel, quand la source est
  synchronisée, alors la vCard du serveur porte la modification et son ETag
  est mis à jour.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, itest

## Source Google

`req~source-google~1`

**Statut : approuvée**

Le système DOIT synchroniser le référentiel avec les contacts d'un compte
Google par son interface CardDAV, sous une autorisation OAuth 2.0 que
l'utilisateur donne avec un identifiant client qui lui est propre, sans
dépendre des services Google Play.

Rationale:
§ 5.1 ; /e/OS ne fournit pas les services Play. Google n'ouvre plus son
CardDAV qu'à OAuth 2.0 ; l'identifiant client est celui que l'utilisateur
crée dans la console Google Cloud (D-2026-11-15, ADR-0017) ; le retour se fait
sur une adresse locale (ADR-0028).

Critères d'acceptation :

- Étant donné un compte Google autorisé par OAuth, quand la source est
  synchronisée sur un appareil sans services Google Play, alors ses
  contacts donnent des fiches maîtres liées.
- Étant donné un jeton de renouvellement gardé chiffré, quand la source est
  synchronisée, alors un jeton d'accès neuf est obtenu sans que
  l'utilisateur se reconnecte ; un jeton révoqué demande une nouvelle
  autorisation, sans rien modifier du référentiel.
- Étant donné un carnet lu par `PROPFIND` puis `addressbook-multiget`, comme
  le sert Google, quand la source est synchronisée, alors chaque carte donne
  une fiche liée à son UID et à son ETag.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest, itest, mtest

## Import du stockage local Android

`req~import-stockage-local~1`

**Statut : approuvée**

Quand l'utilisateur le demande, le système DOIT importer dans le référentiel
les contacts du stockage local Android, en passant par la détection des
doublons, sans modifier ni retirer les originaux ; il DOIT ensuite permettre
de retirer du stockage local les originaux importés, par une action distincte
confirmée explicitement.

Rationale:
Le stockage local est une source de migration vers le référentiel (§ 5.1).
La migration va au bout sans jamais être implicite : l'import ne détruit
rien, le retrait est un geste à part (D-2026-11-15, ADR-0015).

Critères d'acceptation :

- Étant donné des contacts dans le stockage local, quand l'import est lancé,
  alors chacun donne une fiche maître ou rejoint une fiche existante selon la
  détection des doublons, et le stockage local reste inchangé.
- Étant donné un import déjà fait, quand il est relancé, alors aucune fiche
  n'est créée en double.
- Étant donné des originaux importés, quand l'utilisateur confirme leur
  retrait, alors ils disparaissent du stockage local et les fiches du
  référentiel restent intactes ; sans confirmation, rien n'est retiré.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest, mtest

## Reprendre les comptes du téléphone

`req~comptes-du-telephone~2`

**Statut : approuvée**

Quand l'accès aux contacts est accordé, le système DOIT reprendre de lui-même
les contacts de chaque compte du téléphone et du stockage local, sans demander
ni identifiant ni mot de passe et sans y écrire tant que l'utilisateur ne l'a pas
demandé, puis suivre leurs changements à chaque synchronisation.

Rationale:
D-2027-01-03, ADR-0024 ; révision 2 : l'écriture se demande (ADR-0027). Réunir les contacts est l'objet de l'application : tout
redemander ferait renoncer. Les messageries recopient les contacts des autres
comptes ; elles servent à reconnaître les canaux, non à créer des fiches.

Critères d'acceptation :

- Étant donné un téléphone qui porte un compte Murena et un compte Google,
  quand l'utilisateur ouvre l'application et accorde l'accès, alors leurs
  contacts paraissent réunis, sans autre geste.
- Étant donné un contact repris avec ses adresses, dates, relations et groupes,
  alors sa fiche les porte.
- Étant donné un compte dont l'utilisateur a retiré la source, quand
  l'application synchronise de nouveau, alors il n'est pas repris ; il reste
  proposé dans « Sources ».
- Étant donné un carnet déjà relié directement, quand un compte est découvert,
  alors il est proposé et non repris d'office.
- Étant donné un compte inchangé depuis son dernier import, alors il n'est pas
  relu.
- Étant donné un compte retiré du téléphone puis rajouté, dont les contacts ont
  reçu des identifiants neufs, alors chacun retrouve sa fiche.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest, mtest

## Contacts jamais envoyés

`req~contacts-jamais-envoyes~1`

**Statut : approuvée**

Le système DOIT signaler, pour chaque compte du téléphone, les contacts que son
serveur n'a jamais reçus, et avertir avant d'écrire dans un compte qui n'a
rien envoyé.

Rationale:
D-2027-02-08. Un compte Google tenu par un service de remplacement peut garder des
contacts sans jamais les envoyer : on les croit à l'abri, et ils disparaissent
avec le téléphone.

Critères d'acceptation :

- Étant donné un compte dont aucun contact n'a d'identifiant de serveur, alors
  « Sources » dit combien n'existent que sur ce téléphone.
- Étant donné quelques contacts en attente dans un compte qui envoie, alors leur
  nombre est donné, sans alarme.
- Étant donné deux comptes d'un même service, alors ce qui gère chacun est écrit.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest, mtest

## Écriture vers les comptes du téléphone

`req~ecriture-vers-les-comptes~1`

**Statut : approuvée**

Là où l'utilisateur a allumé l'écriture vers un compte du téléphone, le système
DOIT y inscrire les modifications des contacts partagés, sans toucher aux valeurs
qu'il ne connaît pas, et NE DOIT rien écrire dans un compte où elle est éteinte,
ce qui est l'état d'origine.

Rationale:
OQ-009, D-2027-02-06, ADR-0027. L'application du compte envoie aussitôt au
serveur ce qui s'écrit dans ses contacts : une erreur ne s'y rattrape pas.

Critères d'acceptation :

- Étant donné un compte dont l'écriture est éteinte, quand une fiche liée est
  modifiée, alors aucun contact de ce compte n'est écrit.
- Étant donné un compte allumé pour tous ses contacts, quand un numéro est ajouté
  à une fiche, alors le contact reçoit ce numéro et ses autres lignes, photo
  comprise, demeurent.
- Étant donné un contact changé dans le compte depuis sa lecture, quand il est
  écrit, alors l'écriture est refusée, rien n'est perdu, et elle repart au tour
  suivant.
- Étant donné un compte que l'utilisateur veut allumer pour tous ses contacts,
  alors le nombre de contacts et les champs qui changeraient sont montrés avant
  toute écriture.
- Étant donné un contact supprimé dans le compte, alors sa fiche demeure.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest, mtest

## Partage réglé par contact et par champ

`req~partage-par-contact~1`

**Statut : approuvée**

Le système DOIT permettre, depuis les origines d'un contact, de choisir les champs
que chaque source écrite reçoit de lui, de l'ajouter à une source ou de l'en
retirer, et NE DOIT envoyer à une source aucun champ non partagé.

Rationale:
OQ-009, D-2027-02-06, ADR-0027. Une note personnelle n'a pas à partir chez un
fournisseur parce qu'un numéro y est tenu à jour.

Critères d'acceptation :

- Étant donné un contact qui ne partage que ses téléphones avec une source, quand
  sa note et un téléphone changent, alors seul le téléphone y est écrit.
- Étant donné un contact sans partage propre, alors celui de la source vaut.
- Étant donné un contact ajouté à une source écrite, quand elle se synchronise,
  alors il y est créé, une seule fois.
- Étant donné un contact retiré d'une source après confirmation, alors il y est
  supprimé et sa fiche demeure dans l'application.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest, mtest

## Copie en masse dans un compte

`req~copie-en-masse~1`
**Statut : approuvée**

Quand l'utilisateur a choisi des contacts et un compte écrit, le système DOIT y ajouter
en une fois ceux qui n'y sont pas, après avoir dit combien.

Rationale:
D-2027-02-14. Trente-cinq contacts tenus par un compte qui n'envoyait rien ont dû être
ajoutés un par un.

Critères d'acceptation :

- Étant donné des contacts dont certains sont déjà dans le compte, alors seuls les
  autres y sont créés, une seule fois, même si la copie est redemandée.
- Étant donné un compte qui n'a jamais rien envoyé, alors « Sources » propose de copier
  ailleurs ceux de ses contacts qu'aucun autre compte ne porte.
- Étant donné aucun compte écrit, alors rien n'est copié et l'écran dit où l'activer.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest, mtest

## Source SIM en lecture seule par défaut

`req~source-sim-lecture-seule~1`

**Statut : approuvée**

Là où une carte SIM est configurée comme source, le système DOIT en lire le
nom et le numéro de chaque entrée et NE DOIT rien y écrire, sauf si
l'utilisateur règle explicitement cette source en écriture.

Rationale:
Une SIM ne porte que nom et numéro (§ 5.1) ; y écrire tronquerait les fiches.
L'écriture n'est pas offerte à ce jour (ADR-0016).

Critères d'acceptation :

- Étant donné une SIM configurée comme source, quand elle est
  synchronisée, alors chaque entrée donne une fiche portant son nom et son
  numéro, ou rejoint une fiche existante selon la détection des doublons.
- Étant donné une SIM réglée par défaut, quand une fiche liée est modifiée
  dans le référentiel, alors aucune écriture n'est faite sur la SIM.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest, mtest

## Réglages par source

`req~reglages-par-source~1`

**Statut : approuvée**

Le système DOIT permettre de régler, pour chaque source, sa direction
(bidirectionnelle, lecture seule, écriture seule), son autorité (référentiel
ou cette source), le traitement des suppressions (demander, propager,
ignorer) et celui des conflits (demander, l'autorité gagne), avec pour
valeurs par défaut : bidirectionnelle, référentiel, demander, demander.

Rationale:
§ 5.2. L'autorité se règle aussi champ par champ : OQ-002 et
l'exigence `req~autorite-par-champ~1`.

Critères d'acceptation :

- Étant donné une source nouvellement ajoutée, quand ses réglages sont lus,
  alors ils valent les quatre valeurs par défaut.
- Étant donné une source réglée en lecture seule, quand une fiche liée est
  modifiée dans le référentiel, alors rien n'est écrit vers cette source.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest

## Ajout d'un carnet par son fournisseur

`req~decouverte-du-carnet~1`

**Statut : approuvée**

Quand l'utilisateur ajoute un carnet CardDAV, le système DOIT lui proposer
une liste de fournisseurs et une saisie libre de l'adresse du serveur, et
trouver lui-même l'adresse du carnet à partir de l'identifiant et du mot de
passe, sans envoyer ceux-ci hors du domaine du serveur désigné ni en clair.

Rationale:
D-2026-12-05. L'adresse d'un carnet (`https://…/addressbooks/users/…`) est
longue, propre à chaque serveur et inconnue de l'utilisateur ; les serveurs
CardDAV savent la donner (RFC 6764, RFC 6352 § 7.1).

Critères d'acceptation :

- Étant donné un serveur de test, un identifiant et un mot de passe, quand
  l'utilisateur se connecte, alors le carnet est trouvé sans que son adresse
  soit saisie.
- Étant donné un compte à plusieurs carnets, quand ils sont trouvés, alors
  les collections composées par le serveur en sont exclues et l'utilisateur
  choisit.
- Étant donné un serveur qui redirige vers un autre domaine, quand le carnet
  est recherché, alors aucun identifiant n'y est envoyé.
- Étant donné un serveur qui annonce un carnet sur un autre domaine, ou une
  adresse en `http`, quand le carnet est recherché, alors il est refusé.
- Étant donné un gestionnaire de mots de passe, quand il remplit
  l'identifiant et le mot de passe, alors les autres champs saisis demeurent.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest, itest, mtest

## Ajout d'un carnet en lecture seule

`req~ajout-en-lecture-seule~1`

**Statut : approuvée**

Quand l'utilisateur ajoute un carnet CardDAV, le système DOIT lui proposer la
lecture seule, choisie d'avance, et l'appliquer dès l'enregistrement de la
source, avant toute synchronisation.

Rationale:
D-2026-12-04. Le premier tour porte sur un carnet entier que l'application
n'a jamais lu : il ne doit rien pouvoir y modifier tant que l'utilisateur
n'a pas vérifié le résultat. Les valeurs par défaut du cœur
(`req~reglages-par-source~1`) ne changent pas : elles valent pour une source
ajoutée sans ce choix.

Critères d'acceptation :

- Étant donné un carnet ajouté sans toucher à la case, quand la source est
  enregistrée, alors elle est en lecture seule.
- Étant donné un carnet ajouté après avoir décoché la case, quand la source
  est enregistrée, alors elle se synchronise dans les deux sens.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest, mtest

## Retrait d'une source, contact par contact

`req~retrait-d-une-source~1`

**Statut : approuvée**

Quand l'utilisateur retire une source, le système DOIT lui faire choisir un
sort pour tous les contacts venus de cette seule source (les garder sans
serveur, les retirer, ou les affecter à une autre source où il écrit), lui
permettre de donner un autre de ces sorts à des contacts désignés un à un,
et n'appliquer le tout qu'après confirmation, sans rien écrire ni supprimer
sur la source retirée.

Rationale:
OQ-008, D-2026-12-02. Un contact présent aussi dans une autre source y reste
et perd seulement son lien. Changer le carnet d'une source revient à la
retirer puis à en ajouter une autre.

Critères d'acceptation :

- Étant donné un contact venu de la seule source retirée et gardé, quand le
  retrait est confirmé, alors sa fiche subsiste, sans lien.
- Étant donné un contact venu de la seule source retirée et retiré, quand le
  retrait est confirmé, alors sa fiche quitte le référentiel et rien n'est
  supprimé sur le serveur.
- Étant donné un contact affecté à une autre source, quand celle-ci se
  synchronise, alors il y est créé avec les propriétés que l'application
  n'interprète pas (photo comprise), ou rattaché à son doublon certain s'il
  y figure déjà.
- Étant donné un choix pour tous et une exception, quand le retrait est
  confirmé, alors l'exception reçoit son propre sort et les autres contacts
  le choix commun.
- Étant donné un contact présent aussi dans une autre source, quand le
  retrait est confirmé, alors sa fiche y reste liée, quel que soit le choix.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest, mtest

## Autorité réglée par champ

`req~autorite-par-champ~1`

**Statut : approuvée**

Le système DOIT permettre de désigner, pour un champ donné (par exemple les
téléphones ou les adresses), la source qui fait foi pour ce champ, et cette
désignation DOIT l'emporter, pour ce champ, sur la source de référence
générale.

Rationale:
OQ-002, tranchée le 2026-11-14 : « Google fait foi pour les téléphones,
Nextcloud pour les adresses » doit pouvoir se dire.

Critères d'acceptation :

- Étant donné Nextcloud source de référence et Google désignée pour les
  téléphones, quand un téléphone diverge entre Google et le référentiel,
  alors c'est Google qui fait foi pour ce téléphone.
- Étant donné la même configuration, quand une adresse diverge, alors c'est
  Nextcloud qui fait foi.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest

## Une seule source de référence à chaque niveau

`req~source-de-reference-unique~2`

**Statut : approuvée**

Si l'utilisateur désigne une source comme référence, générale ou pour un
champ, alors qu'une autre l'est déjà au même niveau, alors le système DOIT
refuser le réglage en nommant la source qui l'est déjà.

Rationale:
Révision 2 (2026-11-14) : l'autorité se règle aussi par champ (OQ-002).

Critères d'acceptation :

- Étant donné une source A de référence générale, quand la source B est
  désignée comme référence générale, alors le réglage est refusé et le
  message nomme A.
- Étant donné A désignée pour les téléphones, quand B est désignée pour les
  téléphones, alors le réglage est refusé ; désigner B pour les adresses est
  accepté.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest

## Conflits résolus en faveur de la source qui fait foi

`req~autorite-de-la-reference~2`

**Statut : approuvée**

Là où une source fait foi pour un champ — désignée pour ce champ, ou à
défaut source de référence générale — et que ses conflits sont réglés sur
« l'autorité gagne », quand ce champ diverge entre elle et le référentiel, le
système DOIT retenir la valeur de cette source sans créer de décision.

Rationale:
Révision 2 (2026-11-14) : l'autorité se règle aussi par champ (OQ-002).

Critères d'acceptation :

- Étant donné une source de référence générale dont un champ et celui du
  référentiel ont changé avec des valeurs différentes, quand elle est
  synchronisée, alors le référentiel prend la valeur de la source et la file
  de décisions est inchangée.
- Étant donné une autre source désignée pour ce champ, quand la source de
  référence générale diverge sur ce champ, alors elle ne l'emporte pas.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest

## Comparaison à trois voies, champ par champ

`req~fusion-trois-voies~1`

**Statut : approuvée**

Quand une source est synchronisée, le système DOIT comparer chaque champ
selon trois valeurs : celle du référentiel, celle de la source et celle du
dernier état synchronisé entre eux.

Rationale:
Sans le dernier état synchronisé, impossible de savoir quel côté a changé
(§ 5.3) ; la comparaison champ par champ évite de traiter une fiche entière
comme un conflit.

Critères d'acceptation :

- Étant donné une fiche dont seul le téléphone a changé côté source et seule
  l'adresse côté référentiel, quand la source est synchronisée, alors les
  deux modifications sont retenues sans décision.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest

## Modification d'un seul côté appliquée

`req~modification-unilaterale-appliquee~1`

**Statut : approuvée**

Quand un champ n'a changé que d'un côté depuis le dernier état synchronisé,
le système DOIT appliquer la modification à l'autre côté sans créer de
décision.

Critères d'acceptation :

- Étant donné un e-mail modifié sur la source seulement, quand elle est
  synchronisée, alors le référentiel prend la nouvelle valeur et aucune
  décision n'est créée.
- Étant donné un champ modifié des deux côtés avec la même valeur, quand la
  source est synchronisée, alors rien n'est écrit et aucune décision n'est
  créée.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest

## Divergence soumise à décision

`req~divergence-soumise-a-decision~1`

**Statut : approuvée**

Si un champ a changé des deux côtés avec des valeurs différentes, et que les
réglages de la source ne désignent pas d'autorité qui l'emporte, alors le
système DOIT créer une décision et garder la valeur du référentiel tant
qu'elle n'est pas résolue.

Critères d'acceptation :

- Étant donné un nom modifié différemment dans le référentiel et sur la
  source, quand elle est synchronisée, alors une décision de divergence est
  créée et le référentiel garde son nom.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest

## Champs multivalués comparés par valeur normalisée

`req~multivalues-par-valeur-normalisee~1`

**Statut : approuvée**

Quand un champ multivalué (téléphones, e-mails) est comparé, le système DOIT
comparer ses valeurs sous forme normalisée et fusionner sans décision une
valeur ajoutée d'un seul côté.

Critères d'acceptation :

- Étant donné `06 14 00 00 00` dans le référentiel et `+33614000000` sur la
  source, quand ils sont comparés, alors ils sont reconnus égaux.
- Étant donné un téléphone ajouté sur la source seulement, quand elle est
  synchronisée, alors il rejoint la fiche sans décision.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest

## Une adresse postale, une seule fois par fiche

`req~adresse-unique-par-fiche~1`

**Statut : approuvée**

Le système DOIT ne garder qu'une fois, sur une fiche, une adresse postale dont
deux sources rangent les mêmes mots dans des composantes différentes, et NE DOIT
réécrire aucune des deux pour cette seule différence.

Rationale:
Constaté le 2026-12-30 par l'aperçu d'un envoi : une ville rangée dans la rue par
l'un des comptes faisait deux adresses, que l'envoi aurait recopiées. L'écriture
gardée est celle qui remplit le plus de composantes.

Critères d'acceptation :

- Étant donné une adresse rangée par composantes dans une source et d'un seul
  tenant dans une autre, quand elles se réunissent, alors la fiche porte la
  première et aucune source n'est écrite.
- Étant donné la même fiche, quand un autre champ s'écrit vers la seconde
  source, alors son adresse y demeure telle quelle.
- Étant donné une adresse dont l'utilisateur corrige la répartition, alors sa
  correction part vers la source.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest

## Un numéro, une seule fois par fiche

`req~numero-unique-par-fiche~1`

**Statut : approuvée**

Le système DOIT ne garder qu'une fois, sur une fiche, un numéro de téléphone
ou une adresse électronique présents sous plusieurs écritures équivalentes.

Rationale:
D-2026-12-16. `06…` et `+336…` désignent le même numéro. L'écriture gardée est
la plus complète : avec un type, puis au format international. Elle reçoit les
types de l'autre (D-2026-12-18).

Critères d'acceptation :

- Étant donné une carte qui porte `06 39 98 00 00`, puis `+33639980000` rangé
  « mobile », quand elle est importée, alors la fiche ne porte que le second.
- Étant donné la même carte, inchangée, quand elle est de nouveau
  synchronisée, alors rien n'est écrit vers la source.
- Étant donné la même carte, quand la fiche est modifiée et que la source
  s'écrit, alors la carte écrite ne porte plus ce numéro qu'une fois.
- Étant donné deux postes d'un même numéro (`;ext=12`, `;ext=34`), quand la
  carte est importée, alors la fiche porte les deux.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest

## Type d'une valeur propagé

`req~type-d-une-valeur-propage~1`

**Statut : approuvée**

Quand le type d'un téléphone, d'un e-mail, d'une adresse ou d'un site
(domicile, mobile, travail…) a changé d'un seul côté depuis la dernière
synchronisation, le système DOIT l'appliquer à l'autre côté, dans les limites
de la direction réglée.

Rationale:
D-2026-12-10. La fusion compare les valeurs, pas leurs types : un numéro
rangé « Pro. » dans l'application restait « Perso. » sur le serveur.

Critères d'acceptation :

- Étant donné un numéro rangé `home` des deux côtés, quand il passe à `work`
  dans l'application, alors la synchronisation l'écrit `work` sur la source.
- Étant donné le même numéro, quand il passe à `work` sur la source, alors la
  fiche le reprend sans rien écrire.
- Étant donné une source qui rétablit l'ancien type, quand elle est
  synchronisée de nouveau, alors le type ne lui est pas renvoyé sans fin.
- Étant donné une fiche rattachée à une source pour la première fois, ou un
  type changé des deux côtés, quand elle est synchronisée, alors le type de la
  source l'emporte, sauf si les réglages désignent le référentiel.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest

## Type personnalisé

`req~type-personnalise~1`

**Statut : approuvée**

Quand une valeur porte un type personnalisé (libellé libre), le système DOIT
le lire, le montrer, le laisser modifier et l'écrire vers la source comme vers
les contacts du téléphone, tel que l'utilisateur l'a saisi.

Rationale:
D-2026-12-11. Google et Apple l'écrivent par `X-ABLabel`, dans le groupe de la
valeur ; lu comme une propriété inconnue, il restait invisible.

Critères d'acceptation :

- Étant donné une carte où un numéro est étiqueté « Maison de Nice », quand
  elle est synchronisée, alors la fiche le montre sous ce libellé.
- Étant donné un numéro ainsi étiqueté, quand l'utilisateur le range
  « Mobile », alors la carte écrite porte ce type et plus aucun libellé.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest

## Synchronisation jamais suspendue par une décision

`req~synchronisation-non-bloquante~1`

**Statut : approuvée**

Tant qu'une décision est en attente, le système DOIT poursuivre la
synchronisation des autres champs et des autres fiches.

Rationale:
Principe 1 (§ 2) : la synchronisation ne bloque jamais.

Critères d'acceptation :

- Étant donné une décision en attente sur le nom d'une fiche, quand la source
  est synchronisée avec un téléphone modifié sur cette même fiche et une
  autre fiche modifiée, alors les deux modifications sont appliquées.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest

## Aucune suppression sans décision

`req~suppression-sans-destruction~1`

**Statut : approuvée**

Si une suppression est détectée sur une source dont les suppressions sont
réglées sur « demander », alors le système DOIT créer une décision de
suppression et NE DOIT supprimer aucune fiche ni aucune donnée.

Rationale:
Principe 2 (§ 2) : rien n'est détruit sans décision.

Critères d'acceptation :

- Étant donné une fiche disparue de la source, quand celle-ci est
  synchronisée, alors la fiche maître et sa correspondance avec la source
  sont intactes et une décision de suppression est créée.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest

## Détection des doublons à l'import

`req~detection-doublons~1`

**Statut : approuvée**

Quand des contacts sont importés d'une source, le système DOIT détecter les
doublons avec les fiches existantes par numéro de téléphone normalisé, par
e-mail et par nom proche, et classer chaque doublon comme certain ou
probable.

Critères d'acceptation :

- Étant donné une fiche existante et un contact importé de même e-mail,
  quand l'import s'exécute, alors le doublon est détecté.
- Étant donné deux noms qui ne diffèrent que d'un accent, sans autre donnée
  commune, quand l'import s'exécute, alors le doublon est classé probable.
- Étant donné deux contacts au contenu identique, sans téléphone ni e-mail,
  quand l'import s'exécute, alors le doublon est classé certain
  (D-2027-01-04).

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest

## Doublons certains fusionnés, probables soumis

`req~traitement-des-doublons~1`

**Statut : approuvée**

Quand un doublon est détecté, le système DOIT fusionner sans décision un
doublon certain et créer une décision pour un doublon probable.

Rationale:
§ 5.4 ; les critères de certitude sont à fixer avec la détection.

Critères d'acceptation :

- Étant donné un doublon certain, quand l'import s'exécute, alors une seule
  fiche maître subsiste, liée aux deux origines.
- Étant donné un doublon probable, quand l'import s'exécute, alors les deux
  fiches subsistent et une décision de doublon est créée.

Covers:

- feat~synchronisation-sans-blocage~1

Needs: impl, utest
