# Exigences — domaine rappels

**Statut : ACTIVE** — domaine acté le 2026-12-29 (D-2026-12-25) au lot 9 :
être prévenu des dates par l'application, sans rien écrire dans l'agenda
(OQ-004, addendum du 2026-12-29).

## Rappels d'anniversaire

`req~rappels-d-anniversaire~2`
**Statut : approuvée**

Tant que l'utilisateur a activé les rappels, le système DOIT afficher chaque
jour, à l'heure choisie ou dans l'heure qui suit, une seule notification qui réunit les
anniversaires à fêter des personnes concernées.

Rationale:
D-2026-12-20, D-2026-12-25. Éteints à l'origine ; activés, ils portent sur les
personnes que choisit `req~personnes-rappelees-au-choix~1`. Un rappel à l'avance, de 1 à 364 jours, s'ajoute à celui du jour,
une fois ou chaque jour. Fêtes, mariages et autres dates s'ajoutent sur
demande. L'alarme est inexacte : une exactitude à la
minute ne vaut ni une autorisation de plus ni la batterie.

Critères d'acceptation :

- Étant donné un anniversaire du jour, quand l'heure arrive, alors la
  notification donne le nom et, si l'année est connue, l'âge ; la toucher
  ouvre la fiche, ou les dates à venir s'il y a plusieurs personnes.
- Étant donné un téléphone éteint à l'heure du rappel, quand il redémarre le
  même jour, alors le rappel se fait encore, une seule fois.
- Étant donné un 29 février et une année ordinaire, alors le rappel se fait le
  28.
- Étant donné un écran verrouillé qui masque les contenus, alors aucun nom n'y
  paraît.
- Étant donné la fiche « moi », alors elle n'est jamais rappelée, même ajoutée
  auparavant, et ne se propose pas (D-2027-01-18).

Covers:

- feat~rappels-des-dates~1

Needs: impl, utest, mtest

## Choisir les personnes rappelées

`req~personnes-rappelees-au-choix~1`
**Statut : approuvée**

Le système DOIT permettre de choisir les personnes rappelées : tout le monde,
ou les favoris, des catégories de proches et des groupes, puis d'en ajouter et
d'en retirer une par une dans une même liste.

Rationale:
D-2027-01-16. « Proches et favoris » ne séparait pas la famille des médecins,
et l'exception d'une personne ne se réglait que sur sa fiche. À l'origine, les
favoris et toutes les catégories sont choisis, comme avant.

Critères d'acceptation :

- Étant donné la seule catégorie « Famille » choisie, alors une nièce est
  rappelée et un dentiste ne l'est pas.
- Étant donné le groupe « Travail » choisi, alors une personne de
  « Travail › Clients » est rappelée, et le reste si le groupe est renommé.
- Étant donné une personne que le réglage retient, quand on la décoche, alors
  elle n'est plus rappelée, et recochée elle suit de nouveau le réglage.
- Étant donné la liste à cocher, alors elle suit le tri de la liste des
  contacts, se réduit aux personnes cochées ou non cochées, et à chaque lettre
  de la recherche (D-2027-01-20).
- Étant donné un réglage d'une version antérieure, alors les mêmes personnes
  sont rappelées.

Covers:

- feat~rappels-des-dates~1

Needs: impl, utest, mtest

## Gâteau des personnes rappelées

`req~gateau-des-rappeles~1`
**Statut : approuvée**

Là où une partie seulement des personnes qui ont une date sont rappelées, le
système DOIT marquer leur portrait d'un gâteau dans les listes et sur la fiche.

Rationale:
D-2027-01-17. On voit d'un coup d'œil qui sera rappelé ; sur tout le monde, le
gâteau ne dirait rien.

Critères d'acceptation :

- Étant donné la seule catégorie « Famille » rappelée, alors une nièce porte le
  gâteau et un dentiste non.
- Étant donné tout le monde rappelé, ou personne, ou les rappels éteints, alors
  aucun portrait ne le porte.

Covers:

- feat~rappels-des-dates~1

Needs: impl, utest, mtest

## Ajouter ou enlever une personne

`req~exception-de-rappel~1`
**Statut : approuvée**

Quand l'utilisateur demande de toujours ou de ne jamais rappeler les dates
d'une fiche, le système DOIT s'y tenir, quel que soit le réglage général.

Rationale:
D-2026-12-20. L'exception reste au référentiel, comme les favoris ; la
corbeille, la réunion de fiches et la sauvegarde la gardent.

Critères d'acceptation :

- Étant donné une fiche ajoutée, quand le réglage passe aux seuls favoris,
  alors elle est encore rappelée.
- Étant donné une fiche enlevée, quand le réglage passe à tout le monde, alors
  elle ne l'est pas.

Covers:

- feat~rappels-des-dates~1

Needs: impl, utest, mtest

## Trier et chercher les dates à venir

`req~a-venir-triee-et-cherchee~1`
**Statut : approuvée**

Quand l'utilisateur ouvre les dates à venir, le système DOIT donner pour
chacune le jour de la semaine, les jours restants et l'âge atteint, et
permettre de les trier par date, âge ou nom, de chercher un nom et de masquer
les personnes enlevées des rappels.

Rationale:
D-2026-12-20. Complète `req~vue-a-venir~1` sans en changer le contenu. Le tri
et le masquage se gardent d'une visite à l'autre.

Critères d'acceptation :

- Étant donné un 29 février et une année ordinaire, alors la ligne donne le 28
  et son jour de la semaine.
- Étant donné un tri par âge, alors les dates sans année, les fêtes et les
  mariages viennent en dernier.
- Étant donné une personne enlevée des rappels, quand on masque les personnes
  enlevées, alors ses dates disparaissent de la vue, non de sa fiche.

Covers:

- feat~rappels-des-dates~1

Needs: impl, utest, mtest

## Signes de naissance

`req~signes-de-naissance~1`
**Statut : approuvée**

Tant que l'utilisateur ne les a pas masqués, le système DOIT donner, sur la
fiche et dans les dates à venir, le signe astrologique d'une date de naissance
et, si l'année est connue, son signe chinois.

Rationale:
D-2026-12-20. Le signe astrologique suit les bornes d'usage, à un jour près
selon l'année. L'année chinoise commence entre fin janvier et fin février :
une table des nouvel an, de 1900 à 2100, contrôlée sur celles de
l'Observatoire de Hong Kong, donne le signe exact. Tout se calcule
sur le téléphone.

Critères d'acceptation :

- Étant donné une naissance le 5 février 1970, veille du nouvel an chinois,
  alors le signe chinois est le Coq ; le lendemain, le Chien.
- Étant donné une naissance sans année, alors seul le signe astrologique
  paraît.
- Étant donné une fête ou un mariage, alors aucun signe ne paraît.
- Étant donné des signes masqués, alors aucun ne paraît nulle part.

Covers:

- feat~rappels-des-dates~1

Needs: impl, utest, mtest

## Qui recontacter

`req~qui-recontacter~1`
**Statut : approuvée**

Quand l'utilisateur fixe un rythme d'échange avec une personne, le système DOIT
la proposer à recontacter dès que ce délai est passé depuis le dernier échange
noté, sauf report.

Rationale:
D-2026-12-20, D-2026-12-26. L'échange se note à la main ou quand l'utilisateur
appelle ou écrit depuis l'application. Le journal d'appels n'est jamais lu ; la
donnée ne part vers aucune source. Sans échange noté, la personne est proposée
aussitôt.

Critères d'acceptation :

- Étant donné un rythme d'un mois et un échange noté il y a 45 jours, alors la
  personne est à recontacter, avant celles qui sont moins en retard.
- Étant donné cette personne, quand on note un échange, alors elle passe à plus
  tard et un report éventuel tombe.
- Étant donné un report d'une semaine, alors elle ne revient qu'après, et
  jamais plus tôt que son rythme.
- Étant donné une personne qu'on cesse de suivre, alors son dernier échange est
  oublié.

Covers:

- feat~liens-entretenus~1

Needs: impl, utest, mtest

## Widgets de l'écran d'accueil

`req~widgets~1`
**Statut : approuvée**

Le système DOIT proposer deux widgets d'écran d'accueil, l'un des proches et
des favoris, l'autre des prochaines dates, qui ouvrent la fiche de la personne
touchée.

Rationale:
D-2026-12-20, D-2026-12-27. Écrits avec les seuls composants d'Android, sans
bibliothèque de plus. Ils se redessinent quand l'application se ferme, après
une synchronisation et à minuit ; aucun appel ne part d'un widget.

Critères d'acceptation :

- Étant donné un proche aussi favori, alors il paraît une seule fois.
- Étant donné une fiche supprimée, quand on quitte l'application, alors elle
  quitte aussi le widget.
- Étant donné un changement de jour, alors « demain » devient « aujourd'hui »
  sans ouvrir l'application.
- Étant donné une personne enlevée des rappels, alors ses dates n'y sont pas.

Covers:

- feat~liens-entretenus~1

Needs: impl, utest, mtest

## Croisement des signes

`req~croisement-des-signes~1`
**Statut : approuvée**

Tant que les signes sont montrés, le système DOIT donner sur la fiche, pour une
date de naissance complète, la formule du croisement des deux signes.

Rationale:
D-2026-12-20. Une phrase courte et légère pour chacune des 144 paires, écrite
pour l'application, jamais reprise d'un livre ou d'un site, et relue avant
livraison. Les dates à venir gardent les seuls signes, pour rester brèves.

Critères d'acceptation :

- Étant donné une naissance le 1er avril 1970, Bélier et Chien, alors la
  formule de cette paire paraît.
- Étant donné une naissance sans année, alors aucune formule ne paraît.
- Étant donné les 144 paires, alors chacune a une formule et une seule.

Covers:

- feat~rappels-des-dates~1

Needs: impl, utest, mtest

## Personne décédée

`req~personne-decedee~1`
**Statut : approuvée**

Quand l'utilisateur note qu'une personne est décédée, le système DOIT cesser de
rappeler ses dates et de proposer de la recontacter, garder sa fiche et le dire.

Rationale:
D-2026-12-20, D-2027-02-09. Un rappel d'anniversaire après un deuil blesse ; effacer la
fiche ferait perdre des souvenirs et des liens de famille.

Critères d'acceptation :

- Étant donné une personne décédée, même ajoutée une à une aux rappels, alors
  aucune de ses dates n'est rappelée ni listée à venir.
- Étant donné une erreur, quand l'utilisateur revient dessus, alors les rappels
  reprennent comme avant.

Covers:

- feat~rappels-des-dates~1

Needs: impl, utest, mtest
