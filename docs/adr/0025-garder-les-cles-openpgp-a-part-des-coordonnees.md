# ADR-0025 — Garder les clés OpenPGP à part des coordonnées

**Statut** : Accepté
**Date** : 2026-12-30
**Décideur** : Eric Lemesre — seul (porteur), D-2027-02-02 au registre
**Portée** : durable

## Contexte

Une clé publique permet d'écrire à quelqu'un en secret, à condition d'être la
bonne. Les annuaires publics en donnent, sans garantir à qui elles sont. Les
vCard ont une propriété `KEY` pour les porter.

## Décision

OpenPGP est le seul format admis pour commencer. L'application lit la structure
de la clé elle-même : empreinte (versions 4 et 6), identités, date, révocation
annoncée. **Elle ne vérifie aucune signature et ne chiffre rien** : l'écran le
traduit par « trouvée » ou « vérifiée », ce dernier mot n'étant dit que par
l'utilisateur.

Les clés se gardent dans leur propre table, avec leur provenance et leur
vérification, comme les photos.

Trois annuaires, éteints à l'origine et interrogés contact par contact :

| Annuaire | Ce qui part | Règle |
| --- | --- | --- |
| Domaine de l'adresse (WKD) | adresse e-mail | sous-domaine `openpgpkey` d'abord, domaine s'il n'existe pas |
| keys.openpgp.org | adresse e-mail | adresses confirmées ; une demande par minute au-delà d'une réserve de cinquante |
| GitHub | nom du compte | `github.com/<compte>.gpg` |

Une clé donnée pour une adresse qu'elle ne porte pas est écartée. Les règles de
l'ADR-0023 valent : HTTPS seul, aucune redirection suivie, aucune machine du
réseau local.

## Alternatives écartées

### Une bibliothèque OpenPGP complète

Elle saurait vérifier les signatures, au prix de beaucoup de code embarqué pour
un usage qui revient à l'outil de chiffrement.

### Porter dès maintenant la clé dans `KEY`

Elle partirait vers chaque fournisseur de contacts. L'écriture vers eux se règle
compte par compte (D-2027-01-19) ; la clé suivra ce réglage quand il existera.

### Chercher pour tous les contacts d'un coup

Ce serait livrer son carnet d'adresses à un annuaire.

## Conséquences

- Ce que cela apporte : les clés à portée de main, et une distinction honnête
  entre trouvée et vérifiée.
- Ce que cela coûte : une clé expirée ne se signale pas encore ; un domaine qui
  redirige son annuaire n'est pas suivi ; une clé `KEY` déjà présente dans une
  vCard y reste, sans paraître à l'écran.
- Ce qui reste possible : SSH et S/MIME, l'échange par `KEY`.

## Vérification

- Tests : empreinte comparée à celle de GnuPG, empreinte d'adresse comparée à
  l'exemple du protocole WKD, clé privée ou tronquée refusée, limite respectée.
- Procédure sur l'appareil : `mtest~cles-publiques-sur-l-appareil~1`.

## Références

- ADR-0021, ADR-0023 ; OQ-011 ; RFC 9580
