# ADR-0024 — Lire les comptes du téléphone comme des sources

**Statut** : Accepté
**Date** : 2026-12-29
**Décideur** : Eric Lemesre — demande de ne rien ressaisir (D-2027-01-03), conception déléguée
**Portée** : phase (condition de réouverture : écrire dans ces comptes)

## Contexte

Relier un carnet demandait une adresse, un identifiant et un mot de passe,
alors que le téléphone porte déjà ces contacts, tenus à jour par
l'application de chaque compte (/e/, Google, DAVx⁵). Android n'autorise pas à
lire les mots de passe d'une autre application, mais la permission des contacts
donne à lire tous les contacts bruts, quel que soit leur compte.

## Décision

Chaque compte qui porte des contacts devient une **source d'import** du cœur,
aux réglages de l'ADR-0015 : lecture seule, suppressions ignorées. Elle se crée
seule à la première synchronisation qui suit l'accord de la permission, et le
stockage local avec elle ; l'import à la demande de l'ADR-0015 reste.

- **Écartés** : le compte de l'application, les messageries connues, et tout
  compte dont l'adaptateur n'envoie rien à un serveur.
- **Suivi** : à chaque synchronisation, un compte n'est relu que si le nombre,
  l'identifiant ou la version d'un de ses contacts bruts a changé.
- **Identifiants neufs** : l'identifiant d'un contact brut ne survit pas au
  retrait d'un compte ; une fiche dont la copie a disparu se rattache au
  contact de même contenu.
- **Refus** : retirer la source écarte le compte ; il reste proposé.
- **Carnet déjà relié directement** : un compte découvert ensuite est proposé,
  non repris, car ce peut être le même carnet.
- **Relations et groupes** se lisent aussi : une relation par le nom de la
  personne, comme dans une vCard d'Apple ; un groupe par son titre, sauf ceux
  du système.

## Alternatives écartées

### Demander les identifiants de chaque compte

L'état antérieur : une saisie par compte, que l'utilisateur juge rebutante. La
connexion directe reste offerte, pour un carnet absent du téléphone.

### Écrire dès maintenant dans ces comptes

L'application du compte enverrait nos modifications au serveur, sans mot de
passe. Mais les lignes de contact d'Android ne portent pas toute une vCard, et
une erreur partirait aussitôt sur le serveur : à étudier à part.

## Conséquences

- Ce que cela apporte : une première ouverture sans aucune saisie.
- Ce que cela coûte : une modification faite dans OmniContacts ne remonte pas
  vers ces comptes, et un contact supprimé dans un compte garde sa fiche.
- Ce que cela ferme : rien ; les groupes que l'application d'un compte
  n'inscrit pas dans Android restent inconnus.

## Vérification

- Tests : comptes retenus, relations et groupes, doublons identiques,
  identifiants neufs.
- Procédure sur l'appareil : `mtest~comptes-du-telephone-repris~1`.

## Références

- ADR-0010, ADR-0015, ADR-0016 ; D-2026-11-10, D-2027-01-03, D-2027-01-04.
- <https://developer.android.com/reference/android/provider/ContactsContract.RawContacts>
