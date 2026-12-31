# Audit — android

<!-- Miroir de spec/02-exigences/android.md. Les verdicts sont écrits À LA MAIN :
     c'est le jugement que la porte ne sait pas rendre. Le tableau de bord
     docs/audit/README.md, lui, est généré — ne pas l'éditer.
     Squelette des lignes manquantes :
       sh tools/audit.sh --squelette android -->

Miroir de [`spec/02-exigences/android.md`](../../spec/02-exigences/android.md).
Verdicts admis : `conforme` · `écart` · `non examiné`.

Exigences du lot 3 (D-2026-11-12), jugées sur le code de `crates/ffi` et
`android/` et sur l'exécution des procédures de
`docs/verification-manuelle/android.md`.

| Exigence | Verdict | Preuve / écart |
| --- | --- | --- |
| `req~compte-systeme-dedie~1` | écart | réalisée, vérification sur l'appareil à exécuter : `compte/` (authentificateur, compte créé au lancement, synchronisable et périodique) ; `mtest~compte-omnicontacts-visible~1` |
| `req~ecriture-sous-compte-unique~1` | écart | réalisée, vérification sur l'appareil à exécuter : `synchro/EcrivainContacts.kt` : un contact brut par fiche (`SOURCE_ID` = identifiant de la fiche), sous le seul compte, en lecture seule ; traduction testée sur la JVM (`LignesContactsTest`) ; `mtest~un-seul-bloc-dans-contacts~1` |
| `req~synchronisation-directe~1` | écart | réalisée, vérification sur l'appareil à exécuter : `synchro/AdaptateurSynchro.kt` appelle `synchroniser_carddav` du crate `ffi` pour chaque source (connecteur éprouvé contre Radicale) ; mots de passe au Keystore (ADR-0010) ; `mtest~synchronisation-directe-sur-l-appareil~1` |
| `req~presentation-des-contacts~1` | écart | réalisée : `ui/ElementsListe.kt` (sections, rangement par initiale, repères de l'index ; `ElementsListeTest`), `EcranListe.kt` (pastilles de groupes, index, position gardée au retour), `Composants.kt` (cadre au titre repliable, blocs, portraits), `EcranRelations.kt` (grille de portraits), `Theme.kt` (clair et sombre) ; à vérifier sur le Fairphone (`mtest~presentation-des-contacts-sur-l-appareil~1`) |
| `req~edition-par-blocs~1` | écart | réalisée : `EcranEdition.kt` (blocs, types, retrait et ajout), `SaisieFiche.kt` et `TypesValeur.kt` (`SaisieFicheTest`), `crates/ffi/src/saisie.rs` (saisie appliquée à une copie du référentiel, puis enregistrée ; essai d'une date refusée) ; vérification sur l'appareil à exécuter (`mtest~edition-par-blocs-sur-l-appareil~1`) |
| `req~saisie-homogene~1` | écart | réalisée (`SaisiePleinEcran.kt`, `LignesReglage.kt` et les écrans qui s'en servent) ; écrans parcourus sur l'appareil le 2026-12-30 sans rien enregistrer, gestes d'ajout et de retrait à exécuter (`mtest~saisie-homogene-sur-l-appareil~1`) |
| `req~origines-en-icones~2` | écart | réalisée, vérification sur l'appareil à exécuter : `Origines.kt`, `EcransDecisions.kt`, `EcranSources.kt` ; `mtest~origines-en-icones-sur-l-appareil~1` |
| `req~textes-sans-vide~1` | écart | réalisée, vérification sur l'appareil à exécuter : `Theme.kt` (`HAUTEUR_LIGNE`), `Composants.kt`, `LignesReglage.kt` ; `mtest~textes-sans-vide-sur-l-appareil~1` |
| `req~portrait-du-telephone~1` | écart | réalisée : `photos/PhotosTelephone.kt` (photo choisie par Android pour le contact réuni, lecture locale), `Portrait` dans `ui/Composants.kt` ; réduction éprouvée par `PhotosTelephoneTest` ; vérification sur l'appareil à exécuter (`mtest~portrait-du-telephone-sur-l-appareil~1`) |
| `req~numeros-lisibles~1` | écart | réalisée : `canaux/Numeros.kt` (plan de numérotation d'Android), dans la liste, la fiche et ses dialogues ; reconnaissance d'un numéro éprouvée par `CanauxTest` ; vérification sur l'appareil à exécuter (`mtest~numeros-lisibles-sur-l-appareil~1`) |
| `req~format-des-numeros~2` | écart | réalisée, vérification sur l'appareil à exécuter : `Numeros.kt`, `Drapeaux.kt`, écran « Affichage » ; `mtest~format-des-numeros-sur-l-appareil~2` |
| `req~consultation-avant-edition~1` | écart | réalisée : `EcranFiche.kt` (consultation), `EcranEdition.kt` (rien d'écrit avant « Enregistrer », abandon confirmé, fiche nouvelle créée à l'enregistrement), `SaisieFiche.kt` (seuls les champs changés sont écrits ; `SaisieFicheTest`) ; à vérifier sur le Fairphone (`mtest~consultation-avant-edition-sur-l-appareil~1`) |
| `req~partage-d-un-contact~1` | écart | réalisée : `Carte::a_partager` (`vcard/ecriture.rs`), `partage/Partage.kt` ; tests du pont et `PartageTest` ; vérification sur l'appareil à exécuter (`mtest~partage-sur-l-appareil~1`) |
| `req~raccourci-d-accueil~1` | écart | réalisée : `partage/Raccourci.kt`, dialogue dans `EcranFiche.kt` ; `PartageTest` ; vérification sur l'appareil à exécuter (`mtest~raccourci-sur-l-appareil~1`) |
| `req~adresse-sans-repetition~1` | écart | réalisée : `synchro/Adresses.kt`, employé par la fiche, le formulaire, le partage, la carte et les contacts du téléphone ; `AdressesTest`, `SaisieFicheTest` ; vérification sur l'appareil à exécuter (`mtest~adresse-sans-repetition-sur-l-appareil~1`) |
| `req~adresse-sur-une-carte~1` | écart | réalisée : `canaux/Lieux.kt`, boutons dans `EcranFiche.kt` ; `LieuxTest` ; vérification sur l'appareil à exécuter (`mtest~adresse-sur-une-carte-sur-l-appareil~1`) |
| `req~ordre-des-noms~1` | écart | réalisée : `noms.rs`, `Coeur::regler_noms`, `ui/ReglageNoms.kt` ; tests du cœur, du pont et `ElementsListeTest` ; vérification sur l'appareil à exécuter (`mtest~ordre-des-noms-sur-l-appareil~1`) |
| `req~casse-des-noms~1` | écart | réalisée, vérification sur l'appareil à exécuter : `dans_la_casse` (`noms.rs`), `Coeur::regler_noms`, `ui/ReglageNoms.kt` ; `mtest~casse-des-noms-sur-l-appareil~1` |
| `req~contact-sans-nom~1` | écart | réalisée, vérification sur l'appareil à exécuter : `faux_noms` (`noms.rs`), `nomAPart` (`SaisieFiche.kt`), `LignesContacts.kt` ; `mtest~contact-sans-nom-sur-l-appareil~1` |
| `req~applications-dans-leur-tache~1` | écart | réalisée, vérification sur l'appareil à exécuter : `startActivity` (`ActivitePrincipale.kt`) ; `mtest~applications-dans-leur-tache-sur-l-appareil~1` |
| `req~version-signee-installable~1` | écart | réalisée, vérification sur l'appareil à exécuter : `cle`, `livraison` (`tools/android.sh`) ; `tools/android-signature-test.sh` ; `mtest~version-signee-sur-l-appareil~1` |
| `req~theme-au-choix~1` | écart | réalisée, vérification sur l'appareil à exécuter : `ReglageTheme.kt`, `OmniContactsApp` ; `mtest~theme-au-choix~1` |

## Écarts ouverts

- Exigences du lot 3 : réalisées, à vérifier sur le Fairphone (`docs/verification-manuelle/android.md`, ToDo-0004).
