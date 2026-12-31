# ADR-0020 — Identifier l'application par fr.lemesre.omnicontacts

**Statut** : Accepté
**Date** : 2026-12-29
**Décideur** : Eric Lemesre — seul (porteur), D-2026-12-19 et D-2026-12-23 au registre
**Portée** : durable

## Contexte

L'application s'appelle OmniContacts (OQ-007), mais Android la connaît encore
par l'identifiant de travail `fr.lemesre.unicontacts`, comme son compte et le
retour d'autorisation de Google. Un identifiant publié ne change plus : il
faut le fixer avant toute publication. Pour Android, un autre identifiant est
une autre application, qui n'hérite d'aucune donnée.

## Décision

L'identifiant de l'application, le type de son compte et le schéma du retour
d'autorisation deviennent **`fr.lemesre.omnicontacts`** ; le compte porte le
nom « OmniContacts ». Pour le retour de Google, cette décision prévaut sur
l'adresse citée par l'ADR-0017.

Les données passent par la **sauvegarde chiffrée** (ADR-0019) : sauvegarder
dans l'ancienne application, restaurer dans la nouvelle, ressaisir les mots de
passe des sources, puis désinstaller l'ancienne.

Depuis la 0.15, une archive porte l'identifiant du **téléphone** (`ANDROID_ID`,
le même pour toutes les applications d'un signataire), et non celui de
l'installation : sur le même appareil, les fiches de la SIM et du stockage
local gardent leur lien. Il ne sort que dans l'archive chiffrée.

Le dépôt, les crates et l'espace de noms du code gardent `unicontacts`, qui ne
se voit pas : les renommer est une décision à part.

## Alternatives écartées

### Garder l'identifiant de travail

Rien à transférer, mais il serait public et définitif à la première
publication, sous un nom que porte déjà une autre application.

### Transférer d'une application à l'autre par un fournisseur de contenu

Le transfert serait automatique, au prix d'une porte vers toutes les données,
à tenir pour un seul usage ; la sauvegarde existe et a ses contrôles.

## Conséquences

- Ce que cela apporte : une identité définitive, conforme au nom affiché.
- Ce que cela coûte : une installation et une restauration à faire une fois ;
  les raccourcis d'accueil sont à refaire ; tout client Google créé pour
  l'ancien identifiant est à refaire.
- Ce que cela ferme : aucune mise à jour directe depuis la 0.15.

## Vérification

- Construction Android : identifiant de l'APK, type de compte identique dans
  l'authentificateur, l'adaptateur de synchronisation et le code.
- Tests du cœur : adresse de retour de l'autorisation Google.
- Procédure sur l'appareil : `mtest~passage-a-omnicontacts~1`.

## Références

- ADR-0004, ADR-0017, ADR-0019 ; OQ-007 ; ToDo-0008.
- <https://developer.android.com/build/configure-app-module#set-application-id>
