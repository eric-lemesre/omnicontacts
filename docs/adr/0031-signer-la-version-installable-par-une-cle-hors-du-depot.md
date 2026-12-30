# ADR-0031 — Signer la version installable par une clé hors du dépôt

**Statut** : Accepté
**Date** : 2026-12-30
**Décideur** : Eric Lemesre — réalisation demandée (D-2027-02-06), conception déléguée
**Portée** : durable (condition de réouverture : publication dans un magasin qui impose sa propre signature)

## Contexte

Le téléphone porte une version de débogage : qui le branche déverrouillé peut lire
la base de l'application, et sa clé de signature est celle, jetable, du poste.
Android n'accepte une mise à jour que de la même clé ; en changer oblige sinon à
désinstaller, donc à tout perdre.

## Décision

**Une clé propre**, RSA 4096, créée une fois par `sh tools/android.sh cle` sur le
poste du responsable, dans `~/.config/omnicontacts/signature`, avec un mot de passe
tiré au sort. Ni la clé ni le mot de passe n'entrent dans le dépôt, la CI ou un
journal. Le script refuse de remplacer une clé.

**Une lignée** (signature v3) relie la clé de débogage du poste à la clé neuve : la
version signée s'installe par-dessus celle du téléphone, qui garde ses données.
L'ancienne clé n'y conserve aucun autre droit ; revenir à une version de débogage
demande donc de désinstaller.

**Une livraison** se fait par `sh tools/android.sh livraison` : version non
débogable, signée, vérifiée, avec son empreinte SHA-256, dans `build/livraison`.

**Sans réduction du code** : R8 demanderait des règles pour JNA et UniFFI, pour un
gain faible devant la bibliothèque native.

## Alternatives écartées

### Signer dans la CI

La clé serait confiée à un tiers, pour un seul responsable qui livre de son poste.

### Garder la clé de débogage

Son mot de passe est public et la version reste débogable.

### Mise à jour depuis l'application

Elle demanderait le droit d'installer des applications ; un magasin ou un outil de
suivi des versions publiées le fait déjà.

## Conséquences

- Ce que cela apporte : une version qui s'installe et se met à jour comme une autre,
  et dont les données ne se lisent plus par câble.
- Ce que cela coûte : une clé à garder en lieu sûr ; perdue, plus aucune mise à jour.
  Les relevés faits par câble dans la base ne sont plus possibles sur le téléphone.
- Ce que cela ferme : le retour à une version de débogage sans désinstaller.

## Vérification

- `tools/android-signature-test.sh` : livraison sans clé refusée, création manquée
  sans trace, clé en place intacte.
- Le script refuse une version débogable ou une signature qui ne se vérifie pas.
- Procédure sur l'appareil : `mtest~version-signee-sur-l-appareil~1`.

## Références

- ADR-0009, ADR-0010, ADR-0020 ; D-2027-02-06.
- <https://source.android.com/docs/security/features/apksigning/v3>
