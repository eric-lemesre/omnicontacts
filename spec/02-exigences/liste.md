# Exigences — domaine liste

**Statut : ACTIVE** — domaine acté le 2026-12-29 (D-2026-12-24) au lot 8 :
retrouver une personne et agir pour elle sans ouvrir sa fiche.

## Appui long vers le réglage

`req~appui-long-regle~1`
**Statut : approuvée**

Quand l'utilisateur appuie longuement sur un élément qui a un réglage, le
système DOIT ouvrir ce réglage : catégorie de proches, groupe du filtre, moyen
de contact, titres « Joindre », « Relations », « Groupes » et « Dates » d'une
fiche, source dans l'origine des valeurs.

Rationale:
D-2027-01-15. Le réglage se cherche là où son effet se voit ; le menu reste
l'autre chemin, car un appui long ne se devine pas.

Critères d'acceptation :

- Étant donné la section « Famille », quand l'utilisateur appuie longuement sur
  son titre, alors « Affichage » s'ouvre et la section ne se replie pas.
- Étant donné un contact de la liste, alors l'appui long le choisit toujours.
- Étant donné un lecteur d'écran, alors le geste s'annonce « Régler ».

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Paramètres réunis

`req~parametres-reunis~1`
**Statut : approuvée**

Le menu de l'accueil DOIT se limiter aux gestes courants et à « Paramètres »,
qui réunit tous les réglages par thème et les trouve par leur nom, par celui de
leurs options ou par un synonyme, à chaque lettre.

Rationale:
D-2027-01-22. Treize entrées mêlaient gestes et réglages ; le menu suit celui
des contacts de Samsung.

Critères d'acceptation :

- Étant donné le menu de l'accueil, alors il propose choisir des contacts,
  mon code QR, groupes, dates à venir et qui recontacter, puis, séparés d'un
  trait, corbeille et paramètres.
- Étant donné « drap » cherché dans les paramètres, alors l'option du drapeau se
  montre sous « Affichage », et la toucher ouvre cet écran.

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Tri sur plusieurs champs

`req~tri-sur-plusieurs-champs~1`
**Statut : approuvée**

Le système DOIT permettre de trier la liste sur un ou plusieurs champs, écrits
entre virgules dans l'ordre voulu, parmi le prénom, le nom, le groupe, la
relation et la société.

Rationale:
D-2027-01-24. Le premier champ fait les sections de la liste, les suivants
départagent, et le nom complet en dernier.

Critères d'acceptation :

- Étant donné un tri par groupe puis par nom, alors chaque groupe fait une
  section repliable, rangée par nom ; un contact de deux groupes figure sous
  les deux, et ceux qui n'en ont aucun suivent par initiale.
- Étant donné un tri quelconque, alors l'index des lettres reste montré dès que
  des contacts se rangent par initiale.
- Étant donné un champ inconnu, alors il est signalé et le tri ne change pas.
- Étant donné un tri par relation, alors les sections suivent les catégories de
  liens, qui ne se répètent pas sous le profil.
- Étant donné un tri choisi avant cette version, alors il est gardé.
- Étant donné les personnes à rappeler, alors elles suivent le même ordre.

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Titre de l'accueil

`req~titre-de-l-accueil~1`
**Statut : approuvée**

Quand la liste des contacts est en haut, le système DOIT la titrer
« Omni-Contacts » ; dès que le titre se replie, il DOIT se lire « Contacts ».

Rationale:
D-2027-01-13. Le nom de l'application a sa place en grand ; replié, le mot le
plus court laisse la place aux actions.

Critères d'acceptation :

- Étant donné la liste en haut, alors on lit « Omni-Contacts » ; quand elle
  défile, alors on lit « Contacts ».

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Sections repliables

`req~sections-repliables~2`
**Statut : approuvée**

Quand l'utilisateur touche le titre de la section « Favoris » ou d'une catégorie
de proches, le système DOIT la replier ou la déplier, et la retrouver dans cet état à
chaque ouverture jusqu'au prochain geste.

Rationale:
D-2027-01-07. Une longue section de proches repousse la liste alphabétique ;
ses contacts restent tous à leur initiale.

Critères d'acceptation :

- Étant donné la section « Famille » dépliée, quand l'utilisateur touche son
  titre, alors ses contacts se cachent et le titre dit leur nombre.
- Étant donné une section repliée, quand l'application est fermée puis
  rouverte, alors la section est encore repliée.

Covers:

- feat~relations-entre-contacts~1

Needs: impl, utest, mtest

## Favoris

`req~favoris~1`
**Statut : approuvée**

Quand l'utilisateur ajoute une fiche à ses favoris, le système DOIT la
montrer dans une section « Favoris », en tête de la liste des contacts, jusqu'à
ce qu'il l'en retire.

Rationale:
D-2026-12-20, D-2026-12-24. Les « Proches » viennent des relations de la fiche
« moi » ; un favori se choisit, sans rien dire de la relation. Il reste au
référentiel : aucune source ne le reçoit.

Critères d'acceptation :

- Étant donné une fiche favorite, quand la liste s'affiche, alors la fiche
  figure sous « Favoris », avant les proches, et reste à son initiale.
- Étant donné une fiche favorite supprimée, quand elle est restaurée depuis la
  corbeille, alors elle est de nouveau favorite.
- Étant donné deux fiches réunies dont une favorite, alors la fiche réunie est
  favorite.

Covers:

- feat~agir-depuis-la-liste~1

Needs: impl, utest, mtest

## Recherche par chiffres

`req~recherche-par-chiffres~1`
**Statut : approuvée**

Quand l'utilisateur cherche au moins deux chiffres, le système DOIT trouver les contacts
dont un numéro commence par eux, et ceux dont le nom se compose ainsi sur les touches
d'un téléphone.

Rationale:
D-2026-12-20, D-2027-02-12. La recherche ne lisait que les noms : un numéro inconnu ne
se retrouvait pas.

Critères d'acceptation :

- Étant donné un numéro enregistré en +33, quand on cherche ses premiers chiffres
  en 06, alors il se trouve, et inversement.
- Étant donné quatre chiffres ou plus, alors ils se cherchent aussi au milieu et à la
  fin des numéros.
- Étant donné « 354 », alors « Élise » se trouve, par son prénom comme par son nom.

Covers:

- feat~agir-depuis-la-liste~1

Needs: impl, utest, mtest

## Archives

`req~archives~1`
**Statut : approuvée**

Quand l'utilisateur archive une fiche, le système DOIT la retirer de la liste, des
dates à venir, des rappels et des relances, sans la supprimer ni rien changer dans
ses sources, jusqu'à ce qu'il la remette.

Rationale:
D-2026-12-20, D-2027-02-09. On veut parfois ne plus voir un contact sans perdre ses
coordonnées, ni son nom quand il appelle.

Critères d'acceptation :

- Étant donné une fiche archivée, alors elle ne figure ni à son initiale, ni parmi
  les favoris ou les proches ; la recherche et « Archives » la trouvent.
- Étant donné une archive réunie à une fiche de la liste, alors la fiche réunie est
  dans la liste.
- Étant donné un export au format complet, alors l'archive le reste à l'import.

Covers:

- feat~agir-depuis-la-liste~1

Needs: impl, utest, mtest

## Balayer un contact

`req~balayage~1`
**Statut : approuvée**

Quand l'utilisateur balaie un contact de la liste, le système DOIT ouvrir
l'action qu'il a choisie pour ce sens : le composeur, un SMS, un e-mail, ou
rien.

Rationale:
D-2026-12-24. À l'origine, vers la droite on appelle et vers la gauche on
écrit, comme dans l'application de Samsung. L'appel passe par le composeur :
un geste raté n'appelle personne.

Critères d'acceptation :

- Étant donné un geste plus court que le tiers de la ligne, ou presque, quand
  il s'achève, alors la ligne revient en place et rien ne s'ouvre.
- Étant donné une personne à plusieurs numéros, quand elle est balayée, alors
  son moyen préféré l'emporte, sinon son premier numéro.
- Étant donné un lecteur d'écran, quand un contact est annoncé, alors les mêmes
  actions sont proposées sans geste.
- Étant donné un contact sans numéro, quand il est balayé pour l'appeler, alors
  un message le dit.

Covers:

- feat~agir-depuis-la-liste~1

Needs: impl, utest, mtest

## Écrire à plusieurs personnes

`req~ecrire-a-plusieurs~1`
**Statut : approuvée**

Quand l'utilisateur écrit à plusieurs contacts choisis dans la liste, le
système DOIT ouvrir l'application du téléphone avec leurs numéros pour un SMS,
ou leurs adresses en copie cachée pour un e-mail.

Rationale:
D-2026-12-24. Rien ne part de l'application : l'utilisateur relit et envoie.
Un groupe se choisit par le filtre de la liste, puis « Tous ». La copie cachée
évite de donner l'adresse de chacun à tous ; un SMS ne l'offre pas, d'où
l'avertissement.

Critères d'acceptation :

- Étant donné un groupe filtré, quand l'utilisateur touche « Tous », alors
  seuls les contacts montrés sont choisis, sans sa propre fiche.
- Étant donné deux personnes au même numéro, quand on leur écrit un SMS, alors
  le numéro ne figure qu'une fois.
- Étant donné une personne sans numéro ni adresse, quand on écrit, alors son
  nom est dit avant d'ouvrir l'application.
- Étant donné un SMS à plusieurs, alors l'utilisateur est prévenu que chacun
  peut voir les numéros des autres.

Covers:

- feat~agir-depuis-la-liste~1

Needs: impl, utest, mtest

## Choisir les champs partagés

`req~choix-des-champs-partages~1`
**Statut : approuvée**

Quand l'utilisateur partage une fiche, le système DOIT lui laisser retirer
chaque coordonnée et chaque date de ce qui part, le nom restant toujours.

Rationale:
D-2026-12-24. On donne un numéro professionnel sans donner l'adresse du
domicile. Tout est coché au départ, comme avant ce choix ; la note, les
groupes et les relations ne se proposent pas (`req~partage-d-un-contact~1`).

Critères d'acceptation :

- Étant donné une fiche à deux numéros, quand l'un est décoché, alors la carte
  ne porte que l'autre, et la fiche garde les deux.
- Étant donné une valeur arrivée par synchronisation pendant le choix, alors elle
  ne part pas sans avoir été montrée.
- Étant donné un partage en texte, alors les dates ne sont pas proposées.

Covers:

- feat~agir-depuis-la-liste~1

Needs: impl, utest, mtest

## Code QR d'un contact

`req~code-qr-d-un-contact~1`
**Statut : approuvée**

Quand l'utilisateur partage une fiche par code QR, le système DOIT afficher un
code qui porte la carte vCard des seuls champs retenus, sans passer par un
réseau ni par une autre application.

Rationale:
D-2026-12-29. Deux personnes côte à côte s'échangent un contact sans se donner
de numéro au préalable ni installer la même application.

Critères d'acceptation :

- Étant donné une fiche sans nom structuré, quand sa carte est partagée, alors
  le nom affiché y tient lieu de prénom, et le contact n'arrive pas sans nom.
- Étant donné plus d'informations qu'un code n'en porte, alors le système le dit
  et invite à en décocher.
- Étant donné le thème sombre, alors le code reste noir sur blanc.

Covers:

- feat~agir-depuis-la-liste~1

Needs: impl, utest, mtest

## Sonnerie d'un contact

`req~sonnerie-d-un-contact~1`
**Statut : approuvée**

Le système DOIT permettre de choisir, depuis une fiche, la sonnerie que le
téléphone joue quand cette personne appelle : une sonnerie du téléphone, le
silence, ou celle d'origine.

Rationale:
D-2026-12-31. Android garde ce choix avec le contact et le joue de lui-même. Il
n'offre pas de réglage de la vibration par contact aux applications. Limites
admises : la sonnerie vaut pour toutes les fiches qu'Android réunit en un
contact ; il l'oublie quand il en réunit de nouvelles (constaté sur Android 16) ;
elle se perd avec la fiche supprimée, même restaurée, et avec l'application.

Critères d'acceptation :

- Étant donné une sonnerie choisie, quand la fiche est modifiée puis
  synchronisée, alors le choix demeure.
- Étant donné le silence choisi, alors il ne se confond pas avec la sonnerie
  d'origine.

Covers:

- feat~agir-depuis-la-liste~1

Needs: impl, utest, mtest

## Appels au répondeur

`req~appels-au-repondeur~1`
**Statut : approuvée**

Le système DOIT permettre d'envoyer au répondeur, sans que le téléphone sonne, les
appels d'une personne, depuis sa fiche, le dire sur la fiche, et revenir en arrière.

Rationale:
D-2027-02-16. Android garde ce choix avec le contact et l'applique de lui-même ; il a
les mêmes limites que la sonnerie (`req~sonnerie-d-un-contact~1`).

Critères d'acceptation :

- Étant donné ce choix fait, alors la fiche porte « Appels au répondeur » et le menu
  propose de laisser sonner.
- Étant donné une fiche absente des contacts du téléphone, alors un message le dit et
  rien ne change.

Covers:

- feat~agir-depuis-la-liste~1

Needs: impl, utest, mtest

## Notes datées

`req~notes-datees~1`
**Statut : approuvée**

Le système DOIT permettre de garder sur une fiche des notes datées, les montrer de la
plus récente à la plus ancienne, et ne les envoyer à aucun compte.

Rationale:
D-2027-02-17. Elles parlent souvent d'autres personnes : elles restent dans
l'application, ses sauvegardes chiffrées et l'export complet que l'utilisateur demande.

Critères d'acceptation :

- Étant donné trois notes, alors la plus récente vient d'abord ; une note vidée disparaît.
- Étant donné une fiche partagée, imprimée en code QR ou envoyée à un compte, alors ses
  notes datées n'y sont pas.
- Étant donné deux fiches réunies, ou une fiche revenue de la corbeille, alors les notes
  sont toutes là.

Covers:

- feat~agir-depuis-la-liste~1

Needs: impl, utest, mtest
