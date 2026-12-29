# Revue de code — application fonctionnelle (PR 16) — 2026-12-28

- **Périmètre** : branche `feat/application-fonctionnelle`, de `main` à
  `0b8047c` (27 commits) : cœur Rust, connecteur CardDAV, pont UniFFI et
  application Android. Relus en partie seulement : `multistatus.rs`,
  `stockage.rs`, les tests de découverte et de retrait. Non relus :
  `SectionGoogle`, `SectionStockageLocal`, `StockageLocal`, `Icones`, `Theme`
  et les ressources XML.
- **Relecteur** : deux lectures indépendantes, par un modèle différent de
  celui du code ; chaque constat vérifié ensuite dans le code avant verdict.
- **Verdict global** : approuvé avec réserves (essais sur l'appareil à jouer,
  fichiers non relus ci-dessus)

## Constats

| # | Sévérité | Constat | Verdict | Résolution |
| --- | --- | --- | --- | --- |
| 1 | haute | `decouverte.rs` : l'adresse d'un carnet annoncée par le serveur n'était pas contrôlée ; elle aurait reçu le mot de passe à chaque synchronisation, même sur un autre domaine ou en clair | Corrigé | même contrôle que pour une redirection ; `ClientCardDav::url` ramène toute adresse à l'origine du carnet ; essais d'un carnet annoncé ailleurs |
| 2 | haute | `fusion.rs` : au premier rattachement d'une fiche, un numéro sans type effaçait le type du serveur | Corrigé | une valeur sans type n'en impose plus ; sans synchronisation antérieure, le type de la source est repris ; essai sur deux tours |
| 3 | haute | `fusion.rs` : un type changé des deux côtés écrasait celui du serveur au tour suivant, sans décision | Corrigé | la source l'emporte, sauf réglage contraire (D-2026-12-12) ; essai sur deux tours |
| 4 | haute | `saisie.rs`, `EcranEdition.kt` : enregistrer une saisie ouverte avant une synchronisation effaçait ce qu'elle avait apporté | Corrigé | la saisie transmet son état de départ ; seules ses différences se reportent sur la fiche, groupes compris ; essai |
| 5 | haute | `EcranEdition.kt` : changer le nom détaillé laissait l'ancien nom affiché | Corrigé | le nom affiché suit s'il était formé des parties du nom ; un surnom demeure ; essais |
| 6 | moyenne | `decouverte.rs` : deux hôtes de `duckdns.org` ou de `co.uk` passaient pour un même domaine ; une adresse `http` saisie partait en clair | Corrigé | hôte désigné et ses sous-domaines, liste explicite de fournisseurs ; `http` réservé au poste local, dans le cœur comme dans l'écran ; essais |
| 7 | moyenne | `synchronisation.rs` : un contact affecté à une source y était créé alors qu'un doublon probable attendait une décision | Corrigé | la création attend la décision ; réunir les fiches reprend la copie existante ; essai |
| 8 | moyenne | `reliure.rs` : retirer un lien relié à la main, ou supprimer la fiche liée, effaçait la relation d'origine sur le serveur | Corrigé | la relation redevient sans fiche et la carte n'est pas réécrite ; deux essais |
| 9 | moyenne | `EcranFiche.kt` : adresses et organisations montrées avec leurs échappements | Corrigé | découpage par `LignesContacts.composantes` ; essai |
| 10 | moyenne | `EcranListe.kt`, `EcranDates.kt` : filtre perdu en ouvrant une fiche | Corrigé | filtre gardé avec l'écran |
| 11 | moyenne | `EcranRetrait.kt` et dialogues de « Modifier » : choix perdus à la rotation | Corrigé | états gardés ; essai de l'écriture des sorts |
| 12 | moyenne | `EcranGroupes.kt` : un groupe écrit sans toucher « Ajouter » était perdu à l'enregistrement | Corrigé | inclus à la confirmation |
| 13 | basse | `transposer` perdait le libellé personnalisé d'une valeur | Corrigé | libellé lu comme un type (`req~type-personnalise~1`) ; essai d'affectation |
| 14 | basse | `transposer` régénère les propriétés interprétées sans leurs autres paramètres | Rejeté | la carte de départ reste intacte sur son serveur ; ces paramètres (`X-…`, `PID`) sont propres à celui-ci |
| 15 | basse | `ffi/src/lib.rs` : un enregistrement refusé laissait la modification en mémoire, écrite avec la suivante | Corrigé | en cas d'échec, le référentiel est relu de la base, pour toutes les opérations |
| 16 | basse | `EcranRelations.kt` : choix de la fiche signalé par le gras seul, homonymes indistincts | Corrigé | bouton radio annoncé aux lecteurs d'écran, numéro ou adresse sous le nom |
| 17 | basse | `EcranFiche.kt` : refus du cœur non pris (supprimer, désigner la fiche « moi ») | Corrigé | motif affiché |
| 18 | basse | `EcranEdition.kt` : une rotation pendant l'enregistrement pouvait mener à un doublon | Corrigé | écriture hors de l'écran, qui en retrouve l'issue ; retour neutralisé pendant ce temps |
| 19 | basse | `CarteSim.kt` : une SIM illisible sur deux passait pour une lecture complète | Corrigé | lecture partielle écartée ; essai |
| 20 | basse | « Origine des valeurs » montrait les numéros sans espaces | Corrigé | même présentation que la fiche |
| 21 | basse | Tests : `saisieInitiale` jamais éprouvée avec une fiche du cœur | Corrigé | essai ajouté |
| 22 | basse | Tests : `Numeros.lisible` et la lecture des portraits non éprouvées sur la JVM | Rejeté | elles délèguent à Android (`PhoneNumberUtils`, fournisseur de contacts), absent de la JVM ; couvertes par les procédures sur l'appareil |
| 23 | basse | Exigences : « Là où » employé pour un état ou un événement ; étiquettes de `req~relations-sans-fiche~1` posées sur la traduction des codes | Corrigé | formulations reprises, étiquettes retirées |
| 24 | basse | `req~edition-par-blocs~1` réunit plusieurs obligations | Rejeté | elles forment une seule saisie, enregistrée d'un coup : c'est ce que l'exigence demande ; son sujet est corrigé |
| 25 | haute | `decouverte.rs` (relevé après la correction du constat 6) : dans une adresse mal formée (`voleur.example:x.exemple.org`), le contrôle du domaine et le client HTTP pouvaient lire deux hôtes différents | Corrigé | hôte et port validés strictement, dans la découverte comme dans le client du carnet ; essais |

## Points vérifiés hors constats

- Conformité EARS des exigences nouvelles ou modifiées : ok après le constat 23
- Absence de tag de complaisance (le code tagué réalise l'exigence) : ok après
  le constat 23
- Niveau de test conforme au Needs déclaré : ok ; les procédures `mtest` sur
  l'appareil restent à jouer et à consigner
- Leçon à promouvoir : toute adresse reçue d'un serveur se contrôle avant de
  lui confier un secret, et non les seules redirections. Règle à proposer par
  un ADR, `AGENTS.md` ne se modifiant pas autrement
