# Exigences — domaine liste

**Statut : ACTIVE** — domaine acté le 2026-12-29 (D-2026-12-24) au lot 8 :
retrouver une personne et agir pour elle sans ouvrir sa fiche.

## Favoris

`req~favoris~1`
**Statut : approuvée**

Quand l'utilisateur ajoute une fiche à ses favoris, le système DOIT la
montrer dans une section « Favoris », en tête de la liste des contacts, jusqu'à
ce qu'il l'en retire.

Rationale:
D-2026-12-20, D-2026-12-24. Les « Proches » viennent des relations de la fiche
« moi » ; un favori se choisit, sans rien dire de la relation. Il reste au
référentiel : aucune source ne le reçoit.

Critères d'acceptation :

- Étant donné une fiche favorite, quand la liste s'affiche, alors la fiche
  figure sous « Favoris », avant « Proches », et reste à son initiale.
- Étant donné une fiche favorite supprimée, quand elle est restaurée depuis la
  corbeille, alors elle est de nouveau favorite.
- Étant donné deux fiches réunies dont une favorite, alors la fiche réunie est
  favorite.

Covers:

- feat~agir-depuis-la-liste~1

Needs: impl, utest, mtest
