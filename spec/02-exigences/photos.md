# Exigences — domaine photos

**Statut : ACTIVE** — domaine acté le 2026-12-29 (D-2026-12-28) au lot 6, en
commençant par les photos ajoutées à la main, puis étendu aux fournisseurs en
ligne (D-2026-12-30).

## Fournisseurs désactivés par défaut

`req~fournisseurs-desactives-par-defaut~1`
**Statut : approuvée**

Le système DOIT tenir chaque fournisseur de photos (Gravatar, Libravatar,
Mastodon, Bluesky, GitHub, GitLab) désactivé tant que l'utilisateur ne l'a pas
activé, un par un.

Rationale:
Telegram et Matrix sont écartés : ils exigent un compte (ADR-0023).

Covers:

- feat~photos-maitrisees~1

Needs: impl, utest

## Aucune requête à l'insu de l'utilisateur

`req~recuperation-a-la-demande~1`
**Statut : approuvée**

Si aucune récupération de photos n'a été lancée par l'utilisateur, alors le
système NE DOIT émettre aucune requête vers un fournisseur de photos.

Rationale:
Principe 4 (§ 2) : interroger un service tiers lui révèle l'identité des
contacts (e-mail haché, pseudonyme).

Critères d'acceptation :

- Étant donné des fournisseurs activés, quand une synchronisation complète
  des sources s'exécute, alors aucune requête n'est émise vers eux.
- Étant donné une récupération auprès d'un fournisseur, quand il renvoie vers
  un autre service, alors ce service n'est pas interrogé.

Covers:

- feat~photos-maitrisees~1

Needs: impl, utest

## Périmètre et fournisseurs choisis à chaque lancement

`req~lancement-recuperation~1`
**Statut : approuvée**

Quand l'utilisateur lance une récupération de photos, le système DOIT lui
faire choisir le périmètre (une fiche, un groupe, tous les contacts) et les
fournisseurs interrogés, parmi ceux activés, en annonçant le nombre de demandes
à faire et les serveurs à qui elles partent.

Covers:

- feat~photos-maitrisees~1

Needs: impl, utest, mtest

## Récupération par lot en tâche de fond, puis revue

`req~revue-des-photos-recuperees~1`
**Statut : approuvée**

Quand une récupération porte sur plusieurs fiches, le système DOIT l'exécuter
en tâche de fond avec sa progression, puis présenter les photos trouvées en
revue, à valider fiche par fiche ou en lot. Une photo déjà retenue NE DOIT PAS
être remplacée sans que l'utilisateur coche la nouvelle.

Covers:

- feat~photos-maitrisees~1

Needs: impl, utest, mtest

## Photos candidates, une seule retenue

`req~photos-candidates~1`
**Statut : approuvée**

Le système DOIT conserver pour une fiche plusieurs photos candidates, chacune
avec sa provenance et sa date, dont une au plus est retenue. Sans photo
retenue, le portrait reste celui du téléphone.

Critères d'acceptation :

- Étant donné deux candidates, quand la seconde est retenue, alors la
  première reste candidate et n'est plus retenue.
- Étant donné une fiche supprimée puis restaurée, alors ses photos reviennent
  avec elle.

Covers:

- feat~photos-maitrisees~1

Needs: impl, utest

## Photo retenue poussée redimensionnée

`req~photo-poussee-redimensionnee~1`
**Statut : approuvée**

Quand une photo est retenue, le système DOIT l'écrire vers les sources en
écriture et vers Android, en un carré d'au plus 512 points de côté, que toutes
acceptent (ADR-0021).

Critères d'acceptation :

- Étant donné une copie qui portait une autre photo, quand la source se
  synchronise, alors la photo retenue la remplace, une seule fois.
- Étant donné qu'aucune photo n'est plus retenue, alors la source garde la
  dernière reçue.

Covers:

- feat~photos-maitrisees~1

Needs: impl, utest

## Photo ajoutée à la main

`req~photo-manuelle~2`
**Statut : approuvée**

Le système DOIT permettre d'ajouter une photo candidate par prise de vue, par
choix dans la galerie ou par partage d'une image vers l'application, et de la
recadrer. Une image partagée DOIT proposer d'emblée le contact que nomme le
texte qui l'accompagne, à défaut le dernier ouvert ; l'utilisateur choisit.

Rationale:
Seul recours pour les services fermés (Facebook, Instagram, LinkedIn, X,
WhatsApp, Signal) (§ 9.1), sans aucune collecte automatisée (D-2026-11-14).

Covers:

- feat~photos-maitrisees~1

Needs: impl, utest, mtest

## Liens vers les services de photos

`req~liens-vers-les-services-de-photos~2`
**Statut : approuvée**

Quand l'utilisateur cherche la photo d'un contact, le système DOIT proposer
d'ouvrir son profil, à défaut la recherche de son nom, chez LinkedIn, Facebook
et Google Photos, au besoin dans le navigateur, et d'ouvrir les photothèques
installées, sans rien y lire.

Rationale:
D-2027-01-30. L'image revient par le partage (`req~photo-manuelle~2`) : c'est la
part d'OQ-010 qui ne demande ni compte ni mot de passe. D-2027-02-05 :
l'application de LinkedIn ne laisse pas partager une photo de profil.

Critères d'acceptation :

- Étant donné une fiche qui porte l'adresse d'un profil, alors c'est lui qui
  s'ouvre, et non la recherche.
- Étant donné un contact sans nom, alors ni son adresse ni son numéro ne part
  dans une recherche.
- Étant donné une adresse qui imite celle d'un service, alors elle n'est pas
  prise pour un profil.
- Étant donné l'application de LinkedIn ou de Facebook installée, alors le
  navigateur est proposé aussi, et c'est lui qui s'ouvre.

Covers:

- feat~photos-maitrisees~1

Needs: impl, utest, mtest

## Photos manquantes en série

`req~photos-manquantes-en-serie~1`
**Statut : approuvée**

Le système DOIT proposer un à un les contacts sans photo, les proches et les
favoris d'abord, ouvrir le service choisi, et présenter au cadrage l'image
partagée ensuite, pour ce contact, sans redemander à qui elle est.

Rationale:
D-2027-02-01. Services fermés à la lecture automatique : le geste reste à
l'utilisateur, mais il se réduit à ouvrir, partager et cadrer.

Critères d'acceptation :

- Étant donné une image partagée dans la demi-heure, alors le cadrage nomme le
  contact attendu et permet d'en choisir un autre.
- Étant donné la photo enregistrée, alors le contact suivant est proposé.
- Étant donné un contact passé, alors il n'est plus proposé tant que
  l'utilisateur ne reprend pas ceux qu'il a passés.

Covers:

- feat~photos-maitrisees~1

Needs: impl, utest, mtest

## Visages nommés d'Immich

`req~visages-d-immich~1`
**Statut : approuvée**

Le système DOIT, une fois reliée la photothèque Immich de l'utilisateur, en lire
à sa demande les personnes nommées, proposer leur visage aux contacts sans photo
de même nom, et laisser choisir le contact pour les autres.

Critères d'acceptation :

- Étant donné une installation neuve, alors aucun serveur n'est interrogé.
- Étant donné la clé d'accès, alors elle est chiffrée sur le téléphone et
  s'efface à la demande.
- Étant donné un prénom seul ou un homonyme, alors rien n'est rapproché d'office.
- Étant donné un visage proposé, alors il n'est retenu qu'après revue.
- Étant donné une adresse en clair hors du réseau local, alors elle est refusée.

Covers:

- feat~photos-maitrisees~1

Needs: impl, utest, mtest

## Assistants pour Immich, Google Photos et LinkedIn

`req~assistants-de-services~1`
**Statut : approuvée**

Le système DOIT conduire l'utilisateur pas à pas pour chacun de ces services :
ouvrir la bonne page, dire quoi y faire, puis reprendre la main.

Rationale:
D-2027-02-04. Sans guide, trouver une clé ou un fichier décourage.

Critères d'acceptation :

- Étant donné Immich, alors la page des clés du serveur saisi s'ouvre d'un toucher.
- Étant donné Google Photos ou LinkedIn, alors aucun identifiant de développeur
  n'est demandé.

Covers:

- feat~photos-maitrisees~1

Needs: impl, utest, mtest

## Profils des relations LinkedIn

`req~relations-de-linkedin~1`
**Statut : approuvée**

Le système DOIT lire le fichier des relations que LinkedIn remet à l'utilisateur,
et proposer d'ajouter leur profil aux contacts de même nom.

Critères d'acceptation :

- Étant donné l'archive ou le fichier seul, alors il est lu sur le téléphone sans
  aucune demande à LinkedIn.
- Étant donné les contacts reconnus, alors ils sont montrés avant tout ajout.
- Étant donné un homonyme ou un nom inconnu, alors rien n'est ajouté.

Covers:

- feat~photos-maitrisees~1

Needs: impl, utest, mtest
