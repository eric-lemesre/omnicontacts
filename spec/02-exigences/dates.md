# Exigences — domaine dates

**Statut : ACTIVE** — domaine acté le 2026-11-15 (D-2026-11-13) au lot 4,
rédigé depuis la spécification v0.1 (§ 10). Les dates ne sont plus
reportées dans l'agenda du téléphone (OQ-004, addendum du 2026-12-02,
D-2026-12-01). Portage vCard : ADR-0011 ; calendrier des fêtes : ADR-0013.

## Types de dates, année facultative

`req~types-de-dates~1`
**Statut : approuvée**

Le système DOIT permettre d'associer à une fiche des dates de type
anniversaire, fête du prénom, anniversaire de mariage ou personnalisé avec
libellé, chacune avec une année facultative.

Critères d'acceptation :

- Étant donné un anniversaire saisi sans année, quand il est enregistré puis
  relu, alors il porte jour et mois, et aucune année.

Covers:

- feat~dates-a-retenir~1

Needs: impl, utest

## Fête du prénom proposée

`req~fete-du-prenom-proposee~1`
**Statut : approuvée**

Quand une fiche a un prénom figurant au calendrier des fêtes et pas de fête
du prénom, le système DOIT proposer la date correspondante, que l'utilisateur
accepte ou corrige.

Covers:

- feat~dates-a-retenir~1

Needs: impl, utest

## Vue « À venir »

`req~vue-a-venir~1`
**Statut : approuvée**

Le système DOIT présenter les dates à venir dans l'ordre chronologique,
filtrables par groupe.

Covers:

- feat~dates-a-retenir~1

Needs: impl, mtest

## Statistiques des anniversaires

`req~statistiques-des-anniversaires~1`
**Statut : approuvée**

Quand l'utilisateur ouvre les statistiques, le système DOIT compter les anniversaires
des contacts par mois, par jour de la semaine, par âge et par signe.

Rationale:
D-2026-12-20, D-2027-02-10. Comme BirthDayDroid ; le compte se fait sur le téléphone.

Critères d'acceptation :

- Étant donné une naissance dont l'année est connue, alors l'âge compté est celui du
  jour, et non celui du prochain anniversaire ; sans année, elle n'a pas d'âge.
- Étant donné les signes masqués, alors le compte par signe l'est aussi.
- Étant donné une personne décédée ou archivée, alors elle n'est pas comptée.

Covers:

- feat~dates-a-retenir~1

Needs: impl, utest, mtest

## Synchronisation des dates

`req~synchronisation-dates~1`
**Statut : approuvée**

Quand une fiche est écrite vers une source ou vers Android, le système DOIT
porter l'anniversaire dans `BDAY`, l'anniversaire de mariage dans
`ANNIVERSARY` et les autres dates en propriétés étendues côté vCard, et les
dates dans le champ « Événement » côté Android ; une date qu'une cible
n'accepte pas reste dans le référentiel.

Covers:

- feat~dates-a-retenir~1

Needs: impl, utest

## Dates reportées dans l'agenda

`req~dates-dans-l-agenda~1`
Status: rejected
**Statut : dépréciée**

Dépréciée le 2026-12-02 (D-2026-12-01, OQ-004, addendum) : un événement
annuel par date de fiche noyait les rendez-vous dans l'agenda — 687
anniversaires sur le Fairphone. L'application n'écrit plus dans aucun
agenda ; ses couvertures sont retirées.

Quand une date d'une fiche est créée, modifiée ou supprimée, le système DOIT
reporter le changement sur un événement annuel récurrent d'un agenda du
téléphone choisi par l'utilisateur, et laisser à cet agenda l'émission des
rappels.

Rationale:
OQ-004, tranchée le 2026-11-14 : l'agenda sait déjà rappeler et se
synchronise ; l'application n'émet pas ses propres notifications de date.

Critères d'acceptation :

- Étant donné un agenda choisi, quand un anniversaire est ajouté à une fiche,
  alors un événement annuel récurrent apparaît dans cet agenda.
- Étant donné cet événement, quand l'anniversaire est supprimé de la fiche,
  alors l'événement disparaît de l'agenda.

Covers:

- feat~dates-a-retenir~1

Needs: impl, mtest
