# ADR-0021 — Garder les photos en carrés JPEG de 512 points dans la base

**Statut** : Accepté
**Date** : 2026-12-29
**Décideur** : Eric Lemesre — seul (porteur), D-2026-11-14 et D-2026-12-28 au registre
**Portée** : durable

## Contexte

Une fiche garde plusieurs photos candidates, dont une retenue, écrite vers
Android et les sources. Il faut choisir leur forme, leur place, et qui les
prépare. Les services fermés (Facebook, Instagram, WhatsApp…) n'offrent pas
d'accès : leurs photos n'arrivent que par un partage de l'utilisateur.

## Décision

L'application cadre l'image et la réduit à l'**ajout**, en **JPEG carré d'au
plus 512 points**, avec les seuls composants d'Android. L'original n'est pas
gardé, ni ses métadonnées, dont le lieu de prise de vue.

Le cœur garde les candidates dans la **base**, dans une table à part dont seules
les nouvelles images s'écrivent. Il n'ouvre pas les images : il vérifie
seulement qu'il reçoit un JPEG d'au plus 512 Kio.

La photo retenue remplace la propriété `PHOTO` des copies. Chaque lien retient
la dernière écrite : une source qui la recompresse ne provoque pas d'aller et
retour sans fin.

Une image partagée est copiée dans un dossier de travail du cache, vidé après
usage. Seul un contenu prêté par une autre application est accepté.

## Alternatives écartées

### Garder l'original et réduire à l'envoi

On pourrait recadrer plus tard, mais la base et chaque sauvegarde
grossiraient de plusieurs mégaoctets par photo.

### Ranger les images en fichiers, hors de la base

La base resterait légère, mais la sauvegarde, la restauration et la corbeille
auraient deux choses à tenir d'accord.

### Une bibliothèque de recadrage

Plus riche (rotation, filtres), pour un geste que quelques lignes couvrent.

## Conséquences

- Ce que cela apporte : une seule forme pour Android, les carnets 3.0 et 4.0 et
  la sauvegarde ; aucune dépendance Android ajoutée.
- Ce que cela coûte : quelques dizaines de kilo-octets par photo dans la base ;
  un nouveau cadrage demande de reprendre l'image d'origine. Le cœur dépend
  directement de `base64`, déjà présent dans l'arbre des dépendances.
- À surveiller : la dernière carte connue de chaque source, photo comprise,
  reste réécrite à chaque enregistrement, comme pour toute photo déjà reçue.
- Ce que cela ferme : aucune photo plus grande que 512 points.

## Vérification

- Tests du cœur : refus d'un autre format ou d'une image trop lourde,
  enregistrement, corbeille, une seule écriture par source, cartes 3.0 et 4.0.
- Tests de l'application : cadrage, contact proposé.
- Procédure sur l'appareil : `mtest~photo-ajoutee-a-la-main~1`.

## Références

- ADR-0019 (sauvegarde) ; D-2026-11-14 ; ToDo-0007.
