# Exigences — domaine intégration Android

**Statut : ACTIVE** — domaine acté le 2026-11-14 (D-2026-11-12) à l'ouverture
du lot 3, rédigé depuis la spécification v0.1 (§ 3.2 et 3.3).

## Compte système dédié

`req~compte-systeme-dedie~1`

**Statut : approuvée**

Le système DOIT déclarer auprès d'Android un compte qui lui est propre et
synchroniser le référentiel avec Android sous ce compte.

Critères d'acceptation :

- Étant donné l'application installée et configurée, quand l'utilisateur
  consulte les comptes du téléphone, alors le compte d'OmniContacts y figure.

Covers:

- feat~integration-android~1

Needs: impl, mtest

## Un seul bloc dans les contacts du téléphone

`req~ecriture-sous-compte-unique~1`

**Statut : approuvée**

Le système DOIT écrire chaque fiche maître une seule fois dans les contacts
Android (`ContactsContract`), sous le seul compte de l'application, quel que
soit le nombre de sources auxquelles elle est liée.

Rationale:
Le téléphone, les SMS et les messageries ne doivent voir qu'un bloc (§ 3.2).

Critères d'acceptation :

- Étant donné une fiche liée à trois sources, quand Android est synchronisé,
  alors l'application Contacts du téléphone n'en montre qu'une, rattachée au
  compte d'OmniContacts.

Covers:

- feat~integration-android~1

Needs: impl, mtest

## Synchronisation directe avec les serveurs

`req~synchronisation-directe~1`

**Statut : approuvée**

Le système DOIT synchroniser chaque source directement avec son serveur, sans
passer par un autre synchroniseur du téléphone (DAVx5, synchronisation
/e/OS).

Rationale:
§ 3.3 : un compte resté synchronisé par DAVx5 ou /e/OS fait réapparaître les
contacts des sources en parallèle du bloc ; le retirer est une consigne de
déploiement, à documenter pour l'utilisateur.

Critères d'acceptation :

- Étant donné un téléphone sans DAVx5 ni compte /e/OS synchronisant les
  contacts, quand une source CardDAV est synchronisée, alors ses contacts
  apparaissent sous le seul compte d'OmniContacts.

Covers:

- feat~integration-android~1

Needs: impl, mtest

## Liste des contacts proche de l'application de Samsung

`req~presentation-des-contacts~1`

**Statut : approuvée**

Le système DOIT présenter les contacts selon la disposition de l'application
Contacts de Samsung (version 15.9.74) : titre repliable, blocs arrondis,
profil puis proches puis tous les contacts rangés par initiale, filtre par
groupe sur la liste, relations d'une fiche en grille de portraits, en clair
comme en sombre.

Rationale:
D-2026-12-03. La disposition et les proportions sont reprises, relevées sur
un téléphone ; ni les icônes ni les autres ressources de Samsung ne le sont.
Les portraits portent l'initiale tant que les photos (lot 6) manquent.

Critères d'acceptation :

- Étant donné des contacts dont le nom commence par une lettre accentuée,
  quand la liste s'affiche, alors chacun est rangé sous sa lettre sans
  accent, et les noms hors de l'alphabet viennent en dernier.
- Étant donné une fiche « moi » et des proches, quand la liste s'affiche,
  alors ils précèdent tous les contacts, chacun dans sa section.
- Étant donné des groupes, quand l'utilisateur en touche un sur la liste,
  alors elle ne montre plus que ses contacts, sous-groupes compris.
- Étant donné une fiche liée à d'autres, quand elle s'affiche, alors chaque
  personne liée y figure par son portrait, le lien et son nom, et la toucher
  ouvre sa fiche.

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Édition par blocs

`req~edition-par-blocs~1`

**Statut : approuvée**

Quand l'utilisateur modifie une fiche, le système DOIT présenter chaque valeur
sous son type, permettre de changer ce type, de retirer la valeur ou d'en
ajouter une, réunir groupes, dates et relations à la même saisie, et
enregistrer le tout en une seule opération.

Rationale:
D-2026-12-10. Disposition relevée sur l'application Contacts de Samsung. Une
fiche à moitié enregistrée partirait vers les sources.

Critères d'acceptation :

- Étant donné un numéro rangé « Perso. », quand l'utilisateur le passe à
  « Pro. » et enregistre, alors la fiche le porte sous ce type, et ses autres
  types sont gardés.
- Étant donné une adresse, quand l'utilisateur en change la ville, alors les
  autres parties restent inchangées.
- Étant donné une date ou une relation, quand l'utilisateur la touche, alors
  il peut en changer le type et la valeur, et elle garde sa place.
- Étant donné une date, quand l'utilisateur en choisit le jour, le mois et,
  s'il le veut, l'année, alors aucune date impossible ne peut être composée.
- Étant donné un champ ou un dialogue de saisie, quand le clavier est ouvert,
  alors les boutons du dialogue restent visibles ; quand l'utilisateur ajoute
  une valeur, alors la frappe va dans son champ.
- Étant donné une saisie ouverte, quand une synchronisation ajoute un numéro à
  la fiche avant l'enregistrement, alors ce numéro demeure.
- Étant donné un nom affiché formé du prénom et du nom, quand l'utilisateur
  change le nom de famille, alors le nom affiché suit ; un surnom demeure.
- Étant donné une saisie dont une date est invalide, quand l'utilisateur
  enregistre, alors rien n'est écrit et le motif s'affiche.

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Contact sans nom

`req~contact-sans-nom~1`

**Statut : approuvée**

Quand un contact n'a pas de nom, le système DOIT le présenter sous sa société,
sinon son adresse e-mail, sinon son numéro, sans jamais en faire un nom ; et
l'écran de modification DOIT toujours offrir le prénom et le nom de famille.

Rationale:
D-2027-01-29. Des sources inscrivent l'adresse comme nom, et Android la découpe
en prénom et nom : elle se lisait deux fois et gênait la saisie du vrai nom.

Critères d'acceptation :

- Étant donné une source qui donne pour nom l'adresse ou le numéro du contact,
  quand elle est lue, alors la fiche n'a pas de nom ; un nom détaillé véritable
  est gardé.
- Étant donné un contact qui n'a qu'une adresse, quand l'utilisateur le modifie,
  alors le prénom et le nom de famille sont vides et prêts à la saisie.
- Étant donné un surnom ou une société comme nom affiché, quand l'utilisateur
  modifie la fiche, alors ce nom se montre aussi.

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Saisie homogène

`req~saisie-homogene~1`

**Statut : approuvée**

Quand un écran permet de créer, de modifier ou de retirer quelque chose, le
système DOIT le présenter comme les autres : en plein écran et en blocs
arrondis, un crayon pour modifier, une poubelle rouge pour retirer, une liste
déroulante pour un choix parmi plusieurs.

Rationale:
D-2027-01-06. Des dialogues à boutons radio et à liens « Retirer » côtoyaient
des écrans en blocs ; ils se lisaient mal et juraient avec le reste.

Critères d'acceptation :

- Étant donné une fiche qui a des relations, quand l'utilisateur les gère,
  alors chacune porte son portrait, un crayon et une poubelle rouge.
- Étant donné la création d'une relation, quand l'utilisateur choisit le lien,
  alors les liens possibles, usuels compris, se déroulent sans doublon.
- Étant donné un retrait qui s'applique aussitôt, quand l'utilisateur touche
  la poubelle, alors une confirmation est demandée.
- Étant donné une saisie commencée, quand l'utilisateur quitte l'écran, alors
  l'abandon est confirmé.

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Origine montrée par une icône

`req~origines-en-icones~2`

**Statut : approuvée**

Quand il montre d'où vient une valeur, le système DOIT présenter l'icône du
service de toutes les sources qui la portent, et ne donner le nom complet de
chaque source qu'une fois.

Rationale:
D-2027-01-08, D-2027-01-09. Le nom d'un compte, répété sous chaque valeur,
noyait celle-ci ; et n'en montrer qu'un laissait croire que les autres comptes
n'avaient pas la valeur.

Critères d'acceptation :

- Étant donné une fiche venue de deux sources, quand l'utilisateur ouvre
  l'origine des valeurs, alors chaque source est nommée une fois avec son
  icône, et chaque valeur porte l'icône de la sienne et sa date.
- Étant donné une valeur présente dans deux sources, alors elle porte leurs
  deux icônes.
- Étant donné un nom affiché et un nom structuré qui se lisent de même, alors
  une seule ligne les montre.
- Étant donné deux comptes d'un même service, alors un numéro départage leurs
  icônes.
- Étant donné un lecteur d'écran, quand il lit une icône, alors il dit le nom
  de la source.

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Textes sans vide autour

`req~textes-sans-vide~1`

**Statut : approuvée**

Le système DOIT donner à chaque ligne de texte une hauteur proportionnée à sa
taille, sans que ce que l'on touche descende sous 48 points de haut.

Rationale:
D-2027-01-10. Une hauteur de ligne fixe laissait du vide au-dessus et
au-dessous des petits textes : l'écran montrait moins de contacts.

Critères d'acceptation :

- Étant donné la liste, une fiche ou un réglage, quand il s'affiche, alors les
  lignes se suivent sans vide superflu et rien n'est coupé.
- Étant donné la plus grande taille de texte du téléphone, alors aucun texte
  n'est tronqué ni superposé.

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Portraits en photo

`req~portrait-du-telephone~1`

**Statut : approuvée**

Tant que le téléphone a une photo pour un contact qu'il réunit à une fiche, le
système DOIT la montrer comme portrait de cette fiche, sans émettre aucune
requête réseau.

Rationale:
D-2026-12-09. Les cartes venues de Google ne portent qu'un lien vers la
photo : le suivre dirait à Google quels contacts sont regardés, et depuis où.
Android a déjà ces photos quand le compte Google y est synchronisé.

Critères d'acceptation :

- Étant donné un contact qui a une photo sous un autre compte du téléphone,
  quand la liste, la fiche ou une relation le montre, alors son portrait est
  cette photo.
- Étant donné un contact sans photo sur le téléphone, quand sa carte porte un
  lien vers une photo, alors le portrait est son initiale et le lien n'est
  pas suivi.

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Numéros faciles à lire

`req~numeros-lisibles~1`

**Statut : approuvée**

Quand un numéro de téléphone est affiché, le système DOIT en grouper les
chiffres selon l'usage de son pays, sans modifier la valeur enregistrée ni
celle qui est synchronisée.

Critères d'acceptation :

- Étant donné « +33639980000 », quand la fiche s'affiche, alors on lit
  « +33 6 39 98 00 00 ».
- Étant donné une adresse ou un pseudonyme qui contient des chiffres, quand
  il s'affiche, alors il reste tel quel.

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Forme des numéros au choix

`req~format-des-numeros~2`

**Statut : approuvée**

Quand un numéro est affiché, le système DOIT lui donner la forme choisie dans
les réglages : internationale (avec l'indicatif), locale (sans l'indicatif) ou
comme saisi, chacune avec ou sans espaces, et montrer le drapeau du pays devant
un indicatif si l'utilisateur le veut.

Rationale:
D-2027-01-11, D-2027-01-23. Selon le carnet, un numéro s'écrit « 06… » ou
« +33 6… » ; ce n'est qu'une affaire d'affichage. La valeur enregistrée ne
change pas.

Critères d'acceptation :

- Étant donné « 0639980000 » et « +33639980000 », quand la forme
  internationale est choisie, alors les deux se lisent « +33 6 39 98 00 00 » ;
  sous la forme locale, « 06 39 98 00 00 » ; comme saisis, chacun garde ou non
  son indicatif.
- Étant donné l'option des espaces éteinte, alors les chiffres se suivent sous
  les trois formes.
- Étant donné un numéro étranger, alors il garde son indicatif sous les deux
  premières formes, avec le drapeau de son pays.
- Étant donné un indicatif que plusieurs pays partagent, comme +1, alors aucun
  drapeau n'est montré.

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Consulter une fiche avant de la modifier

`req~consultation-avant-edition~1`

**Statut : approuvée**

Quand l'utilisateur ouvre une fiche, le système DOIT la présenter en
consultation, et n'en permettre la saisie que sur un écran distinct, où rien
n'est écrit avant l'enregistrement.

Rationale:
D-2026-12-03. Un champ laissé tel quel ne doit pas être réécrit : il
perdrait sa provenance.

Critères d'acceptation :

- Étant donné une fiche ouverte en saisie, quand l'utilisateur enregistre
  sans rien changer, alors aucun champ n'est écrit.
- Étant donné une saisie commencée, quand l'utilisateur l'abandonne, alors
  le système le lui fait confirmer et la fiche reste inchangée.
- Étant donné une fiche nouvelle, quand l'utilisateur abandonne sa saisie,
  alors aucune fiche n'est créée.

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Partager un contact

`req~partage-d-un-contact~1`

**Statut : approuvée**

Quand l'utilisateur partage une fiche, le système DOIT remettre à
l'application qu'il choisit une carte vCard ou un texte portant les
coordonnées de cette fiche, sans sa note, ses groupes ni ses
relations.

Rationale:
D-2026-12-14. Le destinataire a besoin des coordonnées ; la note, les groupes
et les relations disent ce que le propriétaire pense ou sait d'autres
personnes.

Critères d'acceptation :

- Étant donné une fiche avec un numéro, une note et un groupe, quand elle est
  partagée en vCard, alors la carte porte le numéro, et ni la note ni le
  groupe.
- Étant donné la même fiche, quand elle est partagée en texte, alors chaque
  coordonnée se lit sur une ligne, avec son type ; les dates restent à la
  carte.

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Raccourci sur l'écran d'accueil

`req~raccourci-d-accueil~1`

**Statut : approuvée**

Quand l'utilisateur ajoute une fiche à l'écran d'accueil, le système DOIT lui
laisser choisir ce que fera le raccourci : ouvrir la fiche, préparer un appel
ou préparer un message vers un de ses numéros.

Rationale:
D-2026-12-14. L'appel passe par le composeur : un toucher involontaire
n'appelle personne.

Critères d'acceptation :

- Étant donné une fiche à deux numéros, quand l'utilisateur ajoute un
  raccourci, alors chaque numéro se propose pour l'appel et pour le message.
- Étant donné un raccourci d'appel, quand l'utilisateur le touche, alors le
  composeur s'ouvre sur le numéro sans appeler.
- Étant donné deux raccourcis vers deux fiches, quand l'utilisateur les touche
  l'un après l'autre, alors chacun montre sa propre fiche, et une saisie en
  cours se retrouve au retour.

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Lire une adresse sans répétition

`req~adresse-sans-repetition~1`

**Statut : approuvée**

Quand une adresse est affichée, partagée, cherchée sur une carte, écrite dans
les contacts du téléphone ou modifiée, le système DOIT n'en donner que les sept
parties de la vCard, une seule fois chacune, le code postal devant la commune.

Rationale:
Signalé par l'utilisateur le 2026-12-29. Des exports ajoutent une huitième
partie, hors norme, qui répète l'adresse entière ; elle porte parfois seule la
commune. La valeur reçue n'est pas réécrite tant que l'utilisateur ne la
modifie pas.

Critères d'acceptation :

- Étant donné une adresse suivie de sa répétition, alors elle se lit une fois.
- Étant donné une adresse sans commune, quand la répétition porte la même rue
  et une commune, alors cette commune est montrée ; quand la rue diffère, rien
  n'est deviné.
- Étant donné deux adresses qui se lisent de même sous le même type, alors la
  fiche n'en montre qu'une.
- Étant donné une adresse suivie de sa répétition, quand l'utilisateur la
  modifie, alors la répétition est retirée ; quand il n'y touche pas, la valeur
  reste à la lettre.
- Étant donné une répétition qui porte peut-être seule la commune ou le code
  postal, quand l'utilisateur modifie l'adresse sans les saisir, alors la
  répétition est gardée.

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Voir une adresse sur une carte

`req~adresse-sur-une-carte~1`

**Statut : approuvée**

Quand l'utilisateur touche l'action « carte » ou « itinéraire » d'une adresse,
le système DOIT ouvrir une application de cartes du téléphone sur cette
adresse, ou sur l'itinéraire qui y mène.

Rationale:
D-2026-12-15. L'application est celle que l'utilisateur choisit ; OmniContacts
ne transmet l'adresse à aucun service de lui-même.

Critères d'acceptation :

- Étant donné une adresse avec rue, code postal, ville et complément, quand
  elle s'ouvre sur une carte, alors la recherche porte la rue, le code postal
  et la ville, sans le complément.
- Étant donné un téléphone sans application de guidage, quand l'itinéraire est
  demandé, alors la carte du lieu s'ouvre ; sans application de cartes, un
  message le dit.

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Ordre du prénom et du nom

`req~ordre-des-noms~1`

**Statut : approuvée**

Le système DOIT permettre de choisir l'ordre d'affichage des noms (« Prénom
Nom » ou « Nom Prénom ») et, indépendamment, de trier la liste par prénom ou
par nom.

Rationale:
D-2026-12-16. Le réglage ne vaut que pour les écrans de l'application : ni les
fiches, ni les carnets, ni les contacts publiés dans Android ne changent.

Critères d'acceptation :

- Étant donné l'affichage « Prénom Nom » et le tri par nom, quand la liste
  s'affiche, alors « Camille Exemple » se range sous la lettre E.
- Étant donné une source qui écrit « EXEMPLE Camille » et sépare le nom du
  prénom, quand l'affichage est « Prénom Nom », alors la fiche se lit
  « Camille EXEMPLE ».
- Étant donné un surnom, une raison sociale ou un nom dont la source ne sépare
  pas le prénom, quand l'ordre change, alors ce nom reste tel quel.

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Casse des noms

`req~casse-des-noms~1`
**Statut : approuvée**

Le système DOIT permettre de choisir la casse des noms affichés : comme saisis,
en noms propres, en majuscules ou en minuscules.

Rationale:
D-2027-01-21. Les carnets mêlent « Camille EXEMPLE » et « camille exemple » ;
une seule casse rend la liste plus lisible. Comme l'ordre, elle ne vaut que
pour les écrans de l'application.

Critères d'acceptation :

- Étant donné « MARIE-ange d'ARTAGNAN » et les noms propres, alors on lit
  « Marie-Ange d'Artagnan » ; « McDonald », qui mêle les casses, ne change pas.
- Étant donné un nom sans prénom et les noms propres, alors un sigle de quatre
  lettres au plus reste en majuscules.
- Étant donné une casse choisie, alors les fiches, les carnets et les contacts
  publiés dans Android gardent la leur, et le tri ne change pas.

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Applications ouvertes dans leur tâche

`req~applications-dans-leur-tache~1`
**Statut : approuvée**

Quand il ouvre une autre application, le système DOIT la lancer hors de sa
propre tâche.

Rationale:
Constat du 2026-12-30 : un message ouvert depuis une fiche restait dans la tâche
des contacts, et l'icône d'OmniContacts ramenait à ce message.

Critères d'acceptation :

- Étant donné un message, un appel, une carte ou une page ouverts depuis une
  fiche, alors l'icône de l'application ramène à la fiche.

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Version signée installable

`req~version-signee-installable~1`
**Statut : approuvée**

Le système DOIT se livrer en une version signée par une clé propre au projet, non
débogable, qui s'installe par-dessus la précédente en gardant les données ; la clé
et son mot de passe DOIVENT rester hors du dépôt.

Rationale:
D-2027-02-06, ADR-0031. Une version de débogage laisse lire la base par câble.

Critères d'acceptation :

- Étant donné aucune clé, quand une livraison est demandée, alors elle est refusée.
- Étant donné une clé existante, quand sa création est redemandée, alors elle est
  refusée et la clé n'est pas touchée.
- Étant donné la version de débogage installée, quand la version signée l'est à son
  tour, alors contacts et réglages demeurent.

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest

## Thème au choix

`req~theme-au-choix~1`
**Statut : approuvée**

Le système DOIT s'afficher en clair, en sombre ou comme le téléphone, au choix de
l'utilisateur ; comme le téléphone, au départ.

Rationale:
D-2026-12-20, D-2027-02-13. Le thème sombre a déjà un fond noir pur, et le texte suit la
taille choisie dans les réglages du téléphone : aucun réglage de plus.

Covers:

- feat~integration-android~1

Needs: impl, utest, mtest
