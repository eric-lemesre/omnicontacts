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

## Balayer un contact

`req~balayage~1`
**Statut : approuvée**

Quand l'utilisateur balaie un contact de la liste, le système DOIT ouvrir
l'action qu'il a choisie pour ce sens : le composeur, un SMS, un e-mail, ou
rien.

Rationale:
D-2026-12-24. À l'origine, vers la droite on appelle et vers la gauche on
écrit, comme dans l'application de Samsung. L'appel passe par le composeur :
un geste raté n'appelle personne.

Critères d'acceptation :

- Étant donné un geste plus court que le tiers de la ligne, ou presque, quand
  il s'achève, alors la ligne revient en place et rien ne s'ouvre.
- Étant donné une personne à plusieurs numéros, quand elle est balayée, alors
  son moyen préféré l'emporte, sinon son premier numéro.
- Étant donné un lecteur d'écran, quand un contact est annoncé, alors les mêmes
  actions sont proposées sans geste.
- Étant donné un contact sans numéro, quand il est balayé pour l'appeler, alors
  un message le dit.

Covers:

- feat~agir-depuis-la-liste~1

Needs: impl, utest, mtest
