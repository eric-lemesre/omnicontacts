# ADR-0022 — Calculer les codes QR avec qrcodegen

**Statut** : Accepté
**Date** : 2026-12-29
**Décideur** : Eric Lemesre — seul (porteur), D-2026-12-29 au registre
**Portée** : durable

## Contexte

Une fiche se partage par un code QR montré à l'écran. Calculer un code (choix de
la taille, correction d'erreurs, masques) demande une bibliothèque : l'écrire
serait long et facile à fausser. Android n'en fournit pas.

## Décision

Le pont Rust calcule le code avec **`qrcodegen`** (Project Nayuki, licence MIT,
sans dépendance) et rend ses cases ; l'application les dessine elle-même.

L'application ne **lit** pas de code : l'appareil photo du téléphone le fait et
propose d'ajouter le contact, sans autorisation de plus pour OmniContacts.

## Alternatives écartées

### ZXing

La référence sur Android, lecteur compris, mais une bibliothèque Java
entière pour une seule fonction.

### qrcode ou fast_qr

Plus actives, avec des rendus d'images dont l'application n'a pas l'usage et
davantage de dépendances.

## Conséquences

- Ce que cela apporte : un seul petit module, éprouvé, testé avec le reste.
- Ce que cela coûte : la version 1.8 date de 2022 ; la norme n'ayant pas bougé,
  c'est acceptable, et le module se remplace sans toucher aux écrans.
- Ce que cela ferme : rien ; une lecture intégrée reste possible.

## Vérification

- Tests du pont : code carré et repères, texte trop long refusé.
- Test de l'application : cases réunies en traits.
- Procédure sur l'appareil : `mtest~scanner-un-code-qr~1`.

## Références

- ADR-0006 ; ToDo-0007 ; <https://www.nayuki.io/page/qr-code-generator-library>
