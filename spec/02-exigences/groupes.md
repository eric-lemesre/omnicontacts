# Exigences — domaine groupes

**Statut : ACTIVE** — domaine acté le 2026-11-15 (D-2026-11-13) au lot 4,
rédigé depuis la spécification v0.1 (§ 8). Hiérarchie des groupes : OQ-006 ;
opérateur du filtre : OQ-003 (tranchées le 2026-11-14). Désignation des
groupes par leur chemin : ADR-0012.

## Appartenance à plusieurs groupes

`req~appartenance-multiple~1`
**Statut : approuvée**

Le système DOIT permettre qu'une fiche appartienne à plusieurs groupes.

Covers:

- feat~organisation-en-groupes~1

Needs: impl, utest

## Groupes hiérarchiques

`req~groupes-hierarchiques~1`
**Statut : approuvée**

Le système DOIT permettre de donner à un groupe un groupe parent facultatif,
sans cycle.

Rationale:
Orientation de la spécification v0.1, confirmée par OQ-006 (2026-11-14).

Critères d'acceptation :

- Étant donné B enfant de A, quand A est désigné enfant de B, alors le réglage
  est refusé.

Covers:

- feat~organisation-en-groupes~1

Needs: impl, utest

## Groupes proposés

`req~groupes-proposes~1`
**Statut : approuvée**

Quand l'utilisateur choisit les groupes d'un contact, le système DOIT lister
les groupes qui existent et proposer des groupes courants qui n'existent pas
encore, et permettre d'en ajouter plusieurs autres à la suite.

Rationale:
D-2027-01-14. Sans aucun groupe repris des comptes, le choix se réduisait à un
champ vide : rien ne montrait quoi saisir.

Critères d'acceptation :

- Étant donné aucun groupe, quand le choix s'ouvre, alors des groupes courants
  sont proposés, et aucun n'est créé tant qu'il n'est pas coché puis validé.
- Étant donné le groupe « voisins », alors « Voisins » n'est pas proposé.

Covers:

- feat~organisation-en-groupes~1

Needs: impl, utest, mtest

## Filtrage par groupes

`req~filtre-par-groupes~2`
**Statut : approuvée**

Quand l'utilisateur filtre la liste par un ou plusieurs groupes, le système
DOIT n'afficher que les fiches de l'un de ces groupes (union, par défaut) ou
de tous ces groupes (intersection), au choix de l'utilisateur, sous-groupes
compris par défaut, et permettre de combiner ce filtre avec la recherche.

Rationale:
Révision 2 (2026-11-14) : l'opérateur est tranché par OQ-003.

Critères d'acceptation :

- Étant donné les groupes « Famille » et « Voisins » sélectionnés sans autre
  réglage, quand le filtre s'applique, alors les fiches de l'un ou l'autre
  groupe sont affichées.
- Étant donné la même sélection en intersection, quand le filtre s'applique,
  alors seules les fiches des deux groupes à la fois sont affichées.

Covers:

- feat~organisation-en-groupes~1

Needs: impl, utest

## Groupes synchronisés en catégories

`req~groupes-en-categories~1`
**Statut : approuvée**

Quand une fiche est écrite vers une source vCard, le système DOIT porter ses
groupes dans `CATEGORIES`, chaque groupe désigné par son chemin complet
(`Travail/Clients/Client X`), et reconstruire la hiérarchie à la lecture.

Critères d'acceptation :

- Étant donné une fiche du groupe « Client X » enfant de « Clients » enfant de
  « Travail », quand elle est écrite, alors `CATEGORIES` contient
  `Travail/Clients/Client X`.

Covers:

- feat~organisation-en-groupes~1

Needs: impl, utest

## Renommage ou déplacement en une seule opération

`req~renommage-groupe-operation-unique~1`
**Statut : approuvée**

Quand un groupe parent est renommé ou déplacé, le système DOIT propager le
changement aux fiches concernées comme une seule opération, sans créer de
décision de divergence par fiche.

Critères d'acceptation :

- Étant donné 40 fiches dans des sous-groupes de « Travail », quand
  « Travail » est renommé, alors aucune décision n'est créée et les 40 fiches
  portent le nouveau chemin à la synchronisation suivante.

Covers:

- feat~organisation-en-groupes~1

Needs: impl, utest

## Contacts d'un groupe

`req~membres-d-un-groupe~1`
**Statut : approuvée**

Quand l'utilisateur ouvre un groupe, le système DOIT montrer tous les contacts,
cochés s'ils en sont, et y mettre ou en retirer celui qu'il touche ; la liste
des groupes DOIT dire combien de contacts chacun réunit.

Rationale:
D-2027-01-25. Ranger fiche par fiche ne permettait pas de remplir un groupe, et
un écran vide ne disait pas qu'aucun groupe n'existe.

Critères d'acceptation :

- Étant donné un contact de deux groupes, quand il est décoché de l'un, alors
  il reste dans l'autre.
- Étant donné aucun groupe, alors l'écran le dit et propose des groupes
  courants, créés d'un toucher.

Covers:

- feat~organisation-en-groupes~1

Needs: impl, utest, mtest

## Groupes déduits des relations

`req~groupes-deduits-des-relations~1`
**Statut : approuvée**

Le système DOIT montrer, parmi les groupes, ceux que donnent les liens de
l'utilisateur (famille, amis, santé, travail, autres), sans qu'il ait à les
remplir, et ne pas proposer de les créer.

Rationale:
D-2027-01-27. Un lien « enfant » dit déjà que la personne est de la famille ; un
second classement à tenir à la main finirait par le contredire.

Critères d'acceptation :

- Étant donné un nouveau lien de famille avec sa propre fiche, alors la personne
  figure dans le groupe déduit « Famille ».
- Étant donné les groupes proposés, alors ni famille, ni amis, ni santé, ni
  travail n'y figurent.

Covers:

- feat~organisation-en-groupes~1

Needs: impl, utest, mtest

## Reprise des groupes d'un export

`req~reprise-des-groupes~1`
**Statut : approuvée**

Le système DOIT lire les groupes d'un export vCard choisi par l'utilisateur, et
ranger dans ceux qu'il coche les contacts reconnus, sans rien changer d'autre.

Rationale:
D-2027-01-28. Des applications de compte, dont celle de /e/, n'inscrivent pas
les groupes dans Android ; l'export du fournisseur, lui, les porte.

Critères d'acceptation :

- Étant donné un contact déjà rangé, quand un groupe est repris, alors il garde
  ses groupes précédents.
- Étant donné un contact de l'export sans fiche reconnue avec certitude, alors
  il n'est rangé nulle part et compte parmi les non reconnus.
- Étant donné les groupes tenus par Google (tous les contacts, favoris), alors
  ils ne sont pas proposés.

Covers:

- feat~organisation-en-groupes~1

Needs: impl, utest, mtest

## Groupes suivis chez un service

`req~groupes-suivis~1`
**Statut : approuvée**

Le système DOIT relire chaque jour les groupes du compte Google et du carnet
CardDAV que l'utilisateur a reliés à cette fin, et reporter sur les fiches
reconnues ce qui y a changé depuis la relecture précédente, sans rien y écrire.

Rationale:
D-2027-02-06, ADR-0029. Un export ne vaut que le jour où il est fait ; les groupes,
eux, continuent de changer chez le service.

Critères d'acceptation :

- Étant donné un contact ajouté à un groupe chez le service, puis retiré, quand
  chaque relecture a lieu, alors sa fiche entre dans le groupe, puis en sort.
- Étant donné un contact retiré d'un groupe dans l'application, ou un groupe
  supprimé ou renommé, quand le service est relu, alors ce changement demeure.
- Étant donné un contact absent de la relecture, ou une lecture interrompue, alors
  aucun groupe n'est retiré.
- Étant donné un service que l'utilisateur cesse de suivre, alors son accès est
  effacé et les fiches gardent leurs groupes.

Covers:

- feat~organisation-en-groupes~1

Needs: impl, utest, mtest
