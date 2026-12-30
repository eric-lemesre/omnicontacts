# OmniContacts

Application Android de gestion unifiée des contacts, avec un cœur métier écrit
en Rust.

[English summary](README.en.md)

## Principe

Un référentiel maître unique contient les contacts, gérés comme un seul bloc.
Les sources (CardDAV, Google, SIM, stockage local…) ne sont que des cibles de
synchronisation. Toute divergence non triviale est soumise à l'utilisateur.

## Spécification

- [Spécification v0.1](spec/01-besoins/sources/2026-11-14-specification-v0.1.md)
  (2026-11-14) — document source, conservé tel quel.
- Découpée en [besoins](spec/01-besoins/besoins.md), en
  [exigences EARS](spec/02-exigences/README.md) par domaine (approuvées lot
  par lot, à l'ouverture de chaque lot), en [décisions](docs/adr/README.md) et en
  [questions ouvertes](spec/open-questions.md).

## Méthode

Projet instancié depuis le gabarit
[alm-forge](https://github.com/eric-lemesre/alm-forge) : exigences tracées du
besoin aux tests par OpenFastTrace, décisions en ADR, portes vérifiées en
local et en CI.

- Méthode : `docs/methode/` — contrat de travail : `AGENTS.md`.
- Façade : [just](https://just.systems/) (`just` liste les recettes) ; chaque
  recette délègue à `tools/*.sh`, appelable directement.
- Accueil après clone : `just setup` (dépendances, hooks, état des portes).
- Avant de proposer : `just ci` (ou `sh tools/ci.sh`).

## État

**Application Android utilisable**, en version 0 : le format de la base et les
écrans changent encore. Le [journal](CHANGELOG.md) dit ce que chaque version
apporte, la [feuille de route](docs/todo/README.md) ce qui reste.

## Construire et installer

| Commande | Effet |
| --- | --- |
| `sh tools/android.sh cle` | crée, une seule fois, la clé de signature, hors du dépôt |
| `sh tools/android.sh livraison` | construit et signe l'application dans `build/livraison` |

La clé se garde en lieu sûr, avec son mot de passe : perdue, plus aucune mise à
jour ne s'installe. L'APK s'installe par-dessus une version de débogage du même
poste sans effacer les données
([ADR-0031](docs/adr/0031-signer-la-version-installable-par-une-cle-hors-du-depot.md)).

## Structure

| Chemin | Contenu |
| --- | --- |
| `crates/core/` | `omnicontacts-core` : modèle, stockage, fusion, décisions |
| `crates/` | aussi `carddav`, `fournisseurs` (services en ligne) et `ffi` (pont Kotlin) |
| `android/` | Application Android (Kotlin, Compose) |
| `spec/` | Besoins, exigences, questions ouvertes |
| `docs/` | Méthode, ADR, registre des décisions, audit, revues |
| `tools/` | Portes qualité (scripts POSIX) — point d'entrée `ci.sh` |
| `rust-toolchain.toml` | Chaîne Rust épinglée (version exacte) |

## Licence

[GPL-3.0-or-later](LICENSE). Porteur : Eric Lemesre.
