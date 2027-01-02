# Vérifications manuelles — application Android

Procédures de vérification **manuelle assumée** (items `mtest`, méthode
[ch. 5](../methode/05-tests-et-verification.md)) des exigences qui ne se
constatent que sur un téléphone : compte système, contacts d'Android,
écrans. Elles ne sont pas mécanisées faute de tests instrumentés en CI
(ADR-0009) ; chacune est reportée « à élever » dans la fiche de son lot
(ToDo-0004, ToDo-0005, ToDo-0006).

**Appareil de référence** : Fairphone 6 sous /e/OS. **Cadence** : à chaque
version publiée, et à chaque PR qui touche `android/` ou `crates/ffi/`.

**Préconditions communes** : APK de débogage installé
(`sh tools/android.sh verifier`, puis
`adb install -r android/app/build/outputs/apk/debug/app-debug.apk`) ;
permission d'accès aux contacts accordée ; un carnet CardDAV de test
(Murena ou Nextcloud) d'au moins trois contacts, dont un présent aussi dans
un second carnet.

## Le compte d'OmniContacts figure parmi les comptes du téléphone

`mtest~compte-omnicontacts-visible~1`

**Geste** — ouvrir l'application une première fois, dès la fin de son
installation, puis Paramètres → Comptes (ou Mots de passe et comptes).

**Critère** — l'application s'ouvre sans s'arrêter ; un compte
« OmniContacts » figure dans les réglages, avec la synchronisation
des contacts proposée ; le supprimer puis rouvrir l'application le recrée.

Covers:
- req~compte-systeme-dedie~1

## Une fiche liée à plusieurs sources n'apparaît qu'une fois

`mtest~un-seul-bloc-dans-contacts~1`

**Geste** — configurer deux sources CardDAV qui partagent un contact (même
e-mail, même nom), synchroniser, puis ouvrir l'application Contacts du
téléphone et chercher ce contact.

**Critère** — un seul contact, rattaché au compte d'OmniContacts, porte les
valeurs réunies des deux sources ; il n'est pas modifiable dans l'application
Contacts (lecture seule pour le reste du téléphone).

Covers:
- req~ecriture-sous-compte-unique~1

## Une source se synchronise directement, sans autre synchroniseur

`mtest~synchronisation-directe-sur-l-appareil~1`

**Geste** — sur un téléphone sans DAVx5 ni compte /e/OS synchronisant les
contacts, ajouter une source CardDAV dans l'application (URL du carnet,
identifiant, mot de passe d'application), lancer « Synchroniser », puis
ouvrir l'application Contacts.

**Critère** — les contacts du carnet apparaissent sous le seul compte
d'OmniContacts ; une fiche modifiée dans l'application est modifiée sur le
serveur (vérifié depuis l'interface web du carnet) au tour suivant.

Covers:
- req~synchronisation-directe~1

## Un carnet s'ajoute en choisissant son fournisseur

`mtest~decouverte-du-carnet-sur-l-appareil~1`

**Geste** — Sources → « Ajouter un carnet… », choisir Murena, remplir
l'identifiant et le mot de passe avec un gestionnaire de mots de passe
(KeePassDX), se connecter. Recommencer avec un mot de passe faux, puis par
« Autre serveur ».

**Critère** — l'adresse du carnet n'est jamais demandée ; le remplissage
automatique n'efface aucun champ ; le carnet se synchronise ; un mot de passe
faux est annoncé comme tel et laisse la saisie en place.

Covers:
- req~decouverte-du-carnet~1

## Un carnet s'ajoute en lecture seule, sauf choix contraire

`mtest~ajout-en-lecture-seule-sur-l-appareil~1`

**Geste** — ajouter un carnet CardDAV sans toucher à la case « Lecture
seule », modifier une de ses fiches dans l'application et synchroniser.

**Critère** — la case est cochée d'avance ; la source affiche « Lecture
seule » ; les contacts arrivent et la carte du serveur reste inchangée.

Covers:
- req~ajout-en-lecture-seule~1

## Une source se retire, contact par contact au besoin

`mtest~retrait-d-une-source-sur-l-appareil~1`

**Geste** — avec deux carnets de test dont un contact commun, écran
Sources, « Retirer… » sur le premier : choisir « Affecter à » l'autre
carnet, donner à un contact l'exception « Retirer d'OmniContacts » et à un
autre « Garder, sans serveur », toucher « Vérifier et retirer… », lire le
récapitulatif, confirmer. Attendre la synchronisation, puis ouvrir Contacts
et les deux carnets sur leur serveur.

**Critère** — le récapitulatif annonce chaque sort et son nombre de
contacts ; la source a disparu ; le contact retiré a quitté Contacts, les
autres y sont ; les contacts affectés figurent dans l'autre carnet, photo
comprise, sans doublon ; le carnet retiré est intact sur son serveur.

Covers:
- req~retrait-d-une-source~1

## La liste et les relations se présentent comme dans l'application de Samsung

`mtest~presentation-des-contacts-sur-l-appareil~1`

**Geste** — avec une fiche « moi » liée à cinq personnes au moins, des
groupes et une cinquantaine de contacts : ouvrir l'application, faire
défiler la liste, glisser le doigt sur l'index, toucher un groupe puis
« Tous », ouvrir une fiche et revenir ; ouvrir sa propre fiche et toucher un
portrait. Recommencer en mode sombre, puis avec une grande police.

**Critère** — le titre se replie au défilement ; profil, proches et initiales
se suivent ; l'index mène à la lettre ; le groupe touché filtre la liste ; au
retour d'une fiche, la liste est où on l'avait laissée ; les relations
forment une grille de quatre portraits par rang, lien puis nom, et chacun
ouvre sa fiche ; rien n'est coupé ni illisible.

Covers:
- req~presentation-des-contacts~1

## L'écran de modification enregistre tout d'un coup

`mtest~edition-par-blocs-sur-l-appareil~1`

**Geste** — ouvrir « Nouveau contact », saisir un nom, deux numéros de types
différents, une adresse, un groupe et une date sans année ; enregistrer.
Rouvrir « Modifier », changer le type d'un numéro pour un type personnalisé,
retirer l'autre par « − », toucher la date, passer du 31 janvier à février,
taper une année au clavier, valider, enregistrer.

**Critère** — la fiche porte tout ce qui a été saisi ; la roulette des jours
s'arrête au dernier de février, et l'année tapée est retenue ;
la seconde saisie ne change que les numéros et la date, et le libellé
personnalisé se lit sur la fiche.

Covers:
- req~edition-par-blocs~1

## Les portraits montrent la photo du téléphone

`mtest~portrait-du-telephone-sur-l-appareil~1`

**Geste** — sur un téléphone dont un autre compte a une photo pour un contact
que porte aussi OmniContacts, ouvrir la liste, puis la fiche de ce contact et
celle d'une personne liée ; faire défiler vite la liste.

**Critère** — la photo remplace l'initiale partout, nette sur la fiche ; un
contact sans photo garde son initiale ; le défilement reste fluide.

Covers:
- req~portrait-du-telephone~1

## Les numéros se lisent par groupes

`mtest~numeros-lisibles-sur-l-appareil~1`

**Geste** — chercher un contact dont le numéro est enregistré sans espaces,
ouvrir sa fiche, puis la modifier.

**Critère** — le numéro est groupé dans la liste et sur la fiche, et ne se
coupe pas en bout de ligne ; dans la saisie, il est tel qu'enregistré.

Covers:
- req~numeros-lisibles~1

## Une relation sans fiche s'affiche par son nom

`mtest~relations-sans-fiche-sur-l-appareil~1`

**Geste** — synchroniser un carnet dont une carte porte une relation vers une
personne absente du carnet et une autre vers une personne présente ; ouvrir
la fiche, toucher chacune des deux.

**Critère** — les deux figurent dans la grille, lien puis nom ; la personne
absente a un portrait neutre et n'ouvre aucune fiche, l'autre ouvre la
sienne.

Covers:
- req~relations-sans-fiche~1

## Une relation sans fiche se relie à la fiche choisie

`mtest~relier-une-relation-sur-l-appareil~1`

**Geste** — sur une fiche dont une relation porte un nom inversé ou fautif,
toucher cette relation, choisir la fiche proposée, « Relier » ; synchroniser,
puis ouvrir la fiche reliée. Ajouter une relation et chercher un prénom contenu
dans beaucoup d'autres (« Lise » et « Élise »).

**Critère** — la bonne fiche est proposée en tête ; une fois reliée, la
personne a son portrait et ouvre sa fiche, qui porte la réciproque ; la
relation reste reliée après la synchronisation. Le prénom cherché vient en tête,
et « Montrer la suite » donne les autres.

Covers:
- req~relier-une-relation~1

## Une fiche se consulte, puis se modifie à part

`mtest~consultation-avant-edition-sur-l-appareil~1`

**Geste** — ouvrir une fiche, « Modifier », ajouter un second téléphone,
« Annuler » puis « Abandonner » ; recommencer, tourner le téléphone et
enregistrer. Toucher « + »,
saisir un nom, abandonner ; recommencer et enregistrer.

**Critère** — l'abandon demande confirmation et ne change rien ; la saisie
survit à la rotation ; une nouvelle création s'ouvre vide ; le second
téléphone enregistré figure sur la fiche ; seul le contact enregistré existe.

Covers:
- req~consultation-avant-edition~1

## Le compteur de décisions ouvre leur liste

`mtest~compteur-de-decisions~1`

**Geste** — provoquer des divergences : modifier le nom d'un contact dans
l'application et, sur le serveur, le modifier autrement ; synchroniser ;
reporter une des décisions créées.

**Critère** — l'écran principal affiche le nombre de décisions en attente et
reportées ; le toucher ouvre leur liste ; une fois toutes résolues, le
compteur disparaît.

Covers:
- req~boite-de-decisions~1

## Une décision s'affiche champ par champ, valeurs côte à côte

`mtest~vue-comparee-sur-l-appareil~1`

**Geste** — ouvrir une décision de divergence depuis la liste.

**Critère** — l'écran montre côte à côte la valeur d'OmniContacts et celle de
la source, chacune avec son origine et sa date, ainsi que le dernier état
synchronisé ; les choix proposés sont ceux de la décision (« garder les
deux » seulement pour un champ multivalué).

Covers:
- req~vue-comparee~1

## Les écrans de saisie ont le même aspect

`mtest~saisie-homogene-sur-l-appareil~1`

**Geste** — sur une fiche, « Gérer » les relations : en ajouter une, la
modifier par le crayon, la retirer par la poubelle ; commencer un ajout et
revenir en arrière. Ouvrir la fiche de l'autre personne à chaque étape.
Parcourir ensuite les autres écrans : messageries et dates d'une fiche,
groupes, filtre, sources, réglages et retrait d'une source, décisions.

**Critère** — plein écran, blocs arrondis, crayon, poubelle rouge, liens dans
une liste déroulante ; l'autre fiche montre toujours le même lien, sous son
libellé inverse, une seule fois ; retrait et abandon sont confirmés.

Covers:
- req~saisie-homogene~1

## Le choix des groupes n'est jamais vide

`mtest~groupes-proposes-sur-l-appareil~1`

**Geste** — modifier un contact fictif, « Choisir les groupes », cocher une
suggestion, ajouter deux groupes par leur nom, valider, enregistrer ; rouvrir le
choix.

**Critère** — les trois groupes sont cochés sous « Vos groupes » ; les autres
suggestions n'ont créé aucun groupe.

Covers:
- req~groupes-proposes~1

## Un appui long ouvre le réglage

`mtest~appui-long-regle-sur-l-appareil~1`

**Geste** — appuyer longuement sur le titre « Famille », sur un groupe du
filtre, puis, dans une fiche, sur l'icône d'un moyen de contact, sur les titres
« Relations », « Groupes » et « Dates », et sur une source de l'origine des
valeurs.

**Critère** — « Affichage », « Groupes », « Moyens préférés », « Affichage »,
« Groupes », les rappels et « Sources » s'ouvrent ; aucun appel ni message ne
part, et un toucher bref agit comme avant.

Covers:
- req~appui-long-regle~1

## La casse des noms se choisit

`mtest~casse-des-noms-sur-l-appareil~1`

**Geste** — dans « Affichage », choisir tour à tour chaque casse et revenir à
la liste ; ouvrir une fiche, puis « Modifier ».

**Critère** — liste et fiche suivent la casse choisie ; la saisie montre le nom
tel qu'il est enregistré ; l'ordre de la liste ne change pas.

Covers:
- req~casse-des-noms~1

## Les paramètres se réunissent et se cherchent

`mtest~parametres-reunis-sur-l-appareil~1`

**Geste** — ouvrir le menu de l'accueil, « Paramètres » ; ouvrir chaque ligne
et revenir ; chercher « drap », « avance » et « doublon ».

**Critère** — sept entrées au menu, les deux dernières à part ; chaque ligne ouvre son écran ; la recherche
se réduit à chaque lettre et mène au bon écran, et reste au retour.

Covers:
- req~parametres-reunis~1

## La liste se trie sur plusieurs champs

`mtest~tri-sur-plusieurs-champs-sur-l-appareil~1`

**Geste** — dans « Affichage », écrire « Relation, Nom », revenir à la
liste ; replier une section ; recommencer par société, puis par groupe.

**Critère** — les titres suivent le premier champ, les contacts le second ; les
sans-valeur suivent par initiale, avec l'index des lettres ; le repli tient au retour.

Covers:
- req~tri-sur-plusieurs-champs~1

## Un groupe se remplit depuis son écran

`mtest~membres-d-un-groupe-sur-l-appareil~1`

**Geste** — « Groupes » : créer un groupe proposé, le toucher, y cocher un
contact fictif, revenir ; le décocher, puis supprimer le groupe.

**Critère** — le nombre de contacts suit ; la fiche montre le groupe, puis ne le
montre plus ; le contact existe toujours.

Covers:
- req~membres-d-un-groupe~1

## Les assistants conduisent jusqu'au bout

`mtest~assistants-sur-l-appareil~1`

**Geste** — dans « Paramètres », suivre « Google Photos » puis « LinkedIn » avec
un fichier d'essai qui nomme le contact d'essai ; dans « Immich », ouvrir la page
des clés.

**Critère** — chaque page s'ouvre ; le profil est ajouté au contact d'essai après
accord ; la page des clés est celle du serveur.

Covers:
- req~assistants-de-services~1
- req~relations-de-linkedin~1

## Les visages d'Immich se proposent

`mtest~immich-sur-l-appareil~1`

**Geste** — dans « Paramètres », « Immich », saisir l'adresse du serveur et une
clé limitée à `person.read` ; chercher les visages ; revoir ; choisir le contact
d'une autre personne ; cesser d'utiliser Immich.

**Critère** — les contacts sans photo de même nom sont listés ; aucun visage
n'est retenu sans revue ; l'adresse et la clé sont redemandées ensuite.

Covers:
- req~visages-d-immich~1

## Une clé publique se cherche et se vérifie

`mtest~cles-publiques-sur-l-appareil~1`

**Geste** — sur le contact d'essai, menu « Plus », « Clés de chiffrement » ;
activer un annuaire, chercher ; coller une clé d'essai ; cocher « J'ai vérifié
l'empreinte » ; revenir à la liste ; retirer la clé.

**Critère** — l'hôte interrogé est écrit avant la recherche ; la clé paraît au
bord gauche du portrait, grise puis verte ; elle disparaît une fois retirée.

Covers:
- req~cles-publiques-openpgp~1
- req~recherche-de-cles~1
- req~icone-de-cle~1

## Une clé expire et suit la personne

`mtest~cles-echangees-sur-l-appareil~1`

**Préalable** — un carnet CardDAV d'essai, écrit, qui reçoit toute la fiche.

**Geste** — coller sur le contact d'essai une clé d'essai expirée ; revenir à la
liste ; la remplacer par une clé valide ; synchroniser ; lire la vCard du carnet ;
retirer la clé ; synchroniser.

**Critère** — la date d'expiration est écrite et l'icône est orange, puis grise ;
la vCard porte `KEY`, puis ne la porte plus.

Covers:
- req~cles-expirees~1
- req~cles-dans-les-comptes~1

## Un compte se trouve avec l'assistant

`mtest~assistant-de-compte-sur-l-appareil~1`

**Geste** — sur le contact d'essai, choisir LinkedIn, « Chercher », copier le
lien d'un profil, revenir et « Coller », puis « Vérifier » ; partager un profil
Instagram vers « Compte d'un contact ». Choisir Discord : « Ouvrir Discord »,
« Chercher sur le web », puis « Lui demander » sans envoyer.

**Critère** — la saisie en cours est retrouvée au retour ; le compte est
reconnu ; le contact d'essai est proposé pour le profil partagé ; le message
demande le compte Discord et attend l'envoi.

Covers:
- req~assistant-de-compte~2

## Les photos manquantes s'enchaînent

`mtest~photos-manquantes-sur-l-appareil~1`

**Geste** — dans « Paramètres », ouvrir « Photos manquantes » ; toucher un
service, y partager une image, la cadrer et l'enregistrer ; passer le suivant.

**Critère** — le cadrage porte le nom du contact ; le suivant est proposé après
l'enregistrement ; le contact passé ne revient qu'à la demande.

Covers:
- req~photos-manquantes-en-serie~1

## Un compte de réseau s'enregistre et s'ouvre

`mtest~identifiants-de-plateformes-sur-l-appareil~1`

**Geste** — sur le contact d'essai, ajouter un compte LinkedIn en collant
l'adresse d'un profil, puis un nom Discord ; toucher chacun ; les retirer.

**Critère** — le compte seul est gardé ; LinkedIn ouvre le profil ; le nom
Discord est copié ; l'icône est celle de l'application installée.

Covers:
- req~identifiants-de-plateformes~1

## Une photo se cherche chez un service et revient par le partage

`mtest~liens-de-photos-sur-l-appareil~1`

**Geste** — depuis « Photos » d'un contact, ouvrir chaque service proposé ;
partager une image vers « Photo d'un contact ».

**Critère** — le profil ou la recherche s'ouvre ; « dans le navigateur » n'ouvre
pas l'application ; au retour, ce contact est proposé d'emblée.

Covers:
- req~liens-vers-les-services-de-photos~2

## L'icône ramène toujours aux contacts

`mtest~applications-dans-leur-tache-sur-l-appareil~1`

**Geste** — sur le contact d'essai, ouvrir un SMS ou une page web ; revenir à
l'écran d'accueil du téléphone et toucher l'icône d'OmniContacts.

**Critère** — la fiche reparaît, non le message.

Covers:
- req~applications-dans-leur-tache~1

## Un contact sans nom se présente sous son adresse

`mtest~contact-sans-nom-sur-l-appareil~1`

**Geste** — ouvrir puis modifier un contact qui n'a qu'une adresse ; saisir un
prénom et un nom sur le contact d'essai ; modifier un contact ordinaire.

**Critère** — l'adresse ne se lit qu'une fois comme titre et une fois parmi les
moyens ; prénom et nom sont vides puis donnent le titre ; ils sont remplis pour
le contact ordinaire.

Covers:
- req~contact-sans-nom~1

## La version signée remplace la précédente

`mtest~version-signee-sur-l-appareil~1`

**Préalable** — une sauvegarde récente ; la clé créée et mise en lieu sûr.

**Geste** — relever le nombre de contacts et de sources ; `sh tools/android.sh
livraison`, puis installer l'APK par-dessus la version en place ; ouvrir
l'application, puis lancer une synchronisation.

**Critère** — l'installation aboutit sans désinstaller ; contacts, réglages et mots
de passe des sources sont là ; `run-as` est refusé.

Covers:
- req~version-signee-installable~1

## Un fichier de contacts sort et rentre

`mtest~fichier-de-contacts-sur-l-appareil~1`

**Geste** — « Paramètres », « Importer et exporter » : exporter au format complet,
puis importer ce même fichier ; exporter au format compatible et ouvrir le fichier
dans une autre application. Effacer ensuite les deux fichiers et retirer la source.

**Critère** — l'aperçu n'annonce aucun nouveau contact ni aucun point à trancher ;
le nombre de contacts ne change pas ; l'autre application montre le contact
fictif avec sa photo.

Covers:
- req~export-vcard-complet~1
- req~import-d-un-fichier-vcard~1

## Un compte qui n'envoie rien se signale

`mtest~contacts-jamais-envoyes-sur-l-appareil~1`

**Préalable** — un téléphone sous /e/OS avec un compte Google d'Android et le même
compte géré par /e/OS.

**Geste** — ouvrir « Sources », puis « Régler » le compte Google d'Android, sans
rien enregistrer.

**Critère** — le compte bloqué annonce combien de contacts n'existent que sur ce
téléphone, l'autre non ; l'écran d'écriture avertit ; ce qui gère chaque compte est
écrit.

Covers:
- req~contacts-jamais-envoyes~1

## Les groupes d'un service se suivent

`mtest~groupes-suivis-sur-l-appareil~1`

**Préalable** — chez le service, un groupe d'essai qui contient le contact fictif.

**Geste** — « Groupes », « Suivre ceux de Google ou de Murena » : relier le
service, ne cocher que le groupe d'essai, « Suivre ». Chez le service, retirer le
contact du groupe, puis « Relire maintenant ». Finir par « Ne plus suivre ».
Le faire pour Google, puis pour Murena.

**Critère** — le contact entre dans le groupe, puis en sort ; aucun autre contact
n'a changé de groupe ; rien n'a changé chez le service ; après « Ne plus suivre »,
le compte n'est plus affiché.

Covers:
- req~groupes-suivis~1

## Les groupes se reprennent d'un export

`mtest~reprise-des-groupes-sur-l-appareil~1`

**Geste** — dans « Groupes », ouvrir un export vCard de Google, décocher un
groupe, reprendre les autres ; recommencer avec le même fichier.

**Critère** — les groupes cochés portent les contacts annoncés, le décoché
n'apparaît pas ; la seconde reprise n'ajoute rien ; aucune fiche n'est créée.

Covers:
- req~reprise-des-groupes~1

## Les groupes déduits suivent les relations

`mtest~groupes-deduits-sur-l-appareil~1`

**Geste** — ouvrir « Groupes », puis « Famille » sous « Déduits de vos
relations » ; toucher une personne.

**Critère** — le nombre et les personnes sont ceux des liens de famille ; la
fiche s'ouvre ; rien ne propose de créer « Famille ».

Covers:
- req~groupes-deduits-des-relations~1

## Les relations d'une fiche se replient

`mtest~relations-de-la-fiche-sur-l-appareil~1`

**Geste** — dans « Affichage », replier une catégorie et en masquer une autre ;
ouvrir une fiche qui a les deux ; toucher le titre replié ; quitter et revenir.

**Critère** — la première montre son nombre et s'ouvre au toucher, puis se
retrouve repliée ; la seconde est signalée ; « Gérer » les liste toutes.

Covers:
- req~relations-de-la-fiche-au-choix~1

## Le titre de l'accueil change en se repliant

`mtest~titre-de-l-accueil-sur-l-appareil~1`

**Geste** — ouvrir l'application, puis faire défiler la liste.

**Critère** — « Omni-Contacts » en grand, puis « Contacts » une fois replié.

Covers:
- req~titre-de-l-accueil~1

## Une section de la liste se replie et le reste

`mtest~sections-repliables-sur-l-appareil~1`

**Geste** — toucher le titre « Famille », fermer l'application, la rouvrir,
toucher de nouveau le titre.

**Critère** — repliée, la section ne montre que son titre et son nombre de
contacts ; elle l'est encore à la réouverture ; le second toucher la déplie.

Covers:
- req~sections-repliables~2

## L'origine des valeurs se lit à une icône

`mtest~origines-en-icones-sur-l-appareil~1`

**Geste** — ouvrir une fiche venue de deux comptes, puis « Sources et origine
des valeurs » ; ouvrir aussi l'écran des sources et une décision.

**Critère** — chaque compte porte l'icône de son service, numérotée si deux
comptes la partagent ; son nom complet ne paraît qu'une fois ; chaque valeur
porte l'icône de sa source et sa date.

Covers:
- req~origines-en-icones~2

## Les numéros s'affichent tous sous la forme choisie

`mtest~format-des-numeros-sur-l-appareil~2`

**Geste** — « Plus d'options », « Affichage » : choisir tour à tour les trois
formes de numéro, avec et sans espaces ni drapeau ; ouvrir une fiche qui a un numéro
français écrit « 0… », un autre écrit « +33… » et un numéro étranger.

**Critère** — les deux numéros français prennent la même forme, sauf « comme
saisi » ; l'étranger
garde son indicatif, avec le bon drapeau ; appeler compose toujours le numéro
de la fiche ; les carnets ne changent pas.

Covers:
- req~format-des-numeros~2

## Les textes se suivent sans vide superflu

`mtest~textes-sans-vide-sur-l-appareil~1`

**Geste** — parcourir la liste, une fiche, les sources et un réglage ;
recommencer avec la plus grande taille de texte du téléphone.

**Critère** — les lignes sont serrées, rien n'est coupé ni superposé, et
chaque ligne se touche sans peine.

Covers:
- req~textes-sans-vide~1

## La section « Proches » rassemble les fiches liées à la fiche « moi »

`mtest~section-proches-sur-l-appareil~2`

**Geste** — ouvrir sa propre fiche, « Plus » puis « C'est moi » ; y ajouter un
lien de la catégorie « Famille » et un dentiste, de la catégorie « Santé » ;
revenir à la liste ; décocher « Santé » dans « Affichage » ; enfin « Plus »,
« Ce n'est pas moi ».

**Critère** — sous le profil, une section par catégorie, avec la bonne fiche ;
la fiche du dentiste porte en retour « Patient » ; « Santé » décochée
disparaît ; sans fiche « moi », les sections disparaissent.

Covers:
- req~categories-de-liens~1
- req~section-proches~2

## Les dates à venir se lisent dans l'ordre, filtrables par groupe

`mtest~a-venir-sur-l-appareil~1`

**Geste** — donner à trois fiches des dates proches (une naissance sans
année, un anniversaire de mariage avec année, une fête), ranger l'une d'elles
dans un groupe, ouvrir « À venir », puis filtrer sur ce groupe.

**Critère** — les dates s'affichent de la plus proche à la plus lointaine,
avec le délai (« aujourd'hui », « dans 5 jours ») et l'âge quand l'année est
connue ; le filtre ne garde que la fiche du groupe.

Covers:
- req~vue-a-venir~1

## Les anniversaires se comptent

`mtest~statistiques-des-anniversaires~1`

**Geste** — ouvrir « À venir », menu, « Statistiques » ; faire défiler jusqu'en bas.
Masquer les signes dans les paramètres, puis revenir.

**Critère** — quatre décomptes : mois, jour, âge, signe ; chaque barre suit son
nombre ; le total des mois est celui des anniversaires connus ; signes masqués, leur
décompte disparaît.

Covers:
- req~statistiques-des-anniversaires~1

## Les dates sont reportées dans l'agenda choisi

`mtest~dates-dans-l-agenda-sur-l-appareil~1`
Status: rejected

Procédure retirée le 2026-12-02 avec `req~dates-dans-l-agenda~1`, dépréciée
(D-2026-12-01) : l'application n'écrit plus dans l'agenda.

**Geste** — dans « Sources », accorder l'accès à l'agenda et en choisir un ;
ajouter un anniversaire à une fiche ; synchroniser ; ouvrir l'agenda du
téléphone ; puis retirer cet anniversaire et synchroniser de nouveau.

**Critère** — un événement annuel récurrent « Anniversaire de … » apparaît
le jour dit, chaque année, et l'agenda en émet le rappel selon ses propres
réglages ; une fois la date retirée, l'événement disparaît.

Covers:
- req~dates-dans-l-agenda~1

## Les messageries installées se voient à leur icône, à côté du numéro

`mtest~detection-messageries-sur-l-appareil~1`

**Geste** — sur un téléphone où Signal (ou WhatsApp) est installé et
connaît un contact, ouvrir la fiche de ce contact dans OmniContacts.

Toucher l'icône de Signal ; revenir, toucher le numéro, puis « Enregistrer ».

**Critère** — l'icône de l'application figure sur la ligne du numéro, sans
texte ; elle ouvre la conversation dans Signal ; tant qu'on n'a pas touché
« Enregistrer », Signal ne figure pas dans « Préférences » ; il y figure
ensuite.

Covers:
- req~detection-assistee-canaux~2

## Les boutons d'action ouvrent l'application, préférés pro et perso marqués

`mtest~actions-canaux-sur-l-appareil~1`

**Geste** — sur une fiche à un numéro, une adresse et un canal Signal,
fixer dans « Préférences » Signal en tête du classement perso et l'e-mail en
tête du classement pro ; toucher chaque bouton.

**Critère** — un bouton par canal, Signal marqué « ★ perso », l'e-mail
« ★ pro » ; « Appel » ouvre le composeur sur le numéro, « SMS » la
messagerie, « E-mail » le client de messagerie, « Signal » la conversation
Signal ; aucun réglage pro / perso global n'est demandé.

Covers:
- req~actions-triees-par-preference~2

## Les contacts du téléphone s'importent, puis leurs originaux se retirent sur confirmation

`mtest~import-stockage-local-sur-l-appareil~1`

**Geste** — créer dans l'application Contacts du téléphone, hors de tout
compte (« Téléphone » ou « Appareil »), deux contacts : l'un portant le même
e-mail qu'une fiche existante, l'autre inconnu. Dans OmniContacts, écran
Sources, toucher « Importer les contacts du téléphone », puis une seconde
fois ; toucher enfin « Retirer les originaux importés », annuler, recommencer
et confirmer.

**Critère** — le premier import annonce une fiche créée et une rattachée,
et les deux contacts restent dans l'application Contacts ; le second import
ne crée aucune fiche ; « Annuler » ne retire rien ; après confirmation, les
deux contacts ont quitté le stockage local et les deux fiches demeurent dans
OmniContacts.

Covers:
- req~import-stockage-local~1

## La SIM se lit comme source, sans jamais être écrite

`mtest~sim-en-lecture-seule-sur-l-appareil~1`

**Geste** — avec une SIM portant au moins deux entrées (nom et numéro),
toucher dans l'écran Sources « Ajouter la carte SIM », puis « Synchroniser
maintenant ». Modifier dans OmniContacts le numéro d'une fiche venue de la
SIM, synchroniser à nouveau, puis consulter les entrées de la SIM
(application Contacts → Importer depuis la SIM, sans importer).

**Critère** — chaque entrée de la SIM donne une fiche portant son nom et
son numéro ; après la modification et la seconde synchronisation, l'entrée
de la SIM garde son numéro d'origine.

Covers:
- req~source-sim-lecture-seule~1

## Un compte Google se synchronise sans services Play

`mtest~google-sans-services-play~1`

**Préalable — client OAuth de l'utilisateur** (ADR-0017), une fois :

1. Console Google Cloud : créer un projet ; dans « API et services »,
   activer l'API « Google Contacts CardDAV API ».
2. Écran de consentement OAuth : public externe, portée
   `https://www.googleapis.com/auth/carddav` ; **publier l'application**
   (« En production ») — en mode test, les jetons expirent en sept jours.
3. Clients → Créer un client, type **Application de bureau** (ADR-0028) ; noter
   l'identifiant et le code secret, qui ne s'affiche qu'à la création.

**Geste** — sur le Fairphone sous /e/OS (sans services Play), écran
Sources, « Ajouter ou reconnecter un compte Google » : saisir l'adresse du
compte, l'identifiant client et son code secret, toucher « Autoriser dans le navigateur »,
accepter chez Google (« application non vérifiée » → continuer). Revenir à
OmniContacts, attendre la synchronisation. Modifier ensuite une fiche venue
de Google, synchroniser, et l'ouvrir sur contacts.google.com. Enfin,
révoquer l'accès dans les réglages du compte Google et synchroniser.

**Critère** — les contacts du compte Google apparaissent comme fiches
liées ; la modification se retrouve sur contacts.google.com ; après
révocation, la source affiche « autorisation à renouveler » et le
référentiel est inchangé ; une nouvelle autorisation la rétablit.

Covers:
- req~source-google~1

## Journal des exécutions

Une exécution en émulateur éprouve le geste, sans valoir la vérification sur
l'appareil de référence.

| Date | Exécutant | Version | Verdict |
| --- | --- | --- | --- |
| 2026-12-27 | émulateur Android 16 (API 36), deux carnets Radicale | 0.1.0 + correctifs à paraître | concluant : compte, contact unique, synchronisation directe, compteur, vue comparée, Proches, À venir, import et retrait ; concluant sous réserve : détection d'une messagerie (déclaration Signal simulée), boutons d'action (Signal non installé : le lien s'ouvre au navigateur), SIM (simulée, lue par le contrat). Non joués : Google, et la SIM par le fournisseur historique (ADR-0018) |
| 2026-12-28 | émulateur Android 16 (API 36), trois carnets Radicale | 0.1.0 + correctifs à paraître | concluant : retrait d'une source (affectation avec photo, rattachement d'un contact déjà présent, un retiré, un gardé, un partagé ; carnet retiré inchangé) |
| 2026-12-28 | émulateur Android 16 (API 36), un carnet Radicale de 50 contacts | 0.1.0 + correctifs à paraître | concluant : liste (profil, proches, initiales, index, filtre par groupe, position au retour), relations en portraits et retrait d'un lien, carte des décisions, consultation puis saisie, abandon, création, en clair, en sombre et en police 150 % |
| 2026-12-28 | Fairphone 6, Android 16 (/e/OS), carte SIM de 15 entrées | 0.1.0 + correctifs à paraître | partiel : compte créé au premier lancement (arrêt corrigé) ; SIM lue en entier, noms et numéros identiques dans l'application Contacts (espace ajoutée par Android corrigée), carte inchangée après synchronisation ; reste à modifier un numéro et à vérifier que la carte le garde |
| 2026-12-28 | émulateur Android 16 (API 36), Radicale à deux carnets, KeePassDX 4.6.3 | 0.1.0 + correctifs à paraître | concluant : carnet trouvé sans son adresse, choix entre deux carnets, remplissage par KeePassDX sans perte des autres champs, lecture seule par défaut, saisie gardée après rotation et après un mot de passe refusé |
| 2026-12-29 | Fairphone 6, Android 16 (/e/OS), carnet CardDAV en lecture seule | 0.1.0 + correctifs à paraître | partiel : contact fictif créé avec un numéro au type personnalisé, publié dans Android, modifié puis supprimé partout ; un lien écrit d'un seul côté par le carnet se lit des deux, et remplit « Proches ». Défauts corrigés ensuite : « Valider » caché par le clavier, frappe restée dans le champ précédent, suppression sans nom. Restent l'adresse, le groupe et la date à enregistrer, et l'ajout d'une relation |
| 2026-12-30 | Fairphone 6, Android 16 (/e/OS), environ 2 300 fiches | 0.34.0 | partiel : base existante convertie sans perte ; contact fictif créé avec un e-mail seul, qui lui sert de titre une seule fois, puis nommé par « Modifier » : prénom et nom lus dans l'application et dans Android ; lien d'un profil LinkedIn reconnu et enregistré ; clés de chiffrement, paramètres, assistants et photos manquantes affichés sans arrêt. Défaut corrigé ensuite : deux comptages différents des photos manquantes. Reste à essayer : une vraie clé, un serveur Immich, un fichier LinkedIn, une image partagée |
| 2026-12-30 | Fairphone sous /e/OS, compte Murena, contact fictif | 0.34.0 + écriture vers les comptes | concluant sous réserve pour `mtest~ecriture-vers-un-compte-du-telephone~1` : allumée sans contact désigné, rien n'est écrit ; contact créé, numéro ajouté puis remplacé, contact retiré, chaque geste reçu par le serveur ; versions et lignes des 4 622 autres contacts identiques avant et après. Corrigés en chemin : une colonne qu'Android ne laisse pas lire faisait refuser toute modification ; une adresse rangée autrement comptait double. Non joués : compte Google, site du compte, partage restreint à quelques champs |
| 2026-12-31 | Fairphone 6, Android 16 (/e/OS), environ 2 300 fiches | 0.36.1 + nouveautés à paraître | partiel : base passée du schéma 14 au 16, aucune ligne perdue ni changée, application ouverte sans arrêt ; gestes à jouer |
| 2026-12-31 | émulateur Android 16 (API 36), deux contacts fictifs | 0.36.1 + nouveautés à paraître | concluant : verrouillage (renoncement, réussite, dix secondes, « Retour » puis 66 s dans le même processus), capture refusée, modification annulée, notes datées et leur absence du partage, archives et décès, corbeille (relation rendue, vidage sans reste dans la base), recherche par chiffres, favoris, statistiques, thème ; concluant sous réserve : répondeur (réglage reçu par Android, aucun appel passé). Défaut corrigé en chemin : erreur de lecture des modifications récentes jamais affichée. Non joués : saisie retrouvée après verrouillage, aperçu des applications récentes |
| 2027-01-02 | Fairphone 6, Android 16 (/e/OS), environ 2 300 fiches | 0.37.0 avant publication | concluant, joué par le responsable : recherche d'une personne à relier, verrouillage, modification annulée, note datée ajoutée ; défaut corrigé ensuite : fête du prénom proposée alors que la fiche la portait sous le libellé « Fête » ; reste à jouer : vrai appel envoyé au répondeur |

## Un contact se partage

`mtest~partage-sur-l-appareil~1`

**Geste** — sur une fiche fictive avec numéro, note et groupe, « Partager »
en fichier vCard vers une autre application du téléphone, puis en texte.

**Critère** — la feuille de partage d'Android s'ouvre ; l'application choisie
lit le nom et le numéro ; ni la note ni le groupe n'y figurent.

Covers:
- req~partage-d-un-contact~1

## Un raccourci d'accueil ouvre la fiche ou le composeur

`mtest~raccourci-sur-l-appareil~1`

**Geste** — sur une fiche, « Plus », « Ajouter à l'écran d'accueil » : ajouter
« Ouvrir la fiche », puis « Appeler » ; toucher chaque raccourci depuis
l'accueil, l'application fermée. Ajouter « Ouvrir la fiche » d'une autre
personne ; toucher les deux raccourcis tour à tour, puis l'un d'eux pendant
une saisie.

**Critère** — le premier ouvre la fiche, « Retour » mène à la liste ; le
second ouvre le composeur sur le numéro, sans appeler. Chaque raccourci montre
sa propre fiche ; « Retour » rend la saisie en cours.

Covers:
- req~raccourci-d-accueil~1

## Une adresse s'ouvre sur une carte

`mtest~adresse-sur-une-carte-sur-l-appareil~1`

**Geste** — sur une fiche qui a une adresse, toucher « carte », choisir une
application, revenir ; toucher « itinéraire », choisir une application.

**Critère** — la première montre le lieu ; la seconde propose un trajet vers
lui.

Covers:
- req~adresse-sur-une-carte~1

## Les contacts du téléphone arrivent d'eux-mêmes

`mtest~comptes-du-telephone-repris~1`

**Geste** — sur un téléphone qui a au moins deux comptes de contacts, installer
l'application, l'ouvrir et accorder l'accès aux contacts ; attendre. Ouvrir
« Sources », retirer l'un des comptes, « Synchroniser maintenant », puis
« Reprendre ses contacts ».

**Critère** — la liste se remplit sans autre geste ; une personne présente dans
deux comptes n'y figure qu'une fois ; relations et dates sont là ; le compte
retiré ne revient qu'à la demande ; les comptes d'origine sont inchangés.

Covers:
- req~comptes-du-telephone~2

## Une modification remonte vers un compte du téléphone

`mtest~ecriture-vers-un-compte-du-telephone~1`

**Geste** — sur un contact fictif d'un compte Google ou Murena : « Sources »,
crayon du compte, allumer l'envoi pour « Ceux que je désigne ». Sur la fiche,
« Sources et origine des valeurs », choisir le compte et ne partager que les
téléphones. Changer un numéro et la note, synchroniser, puis regarder le contact
dans l'application du compte et sur son site. L'ajouter ensuite à un second
compte écrit, puis l'en retirer.

**Critère** — seul le numéro a changé, dans l'application du compte puis sur le
site ; photo et autres champs demeurent ; aucun autre contact n'est touché ;
l'ajout ne crée qu'un contact ; le retrait le supprime du second compte et laisse
la fiche dans OmniContacts.

Covers:
- req~ecriture-vers-les-comptes~1
- req~partage-par-contact~1

## Une adresse se lit une seule fois

`mtest~adresse-sans-repetition-sur-l-appareil~1`

**Geste** — après synchronisation d'un carnet venu de Google, ouvrir une fiche
dont l'adresse a une commune, puis une fiche à plusieurs adresses.

**Critère** — rue, code postal et commune paraissent une fois ; deux adresses
identiques ne font qu'une ligne.

Covers:
- req~adresse-sans-repetition~1

## L'ordre des noms se règle

`mtest~ordre-des-noms-sur-l-appareil~1`

**Geste** — « Plus d'options », « Affichage » : choisir « Nom
Prénom » et trier par prénom, revenir à la liste ; inverser les deux ; fermer
et rouvrir l'application.

**Critère** — l'affichage et le rangement suivent chacun leur réglage ; le
réglage survit à la fermeture ; l'application Contacts du téléphone n'en est
pas changée.

Covers:
- req~ordre-des-noms~1

## Une sauvegarde s'écrit, se restaure et s'annule

`mtest~sauvegarde-et-restauration-sur-l-appareil~1`

**Geste** — « Plus d'options », « Sauvegarde » : choisir un dossier, saisir un
mot de passe, sauvegarder. Créer un contact fictif. Restaurer le fichier avec
un mot de passe faux, puis avec le bon ; annuler la restauration. Redémarrer
le téléphone et attendre l'échéance suivante.

**Critère** — le fichier paraît dans le dossier ; le mot de passe faux est
refusé ; le contenu s'affiche avant la restauration ; le contact fictif
disparaît, puis revient à l'annulation ; une nouvelle sauvegarde s'écrit
d'elle-même.

Covers:
- req~sauvegarde-automatique~1
- req~restauration-complete~1

## La corbeille rend une fiche supprimée

`mtest~corbeille-sur-l-appareil~1`

**Geste** — sur un émulateur ou avec des contacts fictifs : lier deux
contacts, supprimer l'un, ouvrir « Plus d'options », « Corbeille », le
restaurer. Le supprimer de nouveau, puis vider la corbeille.

**Critère** — le contact quitte la liste et l'application Contacts du
téléphone, paraît dans la corbeille avec le temps restant, puis revient avec
sa relation ; après « Vider », il n'est plus nulle part.

Covers:
- req~corbeille-de-trente-jours~1
- req~restauration-d-une-fiche~1

## Les contacts passent d'unicontacts à OmniContacts

`mtest~passage-a-omnicontacts~1`

**Geste** — dans l'ancienne application (0.15 au moins) : « Sauvegarde »,
choisir un dossier, un mot de passe. Installer OmniContacts, accorder l'accès
aux contacts, « Restaurer une sauvegarde », choisir le fichier. Dans
« Sources », ressaisir les mots de passe demandés ; pour Google, saisir un
client créé pour `fr.lemesre.omnicontacts`. Activer la sauvegarde. Comparer, puis désinstaller
l'ancienne application.

**Critère** — les contacts, relations, groupes, préférences et réglages sont
là ; les fiches venues de la SIM ne sont pas doublées ; le compte
« OmniContacts » figure dans les comptes du téléphone ; l'ancienne
application retirée, chaque contact n'y paraît qu'une fois.

Covers:
- req~compte-systeme-dedie~1
- req~restauration-complete~1

## Plusieurs contacts se copient dans un compte

`mtest~copie-en-masse-sur-l-appareil~1`

**Préalable** — un compte réglé pour recevoir les contacts désignés, et deux contacts
fictifs, dont un déjà dans ce compte.

**Geste** — « Choisir des contacts », cocher les deux, « Copier », lire l'annonce,
copier ; recommencer. Dans « Sources », ouvrir la copie d'un compte qui n'a rien
envoyé, puis annuler.

**Critère** — l'annonce dit un contact à ajouter et un présent ; il apparaît une seule
fois dans le compte ; la seconde fois, tous y sont déjà ; annuler ne change rien.

Covers:
- req~copie-en-masse~1

## Le thème se choisit

`mtest~theme-au-choix~1`

**Geste** — « Paramètres », « Affichage », « Thème » : choisir l'inverse de celui du
téléphone, ouvrir une fiche et sa modification, fermer l'application, la rouvrir ;
revenir à « Comme le téléphone », puis changer le thème du téléphone.

**Critère** — tous les écrans changent aussitôt, barres du système comprises ; le choix
tient à la réouverture ; « Comme le téléphone » suit le téléphone.

Covers:
- req~theme-au-choix~1

## L'application se verrouille et refuse les captures

`mtest~protection-de-l-application~1`

**Geste** — « Paramètres », « Protection » : activer le verrouillage, renoncer, puis
réussir. Commencer une saisie, quitter plus d'une minute, revenir ; renoncer, toucher
« Déverrouiller ». Quitter dix secondes, revenir. Fermer par « Retour » depuis la
liste, attendre plus d'une minute, rouvrir : la vérification est demandée. Interdire les captures, en tenter
une, regarder les applications récentes. Tout éteindre.

**Critère** — renoncer n'active rien ; au retour, aucun contact n'est visible avant la
vérification, et la saisie est retrouvée ; dix secondes ne verrouillent pas ; la capture
est refusée et l'aperçu est vide.

Covers:
- req~verrouillage~1
- req~captures-interdites~1

## Un favori figure en tête de la liste

`mtest~favoris-en-tete~1`

**Geste** — ouvrir une fiche, « Plus », « Ajouter aux favoris » ; revenir à la
liste. Fermer l'application, la rouvrir. Puis « Retirer des favoris ».

**Critère** — la fiche figure sous « Favoris », avant « Proches », et toujours
à son initiale ; elle y est encore à la réouverture ; retirée, la section
disparaît si elle est vide.

Covers:
- req~favoris~1

## Des chiffres trouvent un contact

`mtest~recherche-par-chiffres~1`

**Geste** — dans la recherche, taper le début du numéro du contact d'essai, en 06 puis
en +33 ; ses quatre derniers chiffres ; son prénom sur les touches d'un téléphone.

**Critère** — le contact figure parmi les résultats à chaque fois, sans attente visible.

Covers:
- req~recherche-par-chiffres~1

## Une modification récente s'annule

`mtest~modifications-recentes~1`

**Geste** — sur le contact d'essai, changer le numéro et enregistrer, puis ajouter une
note et enregistrer. « Plus », « Modifications récentes » : ouvrir celle du numéro,
l'annuler. Ouvrir aussi l'écran depuis « Paramètres ».

**Critère** — chaque modification dit sa date, l'avant et l'après ; l'ancien numéro
revient, la note reste ; l'annulation figure en tête de la liste ; un compte qui
reçoit ce contact reçoit l'ancien numéro.

Covers:
- req~modifications-recentes~1
- req~annuler-une-modification~1

## Un contact s'archive, une personne se note décédée

`mtest~archives-et-deces~1`

**Préalable** — le contact d'essai porte un anniversaire proche.

**Geste** — sur sa fiche, « Plus », « Archiver » ; regarder la liste, la recherche,
« Dates à venir » et « Paramètres », « Archives » ; le remettre dans la liste. Puis
« Cette personne est décédée », mêmes écrans, et revenir en arrière.

**Critère** — archivé, il quitte la liste et les dates mais se trouve par la
recherche et dans « Archives » ; décédé, il reste dans la liste sans date à venir et
sa fiche le dit ; chaque retour rétablit tout.

Covers:
- req~archives~1
- req~personne-decedee~1

## Balayer un contact appelle ou écrit

`mtest~balayer-un-contact~1`

**Geste** — dans la liste, balayer un contact vers la droite, puis un autre
vers la gauche ; amorcer un geste et le relâcher tôt ; balayer un contact sans
numéro. Faire défiler la liste, glisser sur l'index des initiales. Avec
TalkBack, ouvrir le menu des actions d'un contact. Changer les gestes dans
« Balayer un contact ».

**Critère** — le composeur s'ouvre avec le numéro, sans appeler ; le SMS
s'ouvre vide ; le geste court ne fait rien ; un message dit l'absence de
numéro ; ni le défilement ni l'index ne déclenchent un balayage ; TalkBack
propose les mêmes actions ; le réglage vaut aussitôt.

Covers:
- req~balayage~1

## Écrire à un groupe

`mtest~ecrire-a-un-groupe~1`

**Geste** — filtrer la liste par un groupe d'au moins trois personnes dont une
sans adresse ; appuyer longuement sur un contact, toucher « Tous », « E-mail »,
puis recommencer avec « SMS ». Ne rien envoyer.

**Critère** — la personne sans adresse est nommée ; l'e-mail s'ouvre avec les
autres en copie cachée, le champ « À » vide ; le SMS s'ouvre avec tous les
numéros, après l'avertissement ; « Retour » quitte la sélection.

Covers:
- req~ecrire-a-plusieurs~1

## Choisir ce qu'on partage

`mtest~choisir-ce-qu-on-partage~1`

**Geste** — ouvrir une fiche à deux numéros et une adresse postale,
« Partager », « Fichier vCard » ; décocher un numéro et l'adresse, partager
vers une application de notes ou de fichiers. Recommencer avec « Texte ».

**Critère** — ce qui est décoché n'est ni dans la carte ni dans le texte ; la
fiche n'a pas changé.

Covers:
- req~choix-des-champs-partages~1

## Le rappel du jour s'affiche

`mtest~rappel-du-jour~1`

**Geste** — donner à une fiche fictive un anniversaire au jour même, l'ajouter
sur sa fiche (« Rappel », « Toujours rappeler ») ; « Rappels d'anniversaire »,
activer, accorder les notifications, choisir une heure deux minutes plus tard ;
verrouiller le téléphone. Toucher la notification. Recommencer un autre jour en
éteignant le téléphone avant l'heure et en le rallumant après. Puis régler
« Ne jamais rappeler ».

**Critère** — une seule notification, dans l'heure qui suit ; sans nom sur l'écran
verrouillé s'il masque les contenus ; elle ouvre la fiche, « Appeler » ouvre le
composeur ; rallumé, le téléphone rappelle encore, une fois ; la fiche enlevée
n'est plus rappelée ; rien dans l'agenda.

Covers:
- req~rappels-d-anniversaire~2
- req~exception-de-rappel~1

## Les personnes rappelées se choisissent

`mtest~personnes-rappelees-au-choix~1`

**Geste** — « Rappels d'anniversaire », « Selon mes choix » : ne garder que
« Famille » ; relever le nombre de personnes, ouvrir « Personnes, une par une »,
décocher puis recocher quelqu'un ; cocher un groupe.

**Critère** — le nombre suit chaque choix ; la personne décochée est dite
« enlevée », recochée elle ne porte plus de mention.

Covers:
- req~personnes-rappelees-au-choix~1

## Un gâteau marque les personnes rappelées

`mtest~gateau-des-rappeles~1`

**Geste** — rappels allumés, « Selon mes choix », « Famille » seule ; revenir à
la liste, ouvrir une fiche marquée ; puis choisir « Tout le monde » ; puis
éteindre les rappels.

**Critère** — le gâteau est au bord du portrait des seules personnes rappelées,
lisible sur une photo ; il disparaît pour « Tout le monde » et rappels éteints.

Covers:
- req~gateau-des-rappeles~1

## Les dates à venir se trient et se cherchent

`mtest~dates-a-venir-triees~1`

**Geste** — « Dates à venir » : trier par âge, puis par nom ; chercher un
prénom ; masquer les personnes enlevées après en avoir enlevé une ; quitter
l'écran et y revenir.

**Critère** — jour de la semaine, jours restants et âge sont justes ; l'ordre
suit le tri ; la recherche réduit la liste ; le tri et le masquage sont gardés.

Covers:
- req~a-venir-triee-et-cherchee~1

## Les signes de naissance s'affichent et se masquent

`mtest~signes-de-naissance~1`

**Geste** — donner à une fiche fictive une naissance le 5 février 1970, puis
sans année ; regarder la fiche et « Dates à venir » ; couper « Signes
astrologique et chinois » dans « Rappels d'anniversaire ».

**Critère** — « Verseau · Coq », puis « Verseau » seul ; coupés, les signes
disparaissent des deux écrans.

Covers:
- req~signes-de-naissance~1

## La formule du croisement s'affiche

`mtest~croisement-des-signes~1`

**Geste** — donner à une fiche fictive un mariage le 2 juin 2001 et une
naissance le 1er avril 1970, puis sans année ; remettre l'année et couper « Signes astrologique et chinois » dans
« Rappels d'anniversaire ».

**Critère** — sous « Bélier · Chien » paraît « Fonce d'abord, mais jamais sans
ses amis. » en entier ; sous le mariage, sans année ou signes coupés, aucune
formule.

Covers:
- req~croisement-des-signes~1

## Une personne à recontacter est proposée

`mtest~qui-recontacter~1`

**Geste** — sur une fiche fictive, « Garder le contact » : rythme d'un mois,
dernier échange il y a un mois ; ouvrir « Qui recontacter ? » ; reporter d'une
semaine ; puis, depuis la fiche, ouvrir un SMS sans l'envoyer et revenir.

**Critère** — la personne est à recontacter, puis plus tard ; après le SMS, le
dernier échange est « aujourd'hui » ; aucune autorisation n'est demandée.

Covers:
- req~qui-recontacter~1

## Les widgets montrent les bonnes personnes

`mtest~widgets~1`

**Geste** — poser les widgets « Relations et favoris » et « Dates à venir » ;
toucher une personne dans chacun ; ôter un favori fictif, quitter
l'application ; passer en thème sombre ; regarder le lendemain matin, avant
d'ouvrir l'application.

**Critère** — portraits et noms justes, la fiche touchée s'ouvre ; le favori
ôté disparaît ; texte lisible dans les deux thèmes ; le lendemain, les
échéances ont avancé d'un jour.

Covers:
- req~widgets~1

## Une photo s'ajoute à la main

`mtest~photo-ajoutee-a-la-main~1`

**Geste** — sur une fiche fictive, toucher le portrait ; ajouter une photo de la
galerie, puis une prise de vue, en les cadrant ; revenir à la première ; depuis
une autre application, partager une image vers OmniContacts et choisir la même
fiche ; retenir enfin « Celle du téléphone ».

**Critère** — le portrait suit chaque choix, dans l'application et dans celle du
téléphone ; les photos écartées restent proposées ; une photo prise de côté est
droite.

Covers:
- req~photo-manuelle~2

## Un code QR se scanne

`mtest~scanner-un-code-qr~1`

**Geste** — sur une fiche fictive à deux numéros et un anniversaire, « Partager »,
« Code QR » ; décocher un numéro ; scanner le code avec l'appareil photo d'un
autre téléphone, en thème clair puis sombre. Recommencer par « Mon code QR »,
dans le menu de l'accueil.

**Critère** — l'autre téléphone propose d'ajouter le contact, avec son nom, le
numéro gardé et la date, sans le numéro décoché ; l'écran revient à sa clarté
habituelle en quittant.

Covers:
- req~code-qr-d-un-contact~1

## Des photos se trouvent en ligne

`mtest~photos-en-ligne~1`

**Geste** — sur deux fiches fictives, ajouter le site d'un compte officiel public
(par exemple `https://github.com/github`), et retenir une photo sur l'une. Menu
« Photos en ligne » : activer GitHub, choisir un groupe puis tous les contacts,
« Chercher », quitter l'écran et revenir. Ouvrir la revue. Recommencer en mode
avion.

**Critère** — aucun service n'est activé d'origine ; le nombre de demandes et
les serveurs sont annoncés ; la progression se retrouve au retour ; la revue ne coche pas d'office la
fiche qui avait déjà une photo ; une photo cochée devient celle de la fiche, une
autre y reste proposée ; sans réseau, le motif s'affiche et rien ne se bloque.

Covers:
- req~lancement-recuperation~1
- req~revue-des-photos-recuperees~1

## Les appels d'un contact vont au répondeur

`mtest~appels-au-repondeur~1`

**Geste** — sur le contact d'essai, dont le numéro est celui d'un second téléphone,
« Plus », « Envoyer ses appels au répondeur » ; appeler depuis ce second téléphone.
Revenir en arrière, rappeler.

**Critère** — la fiche dit « Appels au répondeur » ; le premier appel ne sonne pas et
va au répondeur ; le second sonne.

Covers:
- req~appels-au-repondeur~1

## Une fiche porte des notes datées

`mtest~notes-datees~1`

**Geste** — sur le contact d'essai, ajouter deux notes, dont une d'un jour passé ;
modifier l'une, supprimer l'autre. Partager la fiche en texte et en fichier.

**Critère** — la plus récente vient d'abord ; les notes tiennent à la réouverture ;
aucune ne figure dans ce qui est partagé, ni dans les comptes du contact.

Covers:
- req~notes-datees~1

## Un contact a sa sonnerie

`mtest~sonnerie-d-un-contact~1`

**Geste** — sur une fiche fictive au numéro d'un second téléphone, « Plus »,
« Sonnerie », en choisir une ; modifier la fiche, synchroniser ; appeler depuis
le second téléphone. Recommencer avec le silence, puis la sonnerie d'origine.

**Critère** — le choix de sonnerie, rouvert, montre celui qui a été fait ; le
téléphone le joue à l'appel, se tait avec le silence, et reprend sa sonnerie
d'origine à la fin.

Covers:
- req~sonnerie-d-un-contact~1
