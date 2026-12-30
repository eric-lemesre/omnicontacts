# Questions ouvertes

Registre des blocages en attente d'arbitrage humain. Protocole :
docs/methode/06-questions-ouvertes.md — modèle : templates/fr/open-question.md.

Les questions OQ-001 à OQ-007 reprennent les points ouverts de la
[spécification v0.1](01-besoins/sources/2026-11-14-specification-v0.1.md)
(§ 12). Quand elle donnait une hypothèse par défaut, celle-ci est la
recommandation ; sinon, la recommandation est celle de la rédaction du
2026-11-14 et le dit.

---

## OQ-001 — Technologie de l'interface Android

- **Bloque** : `req~compte-systeme-dedie~1`, `req~ecriture-sous-compte-unique~1`
  et toutes les exigences d'écran ; le crate `ffi` à venir.
- **Contexte** : le cœur est en Rust ; l'interface, le compte système et le
  `SyncAdapter` vivent côté Android. Le choix fixe le langage de l'interface
  et le pont vers le cœur.
- **Options** :
  - A) Kotlin / Jetpack Compose, relié au cœur par UniFFI : accès natif à
    `AccountAuthenticator`, `SyncAdapter` et `ContactsContract` ; deux
    langages à tenir.
  - B) Tauri 2 : interface web et Rust de bout en bout ; l'intégration au
    compte système et au `SyncAdapter` passe par des greffons Android à
    écrire en Kotlin de toute façon.
- **Recommandation** : A (hypothèse par défaut de la spécification) — le
  cœur du produit est l'intégration système d'Android, que B ne dispense pas
  d'écrire en Kotlin.
- **Décision** : A — Kotlin / Jetpack Compose relié au cœur par UniFFI (Eric Lemesre, 2026-11-14, D-2026-11-07) ; acté par ADR-0006.
- **Statut** : resolved

## OQ-002 — Autorité réglée par source ou par champ

- **Bloque** : `req~reglages-par-source~1`, `req~autorite-de-la-reference~1`.
- **Contexte** : une source de référence l'emporte dans les conflits. Faut-il
  pouvoir dire « Google fait foi pour les téléphones, Nextcloud pour les
  adresses » ?
- **Options** :
  - A) Par source seulement, le modèle restant extensible à un réglage par
    champ plus tard.
  - B) Par source et par champ dès la première version : plus souple, plus
    de réglages à expliquer et à tester.
- **Recommandation** : A (hypothèse par défaut de la spécification).
- **Décision** : B — l'autorité se règle par source et par champ dès la première version (Eric Lemesre, 2026-11-14, D-2026-11-08) : `req~autorite-par-champ~1`, `req~source-de-reference-unique~2`, `req~autorite-de-la-reference~2`.
- **Statut** : resolved

## OQ-003 — Opérateur du filtre multi-groupes

- **Bloque** : `req~filtre-par-groupes~1`.
- **Contexte** : filtrer par « Famille » et « Voisins » peut vouloir dire les
  fiches des deux groupes à la fois, ou de l'un ou l'autre.
- **Options** :
  - A) « ou » (union) seulement.
  - B) « et » (intersection) seulement.
  - C) Au choix de l'utilisateur, « ou » par défaut.
- **Recommandation** : C, de la rédaction (la spécification ne tranchait
  pas) — l'union est la lecture la plus courante d'une sélection multiple,
  l'intersection reste accessible.
- **Décision** : C — au choix de l'utilisateur, union par défaut (Eric Lemesre, 2026-11-14, D-2026-11-08) : `req~filtre-par-groupes~2`.
- **Statut** : resolved

## OQ-004 — Rappels des dates : par l'application ou par l'agenda

- **Bloque** : aucune exigence rédigée ; une exigence de rappel suivra la
  décision.
- **Contexte** : la vue « À venir » existe dans tous les cas. Reste à savoir
  qui prévient l'utilisateur.
- **Options** :
  - A) Notifications émises par l'application.
  - B) Alimentation d'un agenda du téléphone (événements récurrents), qui
    gère lui-même les rappels.
  - C) Les deux, au choix.
- **Recommandation** : B, de la rédaction (la spécification ne tranchait
  pas) — l'agenda sait déjà rappeler et se synchronise ; à confirmer selon
  l'agenda utilisé sous /e/OS.
- **Décision** : B — l'application alimente un agenda du téléphone, qui émet les rappels (Eric Lemesre, 2026-11-14, D-2026-11-08) : `req~dates-dans-l-agenda~1`.
- **Statut** : resolved
- **Addendum (2026-12-02)** : décision B retirée (Eric Lemesre, D-2026-12-01).
  Sur le Fairphone, les 687 anniversaires reportés en événements annuels
  noyaient les rendez-vous de l'agenda : « il ne faut pas qu'unicontacts crée
  ces anniversaires, c'est de la pollution ! ». L'application n'écrit plus
  dans aucun agenda ; `req~dates-dans-l-agenda~1` est dépréciée. Aucun
  rappel n'est plus émis : la vue « À venir » reste le moyen de voir les
  dates qui approchent. Des notifications par l'application (option A) ne
  sont pas décidées ; elles appelleraient une nouvelle exigence.
- **Addendum (2026-12-29)** : option A retenue pour les anniversaires (Eric
  Lemesre, D-2026-12-20) : notifications de l'application, activables dans les
  paramètres, avec des personnes ajoutées ou enlevées une par une. L'agenda
  n'est toujours pas écrit ; l'exigence s'écrit à l'ouverture du lot 9.

## OQ-005 — Détermination du contexte pro / perso

- **Bloque** : `req~classements-pro-perso~1`, `req~actions-triees-par-preference~1`.
- **Contexte** : chaque fiche a un classement de canaux pro et un perso ; il
  faut savoir lequel appliquer à un instant donné.
- **Options** :
  - A) Bascule manuelle, globale à l'application.
  - B) Automatique selon l'horaire ou le profil de travail Android.
  - C) Manuelle d'abord, automatique en option plus tard.
- **Recommandation** : A (hypothèse par défaut de la spécification),
  extensible vers C.
- **Décision** : Aucune des options : il n'y a pas de contexte pro / perso global. « Ce n'est pas général, mais un contact peut avoir une préférence de canal pour les communications pro et une pour le perso » (Eric Lemesre, 2026-11-14, D-2026-11-08) : `req~classements-pro-perso~2`, `req~actions-triees-par-preference~2`.
- **Statut** : resolved

## OQ-006 — Groupes hiérarchiques

- **Bloque** : `req~groupes-hierarchiques~1`, `req~groupes-en-categories~1`,
  `req~renommage-groupe-operation-unique~1`.
- **Contexte** : `CATEGORIES` est à plat ; la hiérarchie s'y encode dans le
  libellé (`Travail/Clients/Client X`), que les autres clients afficheront
  tel quel.
- **Options** :
  - A) Groupes hiérarchiques, chemin encodé dans le libellé.
  - B) Groupes à plat.
- **Recommandation** : A (orientation de la spécification, à confirmer).
- **Décision** : A — groupes hiérarchiques, chemin encodé dans `CATEGORIES` (Eric Lemesre, 2026-11-14, D-2026-11-08).
- **Statut** : resolved

## OQ-007 — Nom définitif du projet

- **Bloque** : le nom du compte système, de l'application publiée et du
  dépôt ; aucune exigence.
- **Contexte** : `unicontacts` est un nom de travail.
- **Options** :
  - A) Garder `unicontacts`.
  - B) Choisir un autre nom avant la première publication.
- **Recommandation** : trancher avant toute publication (F-Droid, dépôt
  public) ; renommer ensuite coûte un changement d'identifiant d'application.
- **Décision** : B — « OmniContacts » (Eric Lemesre, 2026-12-29, D-2026-12-19).
- **Statut** : resolved

## OQ-008 — Retrait d'une source, ou changement de son carnet

- **Bloque** : le retrait d'une source et le changement de l'adresse de son
  carnet.
- **Contexte** : une source ajoutée ne peut pas être retirée. Il faut dire ce
  que deviennent ses fiches. Changer l'adresse du carnet pose la même
  question : les fiches liées absentes du nouveau carnet passeraient pour
  supprimées, et le seraient partout si les suppressions de la source sont
  réglées sur « propager ».
- **Options** :
  - A) Détacher : les fiches restent dans le référentiel, le lien vers la
    source est oublié, rien n'est écrit ni supprimé sur le serveur.
  - B) Retirer aussi les fiches qui ne viennent que de cette source, sans
    toucher au serveur.
  - C) Demander à chaque retrait, entre A et B.
- **Recommandation** : A, de la rédaction — aucune perte possible ; un
  changement de carnet devient alors un retrait suivi d'un ajout.
- **Décision** : aucune des options telle quelle — un choix commun à tous les
  contacts venus de cette seule source (garder, retirer, affecter à une autre
  source), puis des exceptions contact par contact, et une confirmation
  (Eric Lemesre, 2026-12-28, D-2026-12-02) : `req~retrait-d-une-source~1`.
- **Statut** : resolved

## OQ-009 — Régler, fiche par fiche, ce que reçoit chaque fournisseur

- **Bloque** : l'ajout ou le retrait d'un contact chez un fournisseur depuis
  sa fiche, et le choix des champs partagés avec lui.
- **Contexte** : l'écran des origines montre les fournisseurs d'un contact ;
  l'utilisateur voudrait y régler ces liens. Or les comptes lus sur le
  téléphone (Google, Murena…) sont en lecture seule (ADR-0024), et les
  réglages d'une source valent pour tous ses contacts.
- **Options** :
  - A) Rester en lecture : l'écran des origines informe, rien ne s'y règle.
  - B) Régler sur l'écran des origines, pour les seuls carnets reliés
    directement (CardDAV), qui savent déjà recevoir.
  - C) Comme B, et autoriser aussi l'écriture dans les comptes du téléphone,
    compte par compte, éteinte à l'origine : leur application envoie ensuite
    les changements. Chaque fournisseur porte ses champs partagés par défaut,
    et une fiche peut s'en écarter.
- **Recommandation** : C, de la rédaction, en commençant par un contact
  fictif — B seul ne servirait pas aux comptes Google et Murena, les plus
  courants. Un nouvel ADR remplacerait la lecture seule de l'ADR-0024.
- **Décision** : C, l'écriture restant éteinte à l'origine, allumée compte par
  compte et essayée d'abord sur un contact fictif (Eric Lemesre, 2026-12-30,
  D-2027-01-19). Un ADR précédera la réalisation et complétera l'ADR-0024.
- **Statut** : resolved

## OQ-010 — Chercher des photos auprès de services qui demandent un compte

- **Bloque** : l'ajout d'Immich, Synology Photos, Google Photos, LinkedIn et
  Facebook aux services de photos.
- **Contexte** : l'ADR-0023 s'en tient à six services sans compte, et
  D-2026-11-14 écarte la collecte par la session de l'utilisateur. Android ne
  laisse pas une application se servir de la session d'une autre : un compte
  présent sur le téléphone peut faire proposer un service, pas s'y connecter.
  Dans tous les cas, rien ne se fait sans l'accord du titulaire du téléphone,
  donné service par service, visible et révocable.
  Relevé des documentations officielles le 2026-12-30 : l'API de portabilité de
  LinkedIn, ouverte aux membres de l'Union, donne le nom des relations et la
  date de mise en relation, sans photo ; celle de Google Photos ne donne que les
  images choisies par l'utilisateur dans son sélecteur ; celle de Facebook ne
  donne que les amis qui utilisent la même application.
- **Options** :
  - A) En rester aux services sans compte et au partage d'une image.
  - B) Ajouter les photothèques que l'utilisateur héberge : Immich, dont l'API
    est publique et range les visages par personne nommée, puis Synology
    Photos, dont l'API n'est pas documentée. Pour Google Photos, le seul choix
    d'une image à la main ; pour LinkedIn et Facebook, le partage d'une image.
  - C) Comme B, et lire LinkedIn et Facebook par la session de l'utilisateur,
    contre leurs conditions, au risque de voir son compte suspendu.
- **Recommandation** : B, de la rédaction, en commençant par Immich. Un ADR
  compléterait l'ADR-0023.
- **Décision** : B, avec les seules voies officielles des autres services :
  sélecteur de Google Photos, relations sans photo de LinkedIn (Eric Lemesre,
  2026-12-30, D-2027-02-01).
- **Statut** : resolved

## OQ-011 — Recueillir les clés publiques des contacts

- **Bloque** : la recherche des clés de chiffrement et la marque sur le portrait.
- **Contexte** : l'utilisateur veut recueillir les clés publiques de ses
  contacts, et voir d'un coup d'œil qui en a une, comme le gâteau des dates.
  Une clé se trouve par l'adresse électronique, dans l'annuaire du domaine
  (Web Key Directory) ou sur keys.openpgp.org, qui ne montre que les adresses
  confirmées par leur titulaire et limite ces recherches à une par minute, après
  une réserve de 50. GitHub publie celles de ses comptes. Chercher révèle au
  service l'adresse du contact. Une clé trouvée ne prouve pas l'identité de son
  titulaire.
- **Options** :
  - A) OpenPGP seul, pour les courriels.
  - B) OpenPGP, puis les clés SSH des comptes GitHub et GitLab.
  - C) Comme B, avec les certificats S/MIME, ajoutés à la main faute d'annuaire.
- **Recommandation** : A, de la rédaction : services éteints au départ,
  recherche lancée à la main, empreinte montrée, « trouvée » distinguée de
  « vérifiée », et clé gardée dans la propriété `KEY` des vCard. Un ADR fixerait
  le format et l'écriture vers les sources.
- **Décision** : A (Eric Lemesre, 2026-12-30, D-2027-02-02).
- **Statut** : resolved
