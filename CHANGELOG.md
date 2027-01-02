# Journal des changements

Format : [Keep a Changelog](https://keepachangelog.com/fr/1.1.0/) —
versionnement : [SemVer](https://semver.org/lang/fr/).

## [Non publié]

## [0.37.0] - 2027-01-01

### Ajouté

- Les modifications des trente derniers jours se voient et s'annulent, contact par
  contact ou toutes ensemble (`req~modifications-recentes~1`,
  `req~annuler-une-modification~1`).
- Les appels d'un contact s'envoient au répondeur (`req~appels-au-repondeur~1`).
- Une fiche porte des notes datées, qu'aucun compte ne reçoit (`req~notes-datees~1`).

### Corrigé

- Relier une personne : la recherche montre tous les contacts trouvés, les débuts de
  mot en tête ; elle s'arrêtait aux huit premiers sans le dire (`req~relier-une-relation~1`).
- La fête du prénom n'est plus proposée quand la fiche la porte déjà sous un autre
  libellé, comme « Fête » (`req~fete-du-prenom-proposee~1`).

## [0.36.1] - 2026-12-31

### Sécurité

- L'application verrouillée demande de nouveau la vérification quand on l'a fermée par
  « Retour » ; elle se rouvrait sans rien demander (`req~verrouillage~1`).

## [0.36.0] - 2026-12-31

### Ajouté

- « Sources » signale les contacts qu'un compte n'a jamais envoyés à son serveur,
  et dit ce qui gère chaque compte (`req~contacts-jamais-envoyes~1`).
- Un contact s'archive : il quitte la liste et les rappels sans être supprimé
  (`req~archives~1`).
- Une personne se note décédée : sa fiche reste, ses dates ne se rappellent plus
  (`req~personne-decedee~1`).
- « À venir » donne les statistiques des anniversaires : mois, jour, âge et signe
  (`req~statistiques-des-anniversaires~1`).
- L'application se verrouille par l'empreinte, le visage ou le code du téléphone, et
  peut refuser les captures d'écran ; les deux sont éteints au départ
  (`req~verrouillage~1`, `req~captures-interdites~1`).
- La recherche trouve un numéro, même incomplet, et un nom composé en chiffres
  (`req~recherche-par-chiffres~1`).
- Plusieurs contacts se copient d'un coup dans un compte, depuis la liste ou depuis un
  compte qui n'envoie rien (`req~copie-en-masse~1`).
- Le thème se choisit : clair, sombre ou comme le téléphone (`req~theme-au-choix~1`).

## [0.35.1] - 2026-12-31

### Corrigé

- Un contact qui n'a qu'un numéro s'exporte sous ce numéro, et ne revient plus
  avec un nom blanc (`req~contact-sans-nom~1`).
- Une source importée d'un fichier le dit clairement dans « Sources »
  (`req~import-d-un-fichier-vcard~1`).

## [0.35.0] - 2026-12-30

### Ajouté

- Vos modifications peuvent partir vers les comptes Google, Murena et autres du
  téléphone : éteint à l'origine, compte par compte, avec un aperçu avant de
  l'étendre à tous les contacts (`req~ecriture-vers-les-comptes~1`).
- Les origines d'un contact règlent ce que chaque compte reçoit de lui, l'y
  ajoutent ou l'en retirent (`req~partage-par-contact~1`).
- Les groupes de Google et d'un carnet comme celui de Murena se suivent chaque
  jour, en lecture seule, sans défaire vos propres rangements
  (`req~groupes-suivis~1`).
- Tous les contacts s'exportent dans un fichier vCard, sans perte ou au format le
  plus répandu (`req~export-vcard-complet~1`), et un fichier vCard s'importe après
  aperçu, même ancien (`req~import-d-un-fichier-vcard~1`).
- L'application se livre en version signée, qui remplace celle du téléphone en
  gardant ses données (`req~version-signee-installable~1`).
- Une clé de chiffrement expirée se signale, sur sa page et sur le portrait
  (`req~cles-expirees~1`).
- Les clés publiques suivent la fiche dans les carnets CardDAV qui la reçoivent en
  entier, et se lisent dans les autres (`req~cles-dans-les-comptes~1`).

### Modifié

- La connexion directe à Google revient par une adresse locale, et demande un
  client « Application de bureau » avec son code secret : Google n'accepte plus
  l'ancien retour sur Android (`req~source-google~1`).
- L'assistant de compte cherche aussi sur le web, ouvre l'application et prépare
  un message pour demander son compte à la personne ; il sert maintenant pour
  Signal, Telegram et Matrix (`req~assistant-de-compte~2`).
- LinkedIn et Facebook s'ouvrent au choix dans le navigateur, pour y prendre une
  photo (`req~liens-vers-les-services-de-photos~2`).

### Corrigé

- Une adresse postale que deux comptes rangent autrement n'est plus gardée deux
  fois sur la fiche (`req~adresse-unique-par-fiche~1`).
- Les chiffres d'un nom de compte Signal ne sont plus pris pour un numéro
  (`req~assistant-de-compte~2`).
- L'icône de l'application ramène aux contacts, même après l'ouverture d'un
  message ou d'une page (`req~applications-dans-leur-tache~1`).

## [0.34.0] - 2026-12-30

### Ajouté

- Un appui long ouvre le réglage de ce qu'on touche : catégorie de proches,
  groupe, moyen de contact, titres d'une fiche, source
  (`req~appui-long-regle~1`).
- Les anniversaires rappelés se choisissent par favoris, catégorie de lien ou
  groupe, puis personne par personne, dans une liste qui se filtre et se
  cherche (`req~personnes-rappelees-au-choix~1`).
- Un petit gâteau marque le portrait des personnes rappelées, si ce n'est pas
  tout le monde (`req~gateau-des-rappeles~1`).
- Les noms s'affichent comme saisis, en noms propres, en majuscules ou en
  minuscules, au choix dans « Affichage » (`req~casse-des-noms~1`).
- Dans une fiche, les relations se rangent par catégorie, dépliée, repliée ou
  masquée au choix (`req~relations-de-la-fiche-au-choix~1`).
- Un assistant pas à pas pour Immich, Google Photos et LinkedIn ; les profils des
  relations LinkedIn se reprennent de leur fichier (`req~assistants-de-services~1`,
  `req~relations-de-linkedin~1`).
- Les visages nommés d'une photothèque Immich se proposent aux contacts sans
  photo (`req~visages-d-immich~1`).
- Les clés publiques OpenPGP des contacts se collent, s'ouvrent ou se cherchent,
  et une clé marque leur portrait (`req~cles-publiques-openpgp~1`,
  `req~recherche-de-cles~1`, `req~icone-de-cle~1`).
- Un assistant aide à trouver le compte d'un contact : recherche, collage,
  vérification, partage du profil (`req~assistant-de-compte~1`).
- Les photos manquantes s'ajoutent en série : ouvrir le profil, partager
  l'image, cadrer, suivant (`req~photos-manquantes-en-serie~1`).
- Une fiche garde les comptes du contact sur Discord, LinkedIn, Facebook,
  Instagram et d'autres réseaux (`req~identifiants-de-plateformes~1`).
- Depuis les photos d'un contact, LinkedIn, Facebook, Google Photos, Immich et
  Synology Photos s'ouvrent d'un toucher (`req~liens-vers-les-services-de-photos~1`).
- Les groupes se reprennent d'un export vCard, de Google par exemple
  (`req~reprise-des-groupes~1`).
- Les groupes famille, amis, santé et travail se déduisent des relations
  (`req~groupes-deduits-des-relations~1`).
- Un groupe s'ouvre sur ses contacts, à cocher ou décocher ; des groupes
  courants se créent d'un toucher (`req~membres-d-un-groupe~1`).
- « Mon code QR », dans le menu de l'accueil, montre sa propre carte
  (`req~code-qr-d-un-contact~1`).
- La liste se trie sur plusieurs champs, écrits entre virgules dans l'ordre
  voulu : prénom, nom, groupe, relation, société (`req~tri-sur-plusieurs-champs~1`).

### Modifié

- « Décisions » s'appelle maintenant « Doublons / fusions »
  (`req~boite-de-decisions~1`).
- Un numéro s'affiche international, local ou comme saisi, avec ou sans espaces
  (`req~format-des-numeros~2`).
- Le menu de l'accueil se limite aux gestes courants ; « Paramètres » réunit
  tous les réglages et permet de les chercher (`req~parametres-reunis~1`).
- Votre propre anniversaire n'est plus jamais rappelé, même si votre fiche
  avait été ajoutée (`req~rappels-d-anniversaire~2`).

### Corrigé

- L'adresse ou le numéro d'un contact sans nom n'est plus pris pour son nom, et
  la modification montre d'emblée prénom et nom, l'autre nom à afficher venant
  en dernier (`req~contact-sans-nom~1`).
- Un numéro court (15, 112, 3949) se compose tel quel, sans « + », et un poste
  ne se colle plus au numéro (`req~numero-compose~1`).

## [0.33.0] - 2026-12-30

### Ajouté

- Les numéros s'affichent tous sous la même forme, « +33 6… » avec le drapeau
  du pays ou « 06… », au choix dans « Affichage » (`req~format-des-numeros~1`).
- Les liens se choisissent par catégorie, avec trente spécialités de santé
  (`req~categories-de-liens~1`) ; l'accueil montre une section par catégorie,
  au choix dans « Affichage » (`req~section-proches~2`).
- Le choix des groupes d'un contact propose des groupes courants et en ajoute
  plusieurs à la suite (`req~groupes-proposes~1`).

### Modifié

- L'accueil se titre « Omni-Contacts » en grand, « Contacts » une fois replié
  (`req~titre-de-l-accueil~1`).
- Les textes se suivent sans vide autour : la liste et les fiches en montrent
  davantage (`req~textes-sans-vide~1`).

### Corrigé

- L'origine des valeurs ne citait qu'une source par valeur ; elle montre
  toutes celles qui la portent, et le nom une seule fois
  (`req~origines-en-icones~2`).

## [0.32.0] - 2026-12-30

### Ajouté

- Les liens usuels (neveu, nièce, beau-frère, cousin…) se proposent d'emblée
  (`req~liens-types~1`).
- Les sections « Favoris » et « Proches » se replient d'un toucher et restent
  dans cet état (`req~sections-repliables~1`).

### Modifié

- L'origine des valeurs se lit en plein écran, à l'icône de chaque service ;
  sources et décisions portent les mêmes icônes (`req~origines-en-icones~1`).
- Les relations se gèrent en plein écran : portrait, crayon, poubelle rouge,
  et liste déroulante des liens (`req~saisie-homogene~1`).
- Messageries, dates, groupes, filtre, sources, réglages, retrait d'une source
  et décisions prennent le même aspect ; une date se modifie sans être retirée
  puis ressaisie, et un retrait demande confirmation (`req~saisie-homogene~1`).
- Un lien entre deux personnes ne s'enregistre qu'une fois ; chaque fiche le
  lit sous son libellé (`req~reciproques-automatiques~2`).

### Corrigé

- Une décision s'ouvrait sur un titre géant qui cachait les choix
  (`req~saisie-homogene~1`).
- Un même lien écrit de deux façons par deux comptes ne paraît plus deux fois
  (`req~reciproques-automatiques~2`).

## [0.31.0] - 2026-12-30

### Ajouté

- Les contacts des comptes du téléphone (Murena, Google, DAVx⁵…) arrivent
  d'eux-mêmes à l'ouverture, avec leurs relations et leurs dates, sans
  identifiant ni mot de passe ; ces comptes ne sont jamais modifiés
  (`req~comptes-du-telephone~1`).

### Corrigé

- Deux contacts identiques sans numéro ni e-mail se réunissent sans demander
  (`req~detection-doublons~1`).
- Retirer un compte de plus de 500 contacts les retire aussi de l'annuaire du
  téléphone, où ils restaient affichés (`req~ecriture-sous-compte-unique~1`).

## [0.30.2] - 2026-12-29

### Corrigé

- Une adresse importée de Google se montrait deux fois, parfois sans commune ;
  elle se lit une fois, avec la commune quand elle est connue
  (`req~adresse-sans-repetition~1`).

## [0.30.1] - 2026-12-29

### Modifié

- Le dépôt et le code portent le nom OmniContacts (D-2027-01-01).
- Sous l'icône, l'application se nomme « Contacts », « OmniContacts » y étant
  coupé (D-2027-01-02).

### Corrigé

- Quelques écrans disaient encore « unicontacts » : retour de Google, choix
  d'une décision, retrait d'une source et du stockage local.

## [0.30.0] - 2026-12-29

### Ajouté

- Sur la fiche, une formule pour le croisement du signe astrologique et du signe
  chinois (`req~croisement-des-signes~1`).

## [0.29.0] - 2026-12-29

### Ajouté

- Sonnerie propre à un contact, depuis le menu « Plus » de sa fiche
  (`req~sonnerie-d-un-contact~1`).

## [0.28.0] - 2026-12-29

### Ajouté

- Recherche de photos en ligne auprès de Gravatar, Libravatar, Mastodon, Bluesky,
  GitHub et GitLab, chacun à activer ; elle se lance à la main, pour une personne,
  un groupe ou tous, et rien n'est retenu sans revue
  (`req~fournisseurs-desactives-par-defaut~1`, `req~recuperation-a-la-demande~1`,
  `req~lancement-recuperation~1`, `req~revue-des-photos-recuperees~1`).

## [0.27.0] - 2026-12-29

### Ajouté

- Partage d'un contact par code QR, à scanner avec un autre téléphone ; les
  informations se choisissent avant (`req~code-qr-d-un-contact~1`).

### Corrigé

- Un contact sans nom détaillé, partagé, n'arrive plus sans nom chez les
  applications qui ne lisent que ce champ (`req~partage-d-un-contact~1`).

## [0.26.0] - 2026-12-29

### Ajouté

- Photo d'un contact choisie dans la galerie, prise sur le moment ou partagée
  depuis une autre application, puis cadrée ; les précédentes restent proposées
  (`req~photo-manuelle~2`, `req~photos-candidates~1`).
- La photo retenue part vers les contacts du téléphone et les carnets en
  écriture (`req~photo-poussee-redimensionnee~1`).

## [0.25.0] - 2026-12-29

### Ajouté

- Deux widgets d'écran d'accueil : « Proches et favoris » et « Dates à venir » ;
  toucher une personne ouvre sa fiche (`req~widgets~1`).

## [0.24.0] - 2026-12-29

### Ajouté

- « Qui recontacter ? » : un rythme par personne, le dernier échange noté à la
  main ou à l'usage d'une action, un report ; le journal d'appels n'est jamais
  lu (`req~qui-recontacter~1`).

## [0.23.0] - 2026-12-29

### Ajouté

- Signe astrologique et signe chinois des dates de naissance, sur la fiche et
  dans « Dates à venir », masquables (`req~signes-de-naissance~1`).

## [0.22.0] - 2026-12-29

### Ajouté

- « Dates à venir » : portrait, jour de la semaine et âge ; tri par date, âge ou
  nom, recherche, et masquage des personnes enlevées des rappels
  (`req~a-venir-triee-et-cherchee~1`).

## [0.21.0] - 2026-12-29

### Ajouté

- Rappels d'anniversaire (« Plus d'options », « Rappels d'anniversaire ») : une
  notification par jour à l'heure choisie, pour les proches et favoris, tout le
  monde ou les personnes ajoutées ; à l'avance si on le demande
  (`req~rappels-d-anniversaire~1`). Sur chaque fiche, « Rappel » ajoute ou
  enlève la personne (`req~exception-de-rappel~1`).

### Corrigé

- « Dates à venir » suivait l'heure universelle : entre minuit et une ou deux
  heures, tout y était en retard d'un jour (`req~vue-a-venir~1`).

## [0.20.0] - 2026-12-29

### Ajouté

- Au partage d'un contact, choix des coordonnées et des dates qui partent
  (`req~choix-des-champs-partages~1`).

## [0.19.0] - 2026-12-29

### Ajouté

- Choisir plusieurs contacts (appui long, ou « Choisir des contacts ») pour
  leur écrire un SMS, ou un e-mail en copie cachée ; avec le filtre, à tout un
  groupe (`req~ecrire-a-plusieurs~1`).

## [0.18.0] - 2026-12-29

### Ajouté

- Balayer un contact de la liste : vers la droite pour l'appeler, vers la
  gauche pour lui écrire ; gestes réglables, et proposés aux lecteurs d'écran
  (`req~balayage~1`).

## [0.17.0] - 2026-12-29

### Ajouté

- Favoris (fiche, « Plus », « Ajouter aux favoris ») : les personnes choisies
  figurent dans une section « Favoris » en haut de la liste
  (`req~favoris~1`).

## [0.16.0] - 2026-12-29

### Modifié

- **Rupture** : l'application prend l'identifiant `fr.lemesre.omnicontacts` et
  son compte Android le nom « OmniContacts » (ADR-0020, D-2026-12-23). Android
  y voit une nouvelle application : sauvegarder dans l'ancienne, restaurer
  dans la nouvelle, y activer la sauvegarde, ressaisir les mots de passe des
  carnets, puis désinstaller l'ancienne. Un client Google est à recréer pour
  le nouvel identifiant.

## [0.15.0] - 2026-12-29

### Ajouté

- Corbeille (« Plus d'options », « Corbeille ») : un contact supprimé y reste
  trente jours et se restaure avec ses groupes, ses relations et ses
  préférences, même quand la suppression est déjà partie vers une source
  (`req~corbeille-de-trente-jours~1`, `req~restauration-d-une-fiche~1`).

### Modifié

- Une sauvegarde reconnaît le téléphone, et non l'installation, d'où elle
  vient : les fiches de la SIM gardent leur lien après une réinstallation. Une
  sauvegarde de la 0.14 est traitée comme venue d'ailleurs
  (`req~restauration-sur-un-autre-appareil~1`).

## [0.14.0] - 2026-12-29

### Ajouté

- Sauvegarde (« Plus d'options », « Sauvegarde ») : contacts, relations,
  groupes et réglages dans un fichier chiffré par un mot de passe, dans le
  dossier choisi, chaque semaine par défaut ; restauration après aperçu, et
  annulation possible (`req~sauvegarde-chiffree~1`,
  `req~sauvegarde-automatique~1`, `req~restauration-complete~1`, ADR-0019).
- Une sauvegarde restaurée sur un autre téléphone garde les fiches venues de
  la SIM sans les confondre avec la SIM présente
  (`req~restauration-sur-un-autre-appareil~1`).
- Une source dont le mot de passe manque le signale à la synchronisation.

## [0.13.0] - 2026-12-29

### Modifié

- L'application s'affiche sous le nom « OmniContacts » (OQ-007, D-2026-12-19)
  et reçoit son icône : un répertoire à trois intercalaires, avec une version
  monochrome pour les icônes à thème. L'identifiant de l'application ne change
  pas encore : la mise à jour garde les données.

## [0.12.2] - 2026-12-29

### Corrigé

- Suites de la revue des PR 23 à 27 (`docs/revues/`) : deux postes d'un même
  numéro restent distincts et les types d'un doublon se réunissent
  (D-2026-12-18) ; une relation ne se montre plus deux fois ni ne disparaît de
  l'autre fiche quand un second lien la justifie ; « Moyens préférés » ne fige
  plus la liste empruntée et confirme l'abandon ; un raccourci se nomme par son
  action et se désactive avec sa fiche ; le choix d'une date défile en paysage.

## [0.12.1] - 2026-12-29

### Corrigé

- Le clavier ne couvre plus les boutons des dialogues de saisie, une valeur
  ajoutée prend aussitôt la frappe, et la suppression nomme la fiche.

## [0.12.0] - 2026-12-29

### Ajouté

- Toute relation se montre des deux côtés, avec le type inverse, même quand le
  carnet ne l'écrit que d'un seul (D-2026-12-17).

## [0.11.0] - 2026-12-29

### Ajouté

- Un numéro ou une adresse électronique ne figure qu'une fois par fiche, et
  l'ordre des noms se règle séparément pour l'affichage et le tri
  (D-2026-12-16).

## [0.10.0] - 2026-12-29

### Ajouté

- Adresse d'une fiche ouverte sur une carte ou en itinéraire, dans l'application
  de cartes du téléphone (D-2026-12-15).
- Partage d'un contact en vCard ou en texte, sans note, groupes ni relations, et
  raccourci d'un contact sur l'écran d'accueil (D-2026-12-14).

### Corrigé

- « Moyens préférés » devient un écran bâti comme « Modifier » : une liste pour
  le travail, une pour le privé, avec icônes et types.

## [0.9.0] - 2026-12-29

### Ajouté

- Écran de modification par blocs : type de chaque valeur, « − » et « Ajouter »,
  adresse en parties, groupes, dates et relations, le tout enregistré d'un
  coup ; le type d'une valeur se synchronise (D-2026-12-10).
- Dates et relations modifiables sur place ; types personnalisés des numéros,
  e-mails et adresses, synchronisés (D-2026-12-11).

### Corrigé

- Une date se choisit par des roulettes (jour, mois, année facultative) au lieu
  de se taper, et son type se change au-dessus d'elle (D-2026-12-13).
- Suites de la revue de la PR 16 (`docs/revues/`) : le mot de passe ne part
  plus vers un carnet annoncé sur un autre domaine ; un type du serveur n'est
  plus effacé par une valeur sans type ; une saisie n'écrase plus ce qu'une
  synchronisation a apporté entre-temps ; le nom affiché suit le nom détaillé ;
  une relation déliée reste sur sa source ; une SIM illisible sur deux
  n'efface plus ses contacts.

## [0.8.0] - 2026-12-29

### Ajouté

- Portraits en photo : celle que le téléphone a déjà pour le contact, sans
  requête réseau (D-2026-12-09).
- Numéros de téléphone affichés par groupes, « +33 6 39 98 00 00 » ; la valeur
  enregistrée ne change pas.
- Messageries détectées (WhatsApp, Signal, Telegram) : leur icône figure à
  côté du numéro et ouvre la conversation, sans confirmation (D-2026-12-08).

## [0.7.0] - 2026-12-29

### Ajouté

- Relations vers une personne sans fiche : la fiche les montre, avec le nom
  que donne la source et un portrait neutre (D-2026-12-06). Les codes de
  Google, tel `DOMESTIC_PARTNER`, s'affichent en français.
- Relier à une fiche une relation qui n'en a pas : la toucher propose les noms
  ressemblants (D-2026-12-07).

## [0.6.0] - 2026-12-29

### Ajouté

- Ajout d'un carnet CardDAV par son fournisseur, choisi dans une liste, ou
  par l'adresse de son serveur : l'identifiant et le mot de passe suffisent,
  le carnet se trouve seul (D-2026-12-05). Les gestionnaires de mots de passe
  remplissent ces deux champs et eux seuls.
- Ajout d'un carnet CardDAV en lecture seule, case cochée d'avance : le
  premier tour ne peut rien modifier sur le serveur (D-2026-12-04).

### Corrigé

- Écran de saisie : rouvert, il est vide, et ne montre plus la saisie
  précédente, enregistrée ou abandonnée.

## [0.5.0] - 2026-12-29

### Modifié

- Interface proche de l'application Contacts de Samsung (D-2026-12-03) :
  titre repliable, blocs arrondis, thème clair et sombre, contacts rangés par
  initiale avec index, filtre par groupe sur la liste, recherche à part,
  relations en grille de portraits. Une fiche se consulte d'abord ; la saisie
  a son écran, et une fiche nouvelle abandonnée n'est plus créée.

### Corrigé

- Premier lancement : ouverte aussitôt installée, avant que le téléphone ait
  enregistré son type de compte, l'application ne s'arrête plus ; elle
  redemande le compte jusqu'à l'obtenir.
- Nom comportant un point ou une virgule : l'application Contacts le montre
  tel quel, sans l'espace qu'Android y ajoutait.

## [0.4.0] - 2026-12-29

### Modifié

- Sources CardDAV et Google : direction, suppressions, conflits et autorité,
  générale ou par champ, se règlent depuis l'écran des sources ; une seconde
  source de référence au même niveau est refusée, en nommant la première.
- Retrait d'une source (OQ-008, D-2026-12-02) : un sort commun aux contacts
  venus d'elle seule (garder, retirer, affecter à un autre carnet), des
  exceptions contact par contact, un récapitulatif à confirmer. Le serveur
  de la source retirée n'est pas modifié ; un contact affecté emporte sa
  photo et ses propriétés non interprétées.

### Corrigé

- Nom d'un contact modifié dans unicontacts : le téléphone montre le nom
  affiché, au lieu de l'ancien recomposé du nom structuré.
- Écrans : la liste, les décisions et les sources se rechargent à la fin de
  chaque synchronisation ; l'échec d'une source s'efface quand elle se
  synchronise de nouveau.
- Écrans : une seule barre de titre, celle de l'application.
- Sources CardDAV : l'identifiant et le mot de passe se ressaisissent depuis
  l'écran des sources, sans recréer la source ; un refus du serveur (401) le
  demande en clair. Son carnet ne se change pas : retirer la source, puis
  ajouter l'autre.
- Divergence en attente : écrire un autre champ de la même fiche ne recouvre
  plus, sur la source, la valeur que l'utilisateur doit encore départager.
- Préférences de canaux : lignes assez hautes pour ne plus toucher la
  voisine.

## [0.3.0] - 2026-12-29

### Corrigé

- Carte SIM (ADR-0018) : lue par le fournisseur historique quand
  `SimPhonebookContract` refuse son annuaire, comme sur le Fairphone 6 sous
  /e/OS, où elle restait vide.
- Compte d'unicontacts : supprimé dans les réglages, il est recréé dès la
  réouverture de l'application, et non plus seulement au redémarrage de
  son processus.

### Retiré

- Report des dates dans l'agenda du téléphone (D-2026-12-01, addendum
  d'OQ-004) : un événement annuel par date de fiche noyait les rendez-vous,
  687 anniversaires sur le Fairphone. `req~dates-dans-l-agenda~1` et sa
  procédure manuelle sont dépréciées ; le code `agenda/`, la section « Agenda
  des dates » de l'écran des sources et les permissions `READ_CALENDAR` /
  `WRITE_CALENDAR` sont retirés. La vue « À venir » demeure.

## [0.2.0] - 2026-12-29

### Ajouté

- Fichiers repris d'alm-forge déclarés dans `tools/gabarit.txt` et vérifiés
  par la porte `tools/gabarit.sh` : une copie identique ne se modifie plus sur
  place, les corrections arrivent du gabarit (ADR-0024 du gabarit).
- Spécification v0.1 découpée dans la chaîne tracée : 9 besoins, 9 domaines
  d'exigences en proposition (59 exigences proposées), 7 questions ouvertes,
  ADR-0003 à ADR-0005 (architecture, proposés). Le document d'origine est
  conservé dans `spec/01-besoins/sources/`.
- Arbitrage du 2026-11-14 (D-2026-11-07 à D-2026-11-09) : OQ-001 à OQ-006
  tranchées (OQ-007, le nom, reste ouverte) ; cinq exigences révisées et deux
  ajoutées (autorité par champ, dates reportées dans l'agenda) ; ADR-0006
  (Kotlin / Compose et UniFFI) ajouté. Approbation lot par lot, selon la
  méthode de greffier : lot 1 ouvert, domaines referentiel, synchronisation
  et file-decisions ACTIVE, 23 exigences approuvées, ADR-0003 et ADR-0005
  acceptés ; le reste demeure proposé jusqu'à son lot.
- ADR-0002 : just comme façade ; `AGENTS.md` et `CONTRIBUTING.md` citent ses
  recettes.
- Lot 1, cœur Rust (`crates/core`, ToDo-0002) : fiche maître à identifiant
  stable et provenance par valeur ; lecture et écriture vCard 3.0 et 4.0
  sans perte des propriétés non interprétées ; fusion à trois voies champ
  par champ, autorité réglée par source et par champ ; file de décisions
  (divergences, suppressions, doublons probables) ; détection des doublons à
  l'import (D-2026-11-10) ; stockage SQLite. Les 23 exigences du lot sont
  réalisées, testées et jugées conformes.
- Lot 2, connecteur CardDAV (`crates/carddav`, ToDo-0003, ADR-0007) :
  synchronisation bidirectionnelle avec un carnet Murena ou Nextcloud,
  écritures sous précondition `If-Match`, écriture refusée annulée et
  reprise au tour suivant ; tests d'intégration contre Radicale 3.9.1
  épinglé (`sh tools/radicale.sh test`, ADR-0008).
- Lot 3, application Android (`android/`, `crates/ffi`, ToDo-0004,
  ADR-0004, ADR-0009, ADR-0010) : compte système et adaptateur de
  synchronisation, un contact par fiche sous le seul compte d'unicontacts,
  écrans des fiches, des sources et des décisions avec vue comparée ;
  mots de passe chiffrés par le Keystore. Vérification sur l'appareil à
  exécuter.
- Lot 4, relations (ToDo-0005, D-2026-11-13, ADR-0011) : fiche « moi »,
  liens typés entre fiches (prédéfinis ou personnalisés) avec réciproques,
  section « Proches » en tête de liste ; relations portées par `RELATED` en
  vCard 4.0, par la convention Apple en 3.0, et par le champ « Relation »
  d'Android. Schéma SQLite en version 2, migré à l'ouverture.
- Lot 4, groupes (ToDo-0005, ADR-0012) : une fiche dans plusieurs groupes
  hiérarchiques, désignés par leur chemin ; filtre de la liste par groupes
  (union ou intersection, sous-groupes compris) combiné à une recherche ;
  groupes portés par `CATEGORIES` ; renommage ou déplacement d'un groupe en
  une seule opération, sans décision. Écran de gestion des groupes. Schéma
  SQLite en version 3.
- Lot 4, dates (ToDo-0005, ADR-0011, ADR-0013) : naissance, anniversaire de
  mariage, fête du prénom et dates personnalisées, année facultative ; fête
  proposée d'après le calendrier des fêtes de Wikidata (CC0, vérifié par
  empreinte, `sh tools/fetes.sh`) ; vue « À venir » filtrable par groupe ;
  dates portées par `BDAY`, `ANNIVERSARY` et `X-ABDATE`, et par le champ
  « Événement » d'Android ; report en événements annuels dans un agenda du
  téléphone choisi, qui émet les rappels.
- Lot 4, canaux (ToDo-0005, ADR-0014) : appel, SMS et e-mail par numéro et
  adresse, messageries déclarées ou suggérées d'après les messageries
  installées, rattachées à un numéro, une adresse ou un pseudonyme ; note
  par canal ; classements pro et perso par contact ; un bouton d'action par
  canal, préférés marqués ; filtre de la liste par canal. Schéma SQLite en
  version 4.
- Lot 5, stockage local (ToDo-0006, D-2026-11-15, ADR-0015) : import des
  contacts du téléphone rangés hors de tout compte, par la détection des
  doublons, sans toucher aux originaux ; un nouvel import ne crée aucun
  doublon. Retrait des originaux importés, distinct, annoncé puis confirmé.
- Lot 5, carte SIM (ToDo-0006, ADR-0016) : la SIM devient une source en
  lecture seule ; nom et numéro de chaque entrée relus à chaque
  synchronisation, jamais écrits ; sans SIM lisible, la source est sautée.
- Lot 5, Google (ToDo-0006, ADR-0017) : synchronisation d'un compte Google
  par CardDAV sous OAuth 2.0 (PKCE, schéma d'URI propre), sans services
  Play ; jeton de renouvellement chiffré par le Keystore ; carnet lu par
  PROPFIND puis `addressbook-multiget` ; autorisation révoquée signalée
  sans rien modifier.

### Modifié

- Chaîne Android montée : Gradle 9.9.4, greffon Android 9.5.3, Kotlin 2.5.0,
  Compose BOM 2026.12.00, activity-compose 1.13.1, lifecycle 2.11.1 et
  core-ktx 1.20.0 ; l'analyse Android refuse les versions dépassées. La
  compilation passe à la plateforme 37.2, que ces bibliothèques demandent ;
  l'appareil visé (targetSdk 37) et le minimum (33) ne changent pas.

### Corrigé

- Porte de journalisation reprise d'alm-forge (D-2026-12-01 du gabarit) :
  elle voit les attributs sur plusieurs lignes, un secret sous un conteneur,
  une erreur en `Debug` dans le texte d'un message et le code placé après un
  `#[cfg(test)]`, et échoue si sa lecture se perd.

## [0.1.0] - 2026-11-14

### Ajouté

- Instanciation de unicontacts depuis le gabarit alm-forge.
