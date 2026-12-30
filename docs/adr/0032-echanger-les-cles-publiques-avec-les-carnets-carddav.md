# ADR-0032 — Échanger les clés publiques avec les carnets CardDAV

**Statut** : Accepté
**Date** : 2026-12-30
**Décideur** : Eric Lemesre — réalisation demandée (D-2027-02-06), conception déléguée
**Portée** : durable

## Contexte

L'ADR-0025 gardait les clés dans l'application, en attendant que l'écriture vers
les fournisseurs se règle compte par compte. C'est fait (ADR-0027).

## Décision

Une clé voyage dans la propriété `KEY` de la vCard. Elle se lit dans tout carnet
CardDAV lu ; elle ne s'écrit que dans un carnet écrit **et** qui reçoit toute la
fiche, comme la photo.

Chaque lien garde la trace des clés communes à la fiche et à sa copie. Elle permet
de distinguer un ajout d'un retrait :

| Situation | Effet |
| --- | --- |
| Ajoutée ici | part vers le carnet |
| Retirée ou remplacée ici | retirée du carnet |
| Ajoutée dans le carnet | lue, « à vérifier » |
| Retirée du carnet | gardée ici, non renvoyée |
| Illisible par l'application | laissée où elle est |

De deux copies d'une clé, celle dont l'attestation est la plus récente l'emporte ;
une révocation l'emporte toujours.

## Alternatives écartées

### Un réglage de partage propre aux clés

Une clé publique est faite pour circuler ; un réglage de plus par carnet
alourdirait l'écran pour un cas rare.

### Écrire aussi dans les comptes du téléphone

Android n'a pas de ligne pour une clé ; une ligne propre à l'application ne
partirait pas vers le fournisseur.

## Conséquences

- Ce que cela apporte : une clé trouvée une fois suit la personne d'un appareil à
  l'autre.
- Ce que cela coûte : la base passe au schéma 13 ; les comptes Google et Murena
  suivis par le téléphone ne reçoivent pas les clés, seul un accès CardDAV le fait.

## Vérification

- Tests : ajout, retrait, silence au passage suivant, clé inconnue laissée, carnet
  en lecture seule ou au partage réduit sans envoi, base relue à l'identique.
- Procédure sur l'appareil : `mtest~cles-echangees-sur-l-appareil~1`.

## Références

- ADR-0021, ADR-0025, ADR-0027 ; RFC 6350, § 6.8.1 ; RFC 9580, § 5.2.3.13.
