# Audit — rappels

<!-- Miroir de spec/02-exigences/rappels.md. Les verdicts sont écrits À LA MAIN :
     c'est le jugement que la porte ne sait pas rendre. Le tableau de bord
     docs/audit/README.md, lui, est généré — ne pas l'éditer.
     Squelette des lignes manquantes :
       sh tools/audit.sh --squelette rappels -->

Miroir de [`spec/02-exigences/rappels.md`](../../spec/02-exigences/rappels.md).
Verdicts admis : `conforme` · `écart` · `non examiné`.

| Exigence | Verdict | Preuve / écart |
| --- | --- | --- |
| `req~rappels-d-anniversaire~2` | écart | réalisée, vérification sur l'appareil à exécuter : `rappels.rs` (qui, quoi, avance), `rappels/` (échéance, rattrapage, notification unique), `EcranRappels.kt` ; `mtest~rappel-du-jour~1` |
| `req~exception-de-rappel~1` | écart | réalisée, vérification sur l'appareil à exécuter : `Rappel` au suivi de la fiche, schéma 7, `LigneRappel` ; `mtest~rappel-du-jour~1` |
| `req~a-venir-triee-et-cherchee~1` | écart | réalisée, vérification sur l'appareil à exécuter : `EcranAVenir.kt` (tri, masquage, jour fêté) ; `mtest~dates-a-venir-triees~1` |
| `req~signes-de-naissance~1` | écart | réalisée, vérification sur l'appareil à exécuter : `signes.rs` (bornes d'usage, table des nouvel an), `SectionDates`, `EcranAVenir.kt` ; `mtest~signes-de-naissance~1` |
| `req~qui-recontacter~1` | écart | réalisée, vérification sur l'appareil à exécuter : `recontacter.rs` (échéance, report), schéma 8, `EcranRecontacter.kt` ; `mtest~qui-recontacter~1` |
| `req~widgets~1` | écart | réalisée, vérification sur l'appareil à exécuter : `Widgets.kt`, dispositions `widget_*.xml` ; `mtest~widgets~1` |
| `req~croisement-des-signes~1` | écart | réalisée, vérification sur l'appareil à exécuter : `croisement` et ses 144 formules, comptées par un test ; affichage par `SectionDates` ; `mtest~croisement-des-signes~1` |
| `req~personnes-rappelees-au-choix~1` | écart | réalisée, vérification sur l'appareil à exécuter : `Portee::Choisis`, `choisir_rappel` (`rappels.rs`), `ReglageRappels`, `PersonnesRappelees.kt` ; `mtest~personnes-rappelees-au-choix~1` |
| `req~gateau-des-rappeles~1` | écart | réalisée, vérification sur l'appareil à exécuter : `aMarquer`, `PortraitMarque`, `OmniContactsApp.relireMarquees` ; `mtest~gateau-des-rappeles~1` |
| `req~personne-decedee~1` | écart | réalisée, vérification sur l'appareil à exécuter : `suivi.rs`, `dates.rs`, `recontacter.rs`, `EcranFiche` ; `mtest~archives-et-deces~1` |
