# ToDo-0012 — Lot 10 : reprendre les comptes du téléphone

**Statut : 🚧 en cours**

Rien à ressaisir : les contacts déjà sur le téléphone arrivent d'eux-mêmes
(D-2027-01-03, ADR-0024).

## Reste à faire

- Exécuter `mtest~comptes-du-telephone-repris~1` en entier sur l'appareil.
- Étudier l'écriture dans ces comptes, pour qu'une modification faite dans
  OmniContacts parte chez Murena ou Google sans mot de passe ; à essayer
  d'abord sur un contact fictif, avec un ADR.
- Groupes de Murena : l'application de /e/ ne les inscrit pas dans Android ;
  chercher une autre voie.

## Fait

- Lecture des comptes du téléphone et du stockage local, relations et groupes
  compris ; doublons identiques réunis sans décision (D-2027-01-04).

## Renvois

- Besoins : `feat~synchronisation-sans-blocage~1`
- Décisions : D-2027-01-03, D-2027-01-04 ; ADR-0024
