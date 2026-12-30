# ADR-0030 — Exporter et importer tous les contacts en vCard

**Statut** : Accepté
**Date** : 2026-12-30
**Décideur** : Eric Lemesre — réalisation demandée (D-2027-02-06), conception déléguée
**Portée** : phase (condition de réouverture : un format d'échange plus complet s'impose)

## Contexte

La sauvegarde chiffrée ne se relit que par l'application. Le lot 5 avait écarté
l'import de fichiers (D-2026-11-15, ADR-0017) ; D-2027-02-06 le demande, avec
l'export, sans perte.

## Décision

**Deux formats à l'export** : vCard 4.0, complet, où chaque lien désigne la fiche
par son identifiant ; vCard 3.0, pour les applications qui ne lisent que lui, où
un lien s'écrit par le nom et manque si ce nom n'est pas unique.

**Tout y est** : champs, groupes, liens, photo retenue ou, à défaut, celle que
montre le téléphone, clés publiques, et ce que les sources portent sans que le
cœur l'interprète. Ce que la vCard ne sait pas dire (messageries, notes et ordre
des moyens de contact, favori, rappels, rythme) va dans des propriétés
`X-OMNICONTACTS-…`, que l'application retire à la lecture et n'envoie à aucune
source.

**Un fichier importé est une source en lecture seule**, du nom du fichier, comme
les contacts locaux (ADR-0015) : détection des doublons, fusion, retrait possible.
Une carte portant l'identifiant d'une fiche présente la retrouve d'office. Ce que
la fiche porte déjà demeure ; la photo du fichier n'est retenue que pour une fiche
nouvelle, et une clé importée n'est jamais tenue pour vérifiée.

**Lecture tolérante** : la vCard 2.1, que des téléphones écrivent encore, est
traduite en 3.0 ; une carte abîmée est comptée et laissée de côté.

## Alternatives écartées

### Un export chiffré

La sauvegarde le fait déjà ; un fichier d'échange doit s'ouvrir ailleurs. L'écran
dit qu'il est lisible par tous.

### Créer des fiches sans source

Les propriétés non interprétées n'auraient plus de place, et l'import ne pourrait
plus être retiré.

## Conséquences

- Ce que cela apporte : partir ou arriver avec tous ses contacts.
- Ce que cela coûte : une source de plus par fichier importé.
- Ce que cela ferme : rien. Décisions, corbeille, photos non retenues et réglages
  restent à la sauvegarde.

## Vérification

- Tests unitaires : aller-retour d'un carnet qui use de tout, relecture de son
  propre export, propriétés inconnues, carte abîmée, vCard 2.1, portrait par défaut.
- Procédure sur l'appareil : `mtest~fichier-de-contacts-sur-l-appareil~1`.

## Références

- ADR-0011, ADR-0015, ADR-0017, ADR-0019 ; D-2026-11-15, D-2027-02-06.
- RFC 2426, RFC 6350 ; vCard 2.1 (versit, 1996).
