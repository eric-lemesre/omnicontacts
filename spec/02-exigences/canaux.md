# Exigences — domaine canaux de communication

**Statut : ACTIVE** — domaine acté le 2026-11-15 (D-2026-11-13) au lot 4,
rédigé depuis la spécification v0.1 (§ 11). Pas de contexte pro / perso
global : chaque fiche porte une préférence pro et une préférence perso
(OQ-005, tranchée le 2026-11-14). Canaux tenus au seul référentiel :
ADR-0014.

## Canaux rattachés à un identifiant de la fiche

`req~canaux-par-identifiant~1`
**Statut : approuvée**

Le système DOIT enregistrer chaque canal disponible d'une fiche (appel, SMS,
e-mail, WhatsApp, Signal, Telegram, Matrix…) rattaché à un identifiant de
cette fiche (numéro, adresse, pseudonyme).

Critères d'acceptation :

- Étant donné un canal Signal rattaché à un numéro, quand ce numéro est retiré
  de la fiche, alors le canal n'est plus disponible.

Covers:

- feat~canaux-preferes~1

Needs: impl, utest

## Préférences pro et perso par fiche

`req~classements-pro-perso~2`
**Statut : approuvée**

Le système DOIT tenir pour chaque fiche deux classements de ses canaux par
préférence, l'un pour les communications pro, l'autre pour les
communications perso ; si un seul est renseigné, il DOIT valoir pour les
deux.

Rationale:
Révision 2 (2026-11-14) : OQ-005 écarte tout contexte pro / perso global ;
la préférence est propre à chaque contact.

Critères d'acceptation :

- Étant donné une fiche dont seul le classement perso est renseigné, quand
  son canal préféré pour une communication pro est demandé, alors c'est le
  premier canal du classement perso.

Covers:

- feat~canaux-preferes~1

Needs: impl, utest

## Note libre par canal

`req~note-par-canal~1`
**Statut : approuvée**

Le système DOIT permettre d'attacher une note libre à chaque canal d'une
fiche.

Covers:

- feat~canaux-preferes~1

Needs: impl, utest

## Détection assistée des messageries

`req~detection-assistee-canaux~2`
**Statut : approuvée**

Quand une messagerie installée a déclaré dans Android un contact
correspondant à un identifiant d'une fiche, le système DOIT présenter le canal
correspondant à côté de cet identifiant, par l'icône de l'application
installée, et NE DOIT l'enregistrer dans la fiche qu'à la demande de
l'utilisateur.

Rationale:
Révision 2 (2026-12-28, D-2026-12-08) : une ligne « WhatsApp détecté pour… »
par numéro, avec « Ajouter » et « Ignorer », encombrait chaque fiche ; une
icône suffit à voir et à ouvrir la conversation.

Critères d'acceptation :

- Étant donné un numéro que WhatsApp et Signal connaissent, quand la fiche
  est affichée, alors leurs deux icônes figurent sur la ligne du numéro, sans
  texte ni confirmation.
- Étant donné un canal détecté, quand l'utilisateur ne demande rien, alors il
  n'entre ni dans les préférences ni dans le filtre par canal.

Covers:

- feat~canaux-preferes~1

Needs: impl, mtest

## Actions selon les préférences pro et perso

`req~actions-triees-par-preference~2`
**Statut : approuvée**

Quand une fiche est affichée, le système DOIT présenter un bouton d'action
par canal disponible, en distinguant le canal préféré pour une communication
pro et celui pour une communication perso, chaque bouton ouvrant
l'application concernée, sans dépendre d'aucun mode pro / perso global.

Rationale:
Révision 2 (2026-11-14) : OQ-005 — c'est l'utilisateur qui sait, à chaque
communication, si elle est pro ou perso.

Covers:

- feat~canaux-preferes~1

Needs: impl, mtest

## Numéro composé

`req~numero-compose~1`
**Statut : approuvée**

Quand l'utilisateur appelle ou écrit à un numéro, le système DOIT transmettre
sa forme internationale, quelle que soit la forme affichée ou saisie, sauf pour
un numéro court, transmis tel quel.

Rationale:
La forme internationale aboutit de n'importe quel pays : il n'est pas
nécessaire de connaître celui du réseau. Un numéro court n'existe que dans son
pays.

Critères d'acceptation :

- Étant donné « 06 39 98 00 00 », alors « +33639980000 » est transmis.
- Étant donné « 15 », « 112 » ou « 3949 », alors le numéro ne change pas.
- Étant donné un numéro suivi d'un poste, alors le poste ne s'y ajoute pas.

Covers:

- feat~canaux-preferes~1

Needs: impl, utest

## Filtrage par canal

`req~filtre-par-canal~1`
**Statut : approuvée**

Quand l'utilisateur filtre la liste par un canal, le système DOIT n'afficher
que les fiches qui disposent de ce canal.

Covers:

- feat~canaux-preferes~1

Needs: impl, utest

## Comptes sur les plateformes et réseaux

`req~identifiants-de-plateformes~1`
**Statut : approuvée**

Le système DOIT garder pour une fiche ses comptes sur Matrix, Discord,
LinkedIn, Facebook, Messenger, Instagram, X, Mastodon, Bluesky, Threads,
Snapchat, TikTok, YouTube, GitHub, GitLab, Threema ou toute plateforme nommée,
et ouvrir le profil d'un toucher.

Rationale:
D-2027-01-31. Le compte se saisit ou se tire de l'adresse du profil ; aucun
service n'est interrogé. Comme les messageries, il reste au référentiel
(ADR-0014).

Critères d'acceptation :

- Étant donné l'adresse d'un profil collée, alors seul le compte est enregistré.
- Étant donné un site de la fiche chez la plateforme choisie, alors son compte
  est proposé.
- Étant donné un compte que la plateforme n'ouvre par aucun lien, comme un nom
  Discord, quand l'utilisateur le touche, alors il est copié.
- Étant donné un compte fait de chiffres, alors il n'est pas traité comme un
  numéro de téléphone.

Covers:

- feat~canaux-preferes~1

Needs: impl, utest, mtest

## Assistant pour trouver un compte

`req~assistant-de-compte~2`
**Statut : approuvée**

Quand l'utilisateur ajoute le compte d'un contact, le système DOIT l'aider à le
trouver : chercher le nom sur la plateforme ou sur le web, ouvrir son
application, préparer un message qui demande le compte à la personne, coller le
lien ou le nom copié, essayer un compte déjà connu ailleurs, vérifier en ouvrant
le profil, et recevoir un profil partagé par une autre application.

Rationale:
D-2027-02-03, D-2027-02-05. L'identifiant est souvent invisible dans
l'application ; le lien du profil, lui, se copie ou se partage. Discord, Signal,
Telegram ou Matrix ne cherchent pas une personne par son nom à une adresse
publique : le plus sûr est de lui demander.

Critères d'acceptation :

- Étant donné une recherche proposée, alors le service qui recevra le nom est
  écrit avant le toucher ; un contact sans nom ne se cherche pas.
- Étant donné le profil d'une autre plateforme collé, alors c'est elle qui est
  choisie.
- Étant donné un profil partagé vers l'application, alors le dernier contact
  ouvert est proposé d'emblée.
- Étant donné une page qui n'est pas un profil, ou un salon, alors rien n'est
  enregistré.
- Étant donné une plateforme où la recherche ne trouve rien, alors elle n'est pas
  proposée.
- Étant donné la demande à la personne, alors rien ne part sans que l'utilisateur
  ait choisi l'application et envoyé lui-même le message.
- Étant donné un nom de compte Signal ou WhatsApp, alors ses chiffres ne sont pas
  pris pour un numéro.

Covers:

- feat~canaux-preferes~1

Needs: impl, utest, mtest

## Clés publiques OpenPGP

`req~cles-publiques-openpgp~1`
**Statut : approuvée**

Le système DOIT garder les clés publiques OpenPGP d'un contact, collées, lues
dans un fichier ou trouvées, en montrer l'empreinte, et ne tenir une clé pour
vérifiée que si l'utilisateur l'a dit.

Critères d'acceptation :

- Étant donné une clé privée, alors elle est refusée.
- Étant donné une clé vérifiée retrouvée, alors elle reste vérifiée ; étant
  donné une autre clé, alors elle est à vérifier.
- Étant donné une clé qui annonce sa révocation, alors l'écran le dit.
- Étant donné deux fiches réunies, une sauvegarde ou un retour de la
  corbeille, alors les clés suivent.

Covers:

- feat~cles-des-contacts~1

Needs: impl, utest, mtest

## Recherche de clés dans des annuaires

`req~recherche-de-cles~1`
**Statut : approuvée**

Le système DOIT chercher la clé d'un contact, à la seule demande de
l'utilisateur, dans les annuaires activés : domaine de l'adresse (WKD),
keys.openpgp.org, GitHub par le compte.

Critères d'acceptation :

- Étant donné une installation neuve, alors aucun annuaire n'est activé.
- Étant donné une recherche proposée, alors l'hôte qui la recevra est écrit.
- Étant donné une clé qui ne porte pas l'adresse cherchée, alors elle est
  écartée.

Covers:

- feat~cles-des-contacts~1

Needs: impl, utest, mtest

## Icône de clé sur le portrait

`req~icone-de-cle~1`
**Statut : approuvée**

Le système DOIT marquer d'une clé, au bord gauche du portrait, les contacts
dont il garde une clé utilisable : verte si l'utilisateur l'a vérifiée, grise
sinon.

Covers:

- feat~cles-des-contacts~1

Needs: impl, utest, mtest

## Clés expirées

`req~cles-expirees~1`
**Statut : approuvée**

Le système DOIT montrer la date de fin de validité qu'annonce une clé, et
distinguer sur le portrait un contact dont toutes les clés ont expiré.

Critères d'acceptation :

- Étant donné une clé prolongée, alors sa dernière attestation fait foi.
- Étant donné une attestation signée par une autre clé, alors elle est ignorée.
- Étant donné une clé expirée, alors l'écran invite à la chercher de nouveau.

Covers:

- feat~cles-des-contacts~1

Needs: impl, utest, mtest

## Clés dans les comptes

`req~cles-dans-les-comptes~1`
**Statut : approuvée**

Le système DOIT échanger les clés publiques avec les carnets CardDAV par la
propriété `KEY` : les lire toujours, les écrire seulement dans un carnet écrit
qui reçoit toute la fiche.

Rationale:
D-2027-02-06, ADR-0032. Les comptes du téléphone n'ont pas de place pour une clé.

Critères d'acceptation :

- Étant donné une clé ajoutée puis retirée ici, alors le carnet écrit suit.
- Étant donné une clé retirée du carnet, alors elle demeure ici.
- Étant donné une clé d'un format inconnu dans le carnet, alors elle y reste.
- Étant donné un carnet en lecture seule ou au partage réduit, alors il ne reçoit
  aucune clé.

Covers:

- feat~cles-des-contacts~1

Needs: impl, utest, mtest
