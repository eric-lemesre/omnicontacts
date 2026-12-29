# ToDo-0010 — Lot 9 : anniversaires et liens entretenus

**Statut : ⏳ à venir**

Être prévenu à temps, sans rien écrire dans l'agenda (D-2026-12-20). Le
modèle est BirthDayDroid (GPL-3.0) : ses fonctions sont reprises, pas son
code.

## Reste à faire

- À l'ouverture : écrire et approuver les exigences du lot par une décision
  au registre, cadrer ses ADR.
- Rappels d'anniversaire :
  - un interrupteur général dans les paramètres ;
  - qui est concerné d'office : tout le monde, les « Proches » et favoris, ou
    seulement les personnes ajoutées à la main ;
  - sur chaque fiche : suivre le réglage général, toujours rappeler, ne jamais
    rappeler ; l'exception demeure quand le réglage général change ;
  - une notification quotidienne à l'heure choisie, qui réunit les
    anniversaires du jour ;
  - un rappel à l'avance facultatif, de 1 à 364 jours, une seule fois ou
    chaque jour jusqu'à la date ;
  - la notification donne le nom, l'âge atteint si l'année est connue, et
    ouvre la fiche ; de quoi appeler ou écrire.
- Vue « À venir » complétée : jours restants, âge atteint, jour de la semaine,
  personnes ignorées masquables ; tri par date, âge ou nom ; recherche.
- À trancher à l'ouverture : mêmes rappels pour les fêtes, les mariages et les
  dates personnalisées ; rappel du 29 février les années ordinaires ; réglage
  d'origine (proposé : éteint, puis « Proches » et favoris).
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
- Points techniques : autorisation de notifier demandée à l'activation
  seulement, alarme inexacte, reprise après un redémarrage, un changement
  d'heure ou de fuseau.
- « Qui recontacter ? » : un rythme par personne, le dernier échange noté à la
  main ou à l'usage d'une action, report possible ; donnée gardée sur le
  téléphone, jamais lue dans le journal d'appels.
- Widget des « Proches » ou des prochaines dates.

## Renvois

- Besoins : `feat~rappels-des-dates~1`, `feat~liens-entretenus~1`
- Décisions : OQ-004 (addendum du 2026-12-29), D-2026-12-20
