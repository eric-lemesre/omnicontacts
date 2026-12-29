# ToDo-0008 — Lot 7 : sauvegarde et corbeille

**Statut : ⏳ à venir**

Protéger les données avant d'écrire vers les carnets en ligne et avant de
changer l'identifiant de l'application (D-2026-12-19, D-2026-12-20).

## Reste à faire

- À l'ouverture : écrire et approuver les exigences du lot par une décision
  au registre, cadrer ses ADR.
- Sauvegarde chiffrée, automatique, dans un dossier choisi : intervalle et
  nombre de copies gardées ; restauration complète (fiches locales, relations,
  groupes, préférences, provenance). Un vCard seul perdrait la provenance et
  les préférences. Dire ce qui n'y entre pas, mots de passe des carnets
  d'abord.
- Corbeille de 30 jours : une fiche supprimée se restaure, y compris quand la
  suppression est déjà partie vers une source ; bouton « vider ».
- Ensuite : identifiant de l'application, compte Android et dépôt au nom
  d'OmniContacts, le transfert passant par cette sauvegarde.

## Renvois

- Besoin : `feat~donnees-protegees~1`
- Décisions : D-2026-12-19, D-2026-12-20
