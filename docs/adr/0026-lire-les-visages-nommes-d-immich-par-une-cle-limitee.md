# ADR-0026 — Lire les visages nommés d'Immich par une clé limitée

**Statut** : Accepté
**Date** : 2026-12-30
**Décideur** : Eric Lemesre — seul (porteur), D-2027-02-01 au registre
**Portée** : durable

## Contexte

L'ADR-0023 s'en tient aux services sans compte. Immich est la photothèque de
l'utilisateur, sur son propre serveur : il y a déjà nommé les visages. Son API
les donne à qui présente une clé.

## Décision

L'utilisateur saisit l'adresse de son serveur et une clé d'API qu'il crée avec
**la seule permission `person.read`**. Elle est chiffrée par le coffre de
l'ADR-0010, envoyée dans le seul en-tête `x-api-key`, et ne suit aucune
redirection.

Deux appels servent : `GET /api/people`, page par page, et
`GET /api/people/{id}/thumbnail`. Le rapprochement se fait sur le téléphone ;
aucun nom de contact n'est envoyé. Les visages rejoignent la revue commune.

`http://` est admis pour une machine du réseau local seulement : c'est ainsi
qu'Immich s'installe, et l'écran dit que la clé y circule en clair.

## Alternatives écartées

### Se connecter par adresse et mot de passe

Ils ouvriraient toute la photothèque.

### Reprendre la session de l'application Immich

Android l'interdit, à raison.

### Rapprocher aussi les prénoms seuls

Trop d'erreurs ; ces personnes se rattachent d'un toucher.

## Conséquences

- Ce que cela apporte : des portraits que l'utilisateur a déjà triés.
- Ce que cela coûte : l'API a été lue sur la branche de développement d'Immich,
  le 2026-12-30, et reste à éprouver sur un vrai serveur ; un certificat signé
  par l'utilisateur lui-même est refusé.
- Ce qui reste possible : la même revue pour Synology Photos.

## Vérification

- Tests sur un serveur local : pages, personnes cachées ou sans nom, clé refusée,
  redirection, adresses admises, clé absente des journaux.
- Test de rapprochement : homonymes et prénoms seuls.
- Procédure sur l'appareil : `mtest~immich-sur-l-appareil~1`.

## Références

- ADR-0010, ADR-0021, ADR-0023 ; OQ-010
