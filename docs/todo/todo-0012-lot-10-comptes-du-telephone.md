# ToDo-0012 — Lot 10 : reprendre les comptes du téléphone

**Statut : 🚧 en cours**

Rien à ressaisir : les contacts déjà sur le téléphone arrivent d'eux-mêmes
(D-2027-01-03, ADR-0024).

## Reste à faire

- Exécuter `mtest~comptes-du-telephone-repris~1` en entier sur l'appareil.

## Fait

- Lecture des comptes du téléphone et du stockage local, relations et groupes
  compris ; doublons identiques réunis sans décision (D-2027-01-04).
- Écriture dans ces comptes, au choix de l'utilisateur, et groupes suivis chez le
  service (ADR-0029) ; restent leurs essais sur l'appareil.

## Renvois

- Besoins : `feat~synchronisation-sans-blocage~1`
- Décisions : D-2027-01-03, D-2027-01-04 ; ADR-0024
