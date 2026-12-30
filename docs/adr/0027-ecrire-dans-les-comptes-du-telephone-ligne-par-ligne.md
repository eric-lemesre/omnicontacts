# ADR-0027 — Écrire dans les comptes du téléphone, ligne par ligne

**Statut** : Accepté
**Date** : 2026-12-30
**Décideur** : Eric Lemesre — option C de l'OQ-009 (D-2027-01-19), réalisation demandée (D-2027-02-06), conception déléguée
**Portée** : phase (condition de réouverture : écrire les relations ou les photos dans ces comptes)

## Contexte

Les comptes du téléphone (Google, Murena, DAVx⁵…) se lisent sans mot de passe
(ADR-0024), mais une modification faite dans OmniContacts n'y remonte pas. Une
écriture dans les contacts d'Android est envoyée au serveur par l'application du
compte : une erreur partirait donc aussitôt. Ces contacts portent aussi des
lignes que le cœur ne connaît pas (photo, prononciation, champs du compte), et
ne savent dire une relation que par un nom.

## Décision

**Éteinte à l'origine**, l'écriture s'allume compte par compte. Allumée, elle ne
vaut que pour les contacts que l'utilisateur désigne ; l'étendre à tous montre
d'abord combien de contacts et quels champs changeraient.

**Partage** : chaque source porte les champs qu'elle reçoit par défaut, et le
lien d'une fiche vers une source peut porter les siens. Le moteur traite un champ
non partagé comme celui d'une source en lecture seule. Cela vaut aussi pour les
carnets CardDAV, qui partagent toute la fiche par défaut. Les relations, les
photos et les clés publiques ne partent jamais vers un compte du téléphone.

**Deux temps** : le compte est d'abord relu, sans rien lui préparer ; l'envoi se
prépare ensuite. Ce que le compte a changé entre-temps est ainsi repris, ou
soumis à décision, avant toute écriture.

**Ligne par ligne** : le cœur rend les seules valeurs à ajouter, à remplacer ou à
retirer. Android retrouve la ligne de chacune en la relisant comme à l'import, et
laisse les autres intactes.

**Un lot par contact**, qui vérifie d'abord la version du contact relevée avant la
lecture : s'il a changé, tout le lot est refusé et l'écriture repart au tour
suivant. Une ligne qu'Android protège fait de même échouer le lot.

**Suppressions** : un contact n'est supprimé d'un compte que si l'utilisateur l'en
retire, ou l'y coche en supprimant la fiche. Une disparition dans le compte
détache la fiche sans la toucher, comme dans l'ADR-0024.

Cet ADR complète l'ADR-0024 : la lecture seule reste l'état d'origine.

## Alternatives écartées

### Remplacer toutes les lignes du contact

Plus simple, comme pour le compte d'OmniContacts, mais ce que le cœur ne connaît
pas serait effacé, puis supprimé du serveur.

### Se présenter comme l'application du compte

Écrire en « adaptateur de synchronisation » d'un autre compte ne marquerait pas
le contact comme modifié : rien ne partirait vers le serveur.

### Allumer pour tous les contacts d'un coup

Les fiches réunissent plusieurs comptes : le premier envoi verserait dans l'un ce
qui vient des autres, sans que l'utilisateur l'ait vu.

## Conséquences

- Ce que cela apporte : une modification remonte vers le compte sans identifiant ;
  un contact s'ajoute à un compte ou s'en retire depuis ses origines.
- Ce que cela coûte : un compte écrit est relu en entier à chaque
  synchronisation ; le schéma de la base passe en version 11.
- Ce que cela ferme : rien.

## Vérification

- Tests du cœur : compte éteint, contact non désigné, champ non partagé, envoi
  refusé puis repris, compte modifié entre-temps, aperçu sans effet.
- Tests JVM : lignes changées, et relecture à l'identique d'un contact créé.
- Procédure sur l'appareil, sur un contact fictif :
  `mtest~ecriture-vers-un-compte-du-telephone~1`.

## Références

- ADR-0004, ADR-0015, ADR-0024 ; OQ-009 ; D-2027-01-19, D-2027-02-06.
- <https://developer.android.com/reference/android/provider/ContactsContract.RawContacts>
