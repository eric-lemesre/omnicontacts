# Audit — liste

<!-- Miroir de spec/02-exigences/liste.md. Les verdicts sont écrits À LA MAIN :
     c'est le jugement que la porte ne sait pas rendre. Le tableau de bord
     docs/audit/README.md, lui, est généré — ne pas l'éditer.
     Squelette des lignes manquantes :
       sh tools/audit.sh --squelette liste -->

Miroir de [`spec/02-exigences/liste.md`](../../spec/02-exigences/liste.md).
Verdicts admis : `conforme` · `écart` · `non examiné`.

| Exigence | Verdict | Preuve / écart |
| --- | --- | --- |
| `req~sections-repliables~2` | écart | réalisée, vérification sur l'appareil à exécuter : `ElementsListe.kt` (`replier`), `TitreRepliable`, `OmniContactsApp.sectionsRepliees` ; `mtest~sections-repliables-sur-l-appareil~1` |
| `req~titre-de-l-accueil~1` | écart | réalisée, vérification sur l'appareil à exécuter : `Cadre` (`titreDeplie`), `EcranListe.kt` ; `mtest~titre-de-l-accueil-sur-l-appareil~1` |
| `req~favoris~1` | écart | réalisée, vérification sur l'appareil à exécuter : `suivi.rs` (favori gardé par la corbeille, la réunion de fiches et la base), `elementsListe` (section « Favoris »), `EcranFiche` ; `mtest~favoris-en-tete~1` |
| `req~archives~1` | écart | réalisée, vérification sur l'appareil à exécuter : `suivi.rs`, `EcranArchives`, `EcranListe` ; `mtest~archives-et-deces~1` |
| `req~recherche-par-chiffres~1` | écart | réalisée, vérification sur l'appareil à exécuter : `chiffres.rs`, `Referentiel::filtrer` ; `mtest~recherche-par-chiffres~1` |
| `req~balayage~1` | écart | réalisée, vérification sur l'appareil à exécuter : `Balayage.kt` (seuil, choix du numéro, actions d'accessibilité, réglage) ; `mtest~balayer-un-contact~1` |
| `req~ecrire-a-plusieurs~1` | écart | réalisée, vérification sur l'appareil à exécuter : `Selection.kt`, `Destinataires.kt` (doublons, absents, copie cachée, avertissement) ; `mtest~ecrire-a-un-groupe~1` |
| `req~choix-des-champs-partages~1` | écart | réalisée, vérification sur l'appareil à exécuter : `Fiche::reduite`, `carte_a_partager`, `Partage.elements`, `DialoguePartage.kt` ; `mtest~choisir-ce-qu-on-partage~1` |
| `req~sonnerie-d-un-contact~1` | écart | réalisée, vérification sur l'appareil à exécuter : `Sonnerie.kt`, `EcranFiche.kt` ; `mtest~sonnerie-d-un-contact~1` |
| `req~appels-au-repondeur~1` | écart | réalisée, vérification sur l'appareil à exécuter : `Repondeur.kt`, `EcranFiche.kt` ; `mtest~appels-au-repondeur~1` |
| `req~notes-datees~1` | écart | réalisée, vérification sur l'appareil à exécuter : `notes.rs`, `SectionNotesDatees.kt` ; `mtest~notes-datees~1` |
| `req~code-qr-d-un-contact~1` | écart | réalisée, vérification sur l'appareil à exécuter : `qr.rs`, `EcranCodeQr.kt`, `Carte::a_partager` ; `mtest~scanner-un-code-qr~1` |
| `req~appui-long-regle~1` | écart | réalisée, vérification sur l'appareil à exécuter : `reglageDe`, `appuiLong` (`AppuiLong.kt`) ; `mtest~appui-long-regle-sur-l-appareil~1` |
| `req~parametres-reunis~1` | écart | réalisée, vérification sur l'appareil à exécuter : `PARAMETRES`, `chercherParametres` (`EcranParametres.kt`), menu d'`EcranListe.kt` ; `mtest~parametres-reunis-sur-l-appareil~1` |
| `req~tri-sur-plusieurs-champs~1` | écart | réalisée, vérification sur l'appareil à exécuter : `parties_de_tri` (`noms.rs`), `Coeur::reperes_de_tri`, `ui/Tri.kt`, `ui/ReglageNoms.kt` ; `mtest~tri-sur-plusieurs-champs-sur-l-appareil~1` |
