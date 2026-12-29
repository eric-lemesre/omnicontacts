# ToDo-0010 — Lot 9 : anniversaires et liens entretenus

**Statut : 🚧 en cours**

Être prévenu à temps, sans rien écrire dans l'agenda (D-2026-12-20). Le
modèle est BirthDayDroid (GPL-3.0) : ses fonctions sont reprises, pas son
code.

## Reste à faire

- Vue « À venir » complétée : jours restants, âge atteint, jour de la semaine,
  personnes ignorées masquables ; tri par date, âge ou nom ; recherche.
- Signes, sur la fiche et dans « À venir », masquables dans les paramètres :
  - signe astrologique, d'après le jour et le mois ;
  - signe chinois, d'après la date complète : l'année chinoise commence entre
    fin janvier et fin février, une table des nouvel an est donc nécessaire ;
    sans année de naissance, le signe chinois ne s'affiche pas ;
  - croisement des deux : une courte formule pour chacune des 144
    combinaisons, sur un ton léger ; textes rédigés pour l'application, jamais
    recopiés d'un livre ou d'un site, et relus avant livraison.
    Ton retenu : « Fonce d'abord, mais jamais sans ses amis » (Bélier et
    Chien), « Remplit le grenier, puis cache la clé » (Taureau et Rat).
- « Qui recontacter ? » : un rythme par personne, le dernier échange noté à la
  main ou à l'usage d'une action, report possible ; donnée gardée sur le
  téléphone, jamais lue dans le journal d'appels.
- Widget des « Proches » ou des prochaines dates.

## Renvois

- Besoins : `feat~rappels-des-dates~1`, `feat~liens-entretenus~1`
- Décisions : OQ-004 (addendum du 2026-12-29), D-2026-12-20, D-2026-12-25
