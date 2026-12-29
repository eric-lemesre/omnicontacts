# ToDo-0008 — Lot 7 : sauvegarde et corbeille

**Statut : 🚧 en cours**

Protéger les données avant d'écrire vers les carnets en ligne et avant de
changer l'identifiant de l'application (D-2026-12-19, D-2026-12-20).

## Reste à faire

- Sauvegarde et restauration : réalisées (D-2026-12-21, ADR-0019) ; reste à
  vérifier sur le Fairphone.
- Corbeille de 30 jours : une fiche supprimée se restaure, y compris quand la
  suppression est déjà partie vers une source ; bouton « vider ».
- Ensuite : identifiant de l'application, compte Android et dépôt au nom
  d'OmniContacts, le transfert passant par cette sauvegarde.

## Renvois

- Besoin : `feat~donnees-protegees~1`
- Décisions : D-2026-12-19, D-2026-12-20
