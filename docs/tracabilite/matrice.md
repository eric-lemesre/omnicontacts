# Matrice de traçabilité

<!-- GÉNÉRÉ par tools/matrice.sh — ne pas éditer à la main (R8). -->

Vue de synthèse, informative : elle n'ajoute aucun contrôle à `task trace` (OpenFastTrace) ni à `task ci` (`tools/classification.sh`) et ne peut jamais faire échouer une porte. Section 1 : chaque exigence des spécifications, avec ses couvertures RÉELLEMENT trouvées par balayage du dépôt (pas seulement les `Needs:` déclarés). Section 2 : son inverse, les fichiers d'outillage sans aucune trace de traçabilité — une liste de revue, pas un verdict.

## 1. Exigences → couvertures

### spec/02-exigences/android.md

#### `req~compte-systeme-dedie~1`

- Niveau normatif : DOIT
- Needs: impl, mtest
- Couvertures réelles (9) :
  - `impl` — android/app/build.gradle.kts:2
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/UnicontactsApp.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/compte/Authentificateur.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/compte/Compte.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/ActivitePrincipale.kt:4
  - `impl` — android/build.gradle.kts:2
  - `impl` — android/settings.gradle.kts:2
  - `impl` — tools/android.sh:3
  - `impl` — tools/bootstrap.d/70-android.sh:3

#### `req~ecriture-sous-compte-unique~1`

- Niveau normatif : DOIT
- Needs: impl, mtest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/synchro/EcrivainContacts.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/synchro/LignesContacts.kt:4
  - `impl` — android/app/src/test/java/fr/lemesre/unicontacts/synchro/LignesContactsTest.kt:2
  - `impl` — crates/ffi/src/lib.rs:11
  - `impl` — crates/ffi/src/lib.rs:370

#### `req~synchronisation-directe~1`

- Niveau normatif : DOIT
- Needs: impl, mtest
- Couvertures réelles (10) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/sources/Coffre.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/sources/ConfigurationsSources.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/synchro/AdaptateurSynchro.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/DialogueIdentifiants.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranAjoutCarnet.kt:6
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranSources.kt:3
  - `impl` — android/app/src/test/java/fr/lemesre/unicontacts/sources/ConfigurationsSourcesTest.kt:2
  - `impl` — crates/ffi/src/bin/uniffi-bindgen.rs:4
  - `impl` — crates/ffi/src/lib.rs:10
  - `impl` — crates/ffi/src/lib.rs:1420

#### `req~presentation-des-contacts~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (6) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/Composants.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranListe.kt:7
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/ElementsListe.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/LignesReglage.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/Theme.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/ui/ElementsListeTest.kt:1

#### `req~edition-par-blocs~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (12) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/DialogueSaisie.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranEdition.kt:6
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/RouesDate.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/SaisieFiche.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/TypesValeur.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/ui/RouesDateTest.kt:1
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/ui/SaisieFicheTest.kt:2
  - `impl` — crates/ffi/src/lib.rs:494
  - `utest` — crates/ffi/src/lib.rs:1941
  - `utest` — crates/ffi/src/lib.rs:1968
  - `utest` — crates/ffi/src/lib.rs:2122
  - `impl` — crates/ffi/src/saisie.rs:2

#### `req~portrait-du-telephone~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (3) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/photos/PhotosTelephone.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/Composants.kt:217
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/photos/PhotosTelephoneTest.kt:1

#### `req~numeros-lisibles~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/canaux/Numeros.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/canaux/CanauxTest.kt:4

#### `req~consultation-avant-edition~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (4) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranEdition.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranFiche.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/SaisieFiche.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/ui/SaisieFicheTest.kt:1

#### `req~partage-d-un-contact~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/partage/Partage.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/partage/PartageTest.kt:1
  - `impl` — crates/core/src/vcard/ecriture.rs:399
  - `impl` — crates/ffi/src/lib.rs:407
  - `utest` — crates/ffi/src/lib.rs:2093

#### `req~raccourci-d-accueil~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/partage/Raccourci.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/partage/PartageTest.kt:2

#### `req~adresse-sur-une-carte~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/canaux/Lieux.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/canaux/LieuxTest.kt:1

#### `req~ordre-des-noms~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (6) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/ReglageNoms.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/ui/ElementsListeTest.kt:19
  - `impl` — crates/core/src/noms.rs:24
  - `utest` — crates/core/src/noms.rs:113
  - `impl` — crates/ffi/src/lib.rs:339
  - `utest` — crates/ffi/src/lib.rs:2015

### spec/02-exigences/canaux.md

#### `req~canaux-par-identifiant~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (7) :
  - `impl` — crates/core/src/canaux.rs:10
  - `impl` — crates/core/src/canaux.rs:205
  - `impl` — crates/core/src/canaux.rs:283
  - `utest` — crates/core/src/canaux/tests.rs:37
  - `utest` — crates/core/src/canaux/tests.rs:59
  - `utest` — crates/core/src/canaux/tests.rs:80
  - `impl` — crates/ffi/src/lib.rs:893

#### `req~classements-pro-perso~2`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (8) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranMoyensPreferes.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/ui/MoyensPreferesTest.kt:1
  - `impl` — crates/core/src/canaux.rs:370
  - `impl` — crates/core/src/canaux.rs:398
  - `impl` — crates/core/src/canaux.rs:425
  - `utest` — crates/core/src/canaux/tests.rs:113
  - `utest` — crates/core/src/canaux/tests.rs:141
  - `impl` — crates/ffi/src/lib.rs:944

#### `req~note-par-canal~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (6) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranCanaux.kt:6
  - `impl` — crates/core/src/canaux.rs:206
  - `impl` — crates/core/src/canaux.rs:342
  - `utest` — crates/core/src/canaux/tests.rs:211
  - `utest` — crates/core/src/canaux/tests.rs:228
  - `impl` — crates/ffi/src/lib.rs:927

#### `req~detection-assistee-canaux~2`

- Niveau normatif : DOIT
- Needs: impl, mtest
- Couvertures réelles (6) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/canaux/ApplicationsMessageries.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/canaux/DetectionCanaux.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/canaux/LecteurMessageries.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranCanaux.kt:5
  - `impl` — android/app/src/test/java/fr/lemesre/unicontacts/canaux/CanauxTest.kt:3
  - `impl` — crates/ffi/src/lib.rs:894

#### `req~actions-triees-par-preference~2`

- Niveau normatif : DOIT
- Needs: impl, mtest
- Couvertures réelles (4) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/canaux/ActionsCanaux.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranCanaux.kt:4
  - `impl` — android/app/src/test/java/fr/lemesre/unicontacts/canaux/CanauxTest.kt:2
  - `impl` — crates/ffi/src/modele.rs:917

#### `req~filtre-par-canal~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranGroupes.kt:8
  - `impl` — crates/core/src/canaux.rs:442
  - `utest` — crates/core/src/canaux/tests.rs:245
  - `utest` — crates/core/src/canaux/tests.rs:261
  - `impl` — crates/core/src/groupes.rs:360

### spec/02-exigences/dates.md

#### `req~types-de-dates~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (9) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranDates.kt:3
  - `impl` — crates/core/src/dates.rs:8
  - `impl` — crates/core/src/dates.rs:418
  - `utest` — crates/core/src/dates/tests.rs:84
  - `utest` — crates/core/src/dates/tests.rs:112
  - `utest` — crates/core/src/dates/tests.rs:146
  - `utest` — crates/core/src/dates/tests.rs:330
  - `utest` — crates/core/src/synchronisation/tests.rs:1326
  - `impl` — crates/ffi/src/lib.rs:720

#### `req~fete-du-prenom-proposee~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (8) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranDates.kt:4
  - `impl` — crates/core/src/dates.rs:357
  - `impl` — crates/core/src/dates.rs:489
  - `utest` — crates/core/src/dates/tests.rs:192
  - `utest` — crates/core/src/dates/tests.rs:208
  - `utest` — crates/core/src/dates/tests.rs:232
  - `impl` — crates/ffi/src/lib.rs:757
  - `impl` — tools/fetes.sh:17

#### `req~vue-a-venir~1`

- Niveau normatif : DOIT
- Needs: impl, mtest
- Couvertures réelles (3) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranAVenir.kt:3
  - `impl` — crates/core/src/dates.rs:518
  - `impl` — crates/ffi/src/lib.rs:776

#### `req~synchronisation-dates~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (7) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/synchro/LignesContacts.kt:6
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/synchro/LignesContactsTest.kt:4
  - `utest` — crates/core/src/synchronisation/tests.rs:1267
  - `utest` — crates/core/src/synchronisation/tests.rs:1285
  - `utest` — crates/core/src/synchronisation/tests.rs:1306
  - `utest` — crates/core/src/synchronisation/tests.rs:1325
  - `impl` — crates/core/src/vcard/dates.rs:6

#### `req~dates-dans-l-agenda~1`

- Niveau normatif : DOIT
- Needs: impl, mtest
- Couvertures réelles : — À COUVRIR

### spec/02-exigences/file-decisions.md

#### `req~contenu-decision~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (2) :
  - `impl` — crates/core/src/decisions.rs:120
  - `utest` — crates/core/src/decisions.rs:234

#### `req~boite-de-decisions~1`

- Niveau normatif : DOIT
- Needs: impl, mtest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/ActivitePrincipale.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranListe.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcransDecisions.kt:3
  - `impl` — crates/ffi/src/lib.rs:1328
  - `impl` — crates/ffi/src/lib.rs:1340

#### `req~vue-comparee~1`

- Niveau normatif : DOIT
- Needs: impl, mtest
- Couvertures réelles (3) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcransDecisions.kt:4
  - `impl` — crates/ffi/src/lib.rs:1341
  - `impl` — crates/ffi/src/modele.rs:2

#### `req~actions-de-resolution~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (6) :
  - `impl` — crates/core/src/decisions.rs:170
  - `utest` — crates/core/src/decisions.rs:261
  - `utest` — crates/core/src/decisions.rs:279
  - `impl` — crates/core/src/referentiel.rs:287
  - `utest` — crates/core/src/referentiel/tests.rs:141
  - `utest` — crates/core/src/synchronisation/tests.rs:408

#### `req~report-decision~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (3) :
  - `impl` — crates/core/src/referentiel.rs:204
  - `utest` — crates/core/src/referentiel/tests.rs:91
  - `utest` — crates/core/src/referentiel/tests.rs:109

#### `req~resolution-par-lot~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (4) :
  - `impl` — crates/core/src/referentiel.rs:220
  - `impl` — crates/core/src/referentiel.rs:269
  - `utest` — crates/core/src/referentiel/tests.rs:304
  - `utest` — crates/core/src/referentiel/tests.rs:314

#### `req~issues-suppression-detectee~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (6) :
  - `impl` — crates/core/src/decisions.rs:171
  - `utest` — crates/core/src/decisions.rs:298
  - `impl` — crates/core/src/referentiel.rs:338
  - `utest` — crates/core/src/referentiel/tests.rs:362
  - `impl` — crates/core/src/synchronisation.rs:477
  - `utest` — crates/core/src/synchronisation/tests.rs:467

#### `req~portee-suppression-locale~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (3) :
  - `impl` — crates/core/src/referentiel.rs:435
  - `impl` — crates/core/src/referentiel.rs:460
  - `utest` — crates/core/src/referentiel/tests.rs:451

### spec/02-exigences/groupes.md

#### `req~appartenance-multiple~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranGroupes.kt:4
  - `impl` — crates/core/src/groupes.rs:9
  - `impl` — crates/core/src/groupes.rs:220
  - `utest` — crates/core/src/groupes/tests.rs:59
  - `impl` — crates/ffi/src/lib.rs:991

#### `req~groupes-hierarchiques~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (9) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranGroupes.kt:5
  - `impl` — crates/core/src/groupes.rs:10
  - `impl` — crates/core/src/groupes.rs:192
  - `impl` — crates/core/src/groupes.rs:264
  - `impl` — crates/core/src/groupes.rs:322
  - `utest` — crates/core/src/groupes/tests.rs:89
  - `utest` — crates/core/src/groupes/tests.rs:107
  - `impl` — crates/ffi/src/lib.rs:974
  - `impl` — crates/ffi/src/lib.rs:1024

#### `req~filtre-par-groupes~2`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (9) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranGroupes.kt:6
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranListe.kt:6
  - `impl` — crates/core/src/groupes.rs:130
  - `impl` — crates/core/src/groupes.rs:359
  - `utest` — crates/core/src/groupes/tests.rs:166
  - `utest` — crates/core/src/groupes/tests.rs:178
  - `utest` — crates/core/src/groupes/tests.rs:191
  - `utest` — crates/core/src/groupes/tests.rs:204
  - `impl` — crates/ffi/src/lib.rs:1055

#### `req~groupes-en-categories~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (5) :
  - `utest` — crates/core/src/synchronisation/tests.rs:1134
  - `utest` — crates/core/src/synchronisation/tests.rs:1152
  - `impl` — crates/core/src/vcard/ecriture.rs:270
  - `impl` — crates/core/src/vcard/ecriture.rs:486
  - `impl` — crates/core/src/vcard/ecriture.rs:514

#### `req~renommage-groupe-operation-unique~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranGroupes.kt:7
  - `impl` — crates/core/src/groupes.rs:263
  - `utest` — crates/core/src/groupes/tests.rs:230
  - `utest` — crates/core/src/synchronisation/tests.rs:1197
  - `impl` — crates/ffi/src/lib.rs:1008

### spec/02-exigences/liste.md

#### `req~favoris~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (10) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/ElementsListe.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/ui/ElementsListeTest.kt:44
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/ui/ElementsListeTest.kt:55
  - `impl` — crates/core/src/suivi.rs:73
  - `impl` — crates/core/src/suivi.rs:79
  - `utest` — crates/core/src/suivi.rs:96
  - `utest` — crates/core/src/suivi.rs:114
  - `utest` — crates/core/src/suivi.rs:128
  - `impl` — crates/ffi/src/lib.rs:654
  - `impl` — crates/ffi/src/lib.rs:671

#### `req~balayage~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/Balayage.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/ui/BalayageTest.kt:2

#### `req~ecrire-a-plusieurs~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (4) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/canaux/Destinataires.kt:2
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/Selection.kt:2
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/ui/ElementsListeTest.kt:63
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/ui/SelectionTest.kt:2

#### `req~choix-des-champs-partages~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (8) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/partage/Partage.kt:35
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/DialoguePartage.kt:2
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/partage/PartageTest.kt:52
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/partage/PartageTest.kt:64
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/partage/PartageTest.kt:72
  - `impl` — crates/core/src/fiche.rs:176
  - `impl` — crates/ffi/src/lib.rs:408
  - `utest` — crates/ffi/src/lib.rs:2047

### spec/02-exigences/photos.md

#### `req~fournisseurs-desactives-par-defaut~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles : — À COUVRIR

#### `req~recuperation-a-la-demande~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles : — À COUVRIR

#### `req~lancement-recuperation~1`

- Niveau normatif : DOIT
- Needs: impl, mtest
- Couvertures réelles : — À COUVRIR

#### `req~revue-des-photos-recuperees~1`

- Niveau normatif : DOIT
- Needs: impl, mtest
- Couvertures réelles : — À COUVRIR

#### `req~photos-candidates~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles : — À COUVRIR

#### `req~photo-poussee-redimensionnee~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles : — À COUVRIR

#### `req~photo-manuelle~1`

- Niveau normatif : DOIT
- Needs: impl, mtest
- Couvertures réelles : — À COUVRIR

### spec/02-exigences/rappels.md

#### `req~rappels-d-anniversaire~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (10) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/rappels/Rappels.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/rappels/RecepteurRappels.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/rappels/ReglageRappels.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranRappels.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/rappels/RappelsTest.kt:2
  - `impl` — crates/core/src/rappels.rs:4
  - `utest` — crates/core/src/rappels.rs:171
  - `utest` — crates/core/src/rappels.rs:191
  - `utest` — crates/core/src/rappels.rs:206
  - `impl` — crates/ffi/src/lib.rs:788

#### `req~exception-de-rappel~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranRappels.kt:4
  - `impl` — crates/core/src/rappels.rs:5
  - `utest` — crates/core/src/rappels.rs:148
  - `utest` — crates/core/src/suivi.rs:142
  - `impl` — crates/ffi/src/lib.rs:876

#### `req~a-venir-triee-et-cherchee~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranAVenir.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/ui/AVenirTest.kt:2

#### `req~signes-de-naissance~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (6) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranAVenir.kt:169
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranDates.kt:87
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranRappels.kt:141
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/ui/AVenirTest.kt:45
  - `impl` — crates/core/src/signes.rs:3
  - `utest` — crates/core/src/signes.rs:91

#### `req~qui-recontacter~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (9) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/partage/Relais.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranRecontacter.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/ui/RecontacterTest.kt:2
  - `impl` — crates/core/src/recontacter.rs:5
  - `utest` — crates/core/src/recontacter.rs:143
  - `impl` — crates/ffi/src/lib.rs:805
  - `impl` — crates/ffi/src/lib.rs:831
  - `impl` — crates/ffi/src/lib.rs:846
  - `impl` — crates/ffi/src/lib.rs:861

#### `req~widgets~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/widget/Widgets.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/widget/WidgetsTest.kt:2

### spec/02-exigences/referentiel.md

#### `req~fiche-maitre-identifiant-stable~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (9) :
  - `impl` — crates/core/src/fiche.rs:129
  - `impl` — crates/core/src/fiche.rs:315
  - `utest` — crates/core/src/fiche.rs:333
  - `utest` — crates/core/src/fiche.rs:347
  - `utest` — crates/core/src/fiche.rs:359
  - `impl` — crates/core/src/identifiants.rs:52
  - `utest` — crates/core/src/identifiants.rs:70
  - `impl` — crates/core/src/stockage.rs:346
  - `utest` — crates/core/src/stockage/tests.rs:154

#### `req~provenance-par-champ~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (10) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranFiche.kt:306
  - `impl` — crates/core/src/champ.rs:127
  - `impl` — crates/core/src/fiche.rs:198
  - `impl` — crates/core/src/fiche.rs:240
  - `impl` — crates/core/src/fiche.rs:270
  - `utest` — crates/core/src/fiche.rs:375
  - `utest` — crates/core/src/fiche.rs:399
  - `impl` — crates/core/src/stockage.rs:347
  - `utest` — crates/core/src/stockage/tests.rs:155
  - `impl` — crates/core/src/temps.rs:11

#### `req~conservation-proprietes-inconnues~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (6) :
  - `impl` — crates/core/src/stockage.rs:348
  - `utest` — crates/core/src/stockage/tests.rs:156
  - `impl` — crates/core/src/vcard/ecriture.rs:249
  - `impl` — crates/core/src/vcard/ecriture.rs:267
  - `utest` — crates/core/src/vcard/tests.rs:363
  - `utest` — crates/core/src/vcard/tests.rs:381

#### `req~vcard-3-et-4~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (8) :
  - `impl` — crates/core/src/vcard/ecriture.rs:224
  - `impl` — crates/core/src/vcard/ecriture.rs:250
  - `impl` — crates/core/src/vcard/ecriture.rs:268
  - `impl` — crates/core/src/vcard/lecture.rs:25
  - `impl` — crates/core/src/vcard/mod.rs:8
  - `utest` — crates/core/src/vcard/tests.rs:249
  - `utest` — crates/core/tests/vcard_reference.rs:35
  - `utest` — crates/core/tests/vcard_reference.rs:55

#### `req~coeur-independant-android~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (2) :
  - `impl` — crates/core/src/lib.rs:8
  - `utest` — crates/core/src/lib.rs:50

### spec/02-exigences/relations.md

#### `req~fiche-moi~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (7) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranFiche.kt:5
  - `impl` — crates/core/src/relations.rs:368
  - `utest` — crates/core/src/relations/tests.rs:31
  - `utest` — crates/core/src/relations/tests.rs:46
  - `impl` — crates/ffi/src/lib.rs:607
  - `impl` — crates/ffi/src/lib.rs:622
  - `utest` — crates/ffi/src/lib.rs:1739

#### `req~liens-types~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (6) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranRelations.kt:4
  - `impl` — crates/core/src/relations.rs:8
  - `impl` — crates/core/src/relations.rs:511
  - `utest` — crates/core/src/relations/tests.rs:74
  - `utest` — crates/core/src/relations/tests.rs:94
  - `impl` — crates/ffi/src/lib.rs:520

#### `req~reciproques-automatiques~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (11) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranRelations.kt:5
  - `impl` — crates/core/src/relations.rs:114
  - `impl` — crates/core/src/relations.rs:302
  - `impl` — crates/core/src/relations.rs:512
  - `impl` — crates/core/src/relations.rs:534
  - `utest` — crates/core/src/relations/tests.rs:179
  - `utest` — crates/core/src/relations/tests.rs:199
  - `utest` — crates/core/src/relations/tests.rs:219
  - `utest` — crates/core/src/relations/tests.rs:238
  - `impl` — crates/ffi/src/lib.rs:521
  - `impl` — crates/ffi/src/lib.rs:695

#### `req~reciproques-deduites~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (11) :
  - `impl` — crates/core/src/relations.rs:131
  - `impl` — crates/core/src/relations.rs:425
  - `utest` — crates/core/src/relations/tests.rs:374
  - `utest` — crates/core/src/relations/tests.rs:398
  - `utest` — crates/core/src/relations/tests.rs:421
  - `utest` — crates/core/src/relations/tests.rs:436
  - `utest` — crates/core/src/relations/tests.rs:448
  - `utest` — crates/core/src/relations/tests.rs:463
  - `utest` — crates/core/src/relations/tests.rs:489
  - `utest` — crates/core/src/relations/tests.rs:505
  - `utest` — crates/core/src/relations/tests.rs:527

#### `req~lien-par-identifiant-maitre~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (4) :
  - `impl` — crates/core/src/relations.rs:9
  - `utest` — crates/core/src/relations/tests.rs:315
  - `utest` — crates/core/src/relations/tests.rs:335
  - `utest` — crates/core/src/synchronisation/tests.rs:920

#### `req~relations-sans-fiche~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (7) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranRelations.kt:6
  - `impl` — crates/core/src/relations.rs:452
  - `utest` — crates/core/src/synchronisation/tests.rs:1002
  - `utest` — crates/core/src/synchronisation/tests.rs:1025
  - `utest` — crates/core/src/synchronisation/tests.rs:1039
  - `impl` — crates/core/src/vcard/relations.rs:154
  - `impl` — crates/ffi/src/modele.rs:889

#### `req~relier-une-relation~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (10) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranRelations.kt:7
  - `impl` — crates/core/src/relations/reliure.rs:7
  - `utest` — crates/core/src/relations/tests.rs:583
  - `utest` — crates/core/src/relations/tests.rs:595
  - `utest` — crates/core/src/relations/tests.rs:612
  - `utest` — crates/core/src/synchronisation/tests.rs:1053
  - `utest` — crates/core/src/synchronisation/tests.rs:1094
  - `utest` — crates/core/src/synchronisation/tests.rs:1673
  - `impl` — crates/ffi/src/lib.rs:559
  - `impl` — crates/ffi/src/lib.rs:585

#### `req~section-proches~1`

- Niveau normatif : DOIT
- Needs: impl, mtest
- Couvertures réelles (3) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranListe.kt:5
  - `impl` — crates/core/src/relations.rs:489
  - `impl` — crates/ffi/src/lib.rs:637

#### `req~synchronisation-relations~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (14) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/synchro/LignesContacts.kt:5
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/synchro/LignesContactsTest.kt:3
  - `impl` — crates/core/src/synchronisation.rs:565
  - `utest` — crates/core/src/synchronisation/tests.rs:790
  - `utest` — crates/core/src/synchronisation/tests.rs:814
  - `utest` — crates/core/src/synchronisation/tests.rs:835
  - `utest` — crates/core/src/synchronisation/tests.rs:866
  - `utest` — crates/core/src/synchronisation/tests.rs:887
  - `utest` — crates/core/src/synchronisation/tests.rs:919
  - `utest` — crates/core/src/synchronisation/tests.rs:953
  - `utest` — crates/core/src/synchronisation/tests.rs:1110
  - `impl` — crates/core/src/vcard/ecriture.rs:269
  - `impl` — crates/core/src/vcard/relations.rs:3
  - `impl` — crates/ffi/src/modele.rs:962

### spec/02-exigences/sauvegarde.md

#### `req~sauvegarde-chiffree~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (10) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/sauvegarde/Archive.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/sauvegarde/Enveloppe.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/sauvegarde/SauvegardeTest.kt:17
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/sauvegarde/SauvegardeTest.kt:26
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/sauvegarde/SauvegardeTest.kt:39
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/sauvegarde/SauvegardeTest.kt:49
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/sauvegarde/SauvegardeTest.kt:133
  - `impl` — crates/core/src/stockage.rs:286
  - `utest` — crates/core/src/stockage/tests.rs:262
  - `impl` — crates/ffi/src/lib.rs:293

#### `req~sauvegarde-automatique~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/sauvegarde/Sauvegardes.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/sauvegarde/TravailSauvegarde.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranSauvegarde.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/sauvegarde/SauvegardeTest.kt:76
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/sauvegarde/SauvegardeTest.kt:122

#### `req~restauration-complete~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (15) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/sauvegarde/Archive.kt:71
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/sauvegarde/Archive.kt:87
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/sauvegarde/Sauvegardes.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranSauvegarde.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/sauvegarde/SauvegardeTest.kt:60
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/sauvegarde/SauvegardeTest.kt:86
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/sauvegarde/SauvegardeTest.kt:101
  - `impl` — crates/core/src/stockage.rs:301
  - `utest` — crates/core/src/stockage/tests.rs:263
  - `utest` — crates/core/src/stockage/tests.rs:277
  - `utest` — crates/core/src/stockage/tests.rs:292
  - `impl` — crates/ffi/src/lib.rs:150
  - `impl` — crates/ffi/src/lib.rs:315
  - `utest` — crates/ffi/src/lib.rs:1641
  - `utest` — crates/ffi/src/lib.rs:1691

#### `req~corbeille-de-trente-jours~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (13) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranCorbeille.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/ui/CorbeilleTest.kt:9
  - `impl` — crates/core/src/corbeille.rs:69
  - `impl` — crates/core/src/corbeille.rs:79
  - `impl` — crates/core/src/corbeille.rs:233
  - `utest` — crates/core/src/corbeille/tests.rs:42
  - `utest` — crates/core/src/corbeille/tests.rs:57
  - `utest` — crates/core/src/corbeille/tests.rs:68
  - `utest` — crates/core/src/stockage/tests.rs:404
  - `impl` — crates/ffi/src/lib.rs:103
  - `impl` — crates/ffi/src/lib.rs:228
  - `impl` — crates/ffi/src/lib.rs:267
  - `impl` — crates/ffi/src/lib.rs:281

#### `req~restauration-d-une-fiche~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (13) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranCorbeille.kt:4
  - `impl` — crates/core/src/corbeille.rs:141
  - `utest` — crates/core/src/corbeille/tests.rs:85
  - `utest` — crates/core/src/corbeille/tests.rs:100
  - `utest` — crates/core/src/corbeille/tests.rs:118
  - `utest` — crates/core/src/corbeille/tests.rs:136
  - `utest` — crates/core/src/corbeille/tests.rs:154
  - `utest` — crates/core/src/corbeille/tests.rs:168
  - `utest` — crates/core/src/corbeille/tests.rs:204
  - `utest` — crates/core/src/corbeille/tests.rs:220
  - `utest` — crates/core/src/corbeille/tests.rs:238
  - `utest` — crates/core/src/corbeille/tests.rs:257
  - `impl` — crates/ffi/src/lib.rs:252

#### `req~restauration-sur-un-autre-appareil~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (6) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/sauvegarde/Archive.kt:92
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/sauvegarde/Sauvegardes.kt:5
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/sauvegarde/SauvegardeTest.kt:113
  - `impl` — crates/core/src/retrait.rs:137
  - `impl` — crates/ffi/src/lib.rs:316
  - `utest` — crates/ffi/src/lib.rs:1662

### spec/02-exigences/synchronisation.md

#### `req~source-carddav~1`

- Niveau normatif : DOIT
- Needs: impl, itest
- Couvertures réelles (19) :
  - `impl` — crates/carddav/src/client.rs:104
  - `impl` — crates/carddav/src/client.rs:274
  - `impl` — crates/carddav/src/client.rs:288
  - `impl` — crates/carddav/src/client.rs:314
  - `impl` — crates/carddav/src/lib.rs:11
  - `impl` — crates/carddav/src/multistatus.rs:53
  - `impl` — crates/carddav/src/synchro.rs:89
  - `impl` — crates/carddav/src/synchro.rs:118
  - `impl` — crates/carddav/src/synchro.rs:176
  - `impl` — crates/carddav/src/synchro.rs:223
  - `itest` — crates/carddav/src/synchro/tests.rs:4
  - `itest` — crates/carddav/tests/radicale.rs:177
  - `itest` — crates/carddav/tests/radicale.rs:213
  - `itest` — crates/carddav/tests/radicale.rs:238
  - `itest` — crates/carddav/tests/radicale.rs:297
  - `itest` — crates/carddav/tests/radicale.rs:325
  - `itest` — crates/carddav/tests/radicale.rs:349
  - `itest` — tools/bootstrap.d/60-python.sh:3
  - `itest` — tools/radicale.sh:3

#### `req~source-google~1`

- Niveau normatif : DOIT
- Needs: impl, utest, itest, mtest
- Couvertures réelles (22) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/sources/ConfigurationsSources.kt:6
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/sources/RetourGoogle.kt:6
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/synchro/AdaptateurSynchro.kt:7
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/SectionGoogle.kt:4
  - `impl` — crates/carddav/src/client.rs:120
  - `impl` — crates/carddav/src/client.rs:143
  - `impl` — crates/carddav/src/client.rs:207
  - `utest` — crates/carddav/src/client.rs:446
  - `utest` — crates/carddav/src/client.rs:458
  - `utest` — crates/carddav/src/client.rs:468
  - `impl` — crates/carddav/src/multistatus.rs:74
  - `utest` — crates/carddav/src/multistatus.rs:230
  - `impl` — crates/carddav/src/oauth.rs:137
  - `impl` — crates/carddav/src/oauth.rs:168
  - `impl` — crates/carddav/src/oauth.rs:185
  - `utest` — crates/carddav/src/oauth/tests.rs:1
  - `itest` — crates/carddav/tests/radicale.rs:366
  - `impl` — crates/ffi/src/lib.rs:1445
  - `impl` — crates/ffi/src/lib.rs:1468
  - `impl` — crates/ffi/src/lib.rs:1494
  - `utest` — crates/ffi/src/lib.rs:2395
  - `utest` — crates/ffi/src/lib.rs:2414

#### `req~import-stockage-local~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (11) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/stockage/ContactsLocaux.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/stockage/StockageLocal.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/SectionStockageLocal.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/stockage/ContactsLocauxTest.kt:3
  - `impl` — crates/core/src/import.rs:129
  - `impl` — crates/core/src/import.rs:153
  - `utest` — crates/core/src/import/tests.rs:1
  - `impl` — crates/ffi/src/lib.rs:1188
  - `impl` — crates/ffi/src/lib.rs:1275
  - `impl` — crates/ffi/src/lib.rs:1316
  - `utest` — crates/ffi/src/lib.rs:2359

#### `req~source-sim-lecture-seule~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (7) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/stockage/CarteSim.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/synchro/AdaptateurSynchro.kt:6
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranSources.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/SectionStockageLocal.kt:5
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/stockage/EntreesSimTest.kt:2
  - `impl` — crates/core/src/import.rs:130
  - `utest` — crates/core/src/import/tests.rs:2

#### `req~reglages-par-source~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (9) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/DialogueReglages.kt:4
  - `impl` — crates/core/src/reglages.rs:56
  - `impl` — crates/core/src/reglages.rs:133
  - `impl` — crates/core/src/reglages.rs:214
  - `utest` — crates/core/src/reglages.rs:335
  - `impl` — crates/core/src/synchronisation.rs:274
  - `utest` — crates/core/src/synchronisation/tests.rs:308
  - `impl` — crates/ffi/src/lib.rs:1132
  - `utest` — crates/ffi/src/lib.rs:1781

#### `req~decouverte-du-carnet~1`

- Niveau normatif : DOIT
- Needs: impl, utest, itest, mtest
- Couvertures réelles (8) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/sources/Fournisseurs.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/ChampsConnexion.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranAjoutCarnet.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/sources/FournisseursTest.kt:1
  - `impl` — crates/carddav/src/decouverte.rs:7
  - `utest` — crates/carddav/src/decouverte/tests.rs:1
  - `itest` — crates/carddav/tests/radicale.rs:403
  - `impl` — crates/ffi/src/lib.rs:174

#### `req~ajout-en-lecture-seule~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (3) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranAjoutCarnet.kt:5
  - `impl` — crates/ffi/src/lib.rs:1159
  - `utest` — crates/ffi/src/lib.rs:1757

#### `req~retrait-d-une-source~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (17) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/sources/ConfigurationsSources.kt:70
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranRetrait.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/SortsRetrait.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/ui/SortsRetraitTest.kt:2
  - `impl` — crates/core/src/reglages.rs:146
  - `impl` — crates/core/src/retrait.rs:63
  - `impl` — crates/core/src/retrait.rs:96
  - `utest` — crates/core/src/retrait/tests.rs:112
  - `utest` — crates/core/src/retrait/tests.rs:142
  - `utest` — crates/core/src/retrait/tests.rs:173
  - `utest` — crates/core/src/retrait/tests.rs:190
  - `utest` — crates/core/src/retrait/tests.rs:228
  - `utest` — crates/core/src/retrait/tests.rs:327
  - `utest` — crates/core/src/retrait/tests.rs:416
  - `impl` — crates/core/src/vcard/ecriture.rs:361
  - `impl` — crates/ffi/src/lib.rs:1204
  - `impl` — crates/ffi/src/lib.rs:1242

#### `req~autorite-par-champ~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (9) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/DialogueReglages.kt:5
  - `utest` — crates/core/src/fusion.rs:514
  - `impl` — crates/core/src/reglages.rs:215
  - `impl` — crates/core/src/reglages.rs:241
  - `impl` — crates/core/src/reglages.rs:267
  - `utest` — crates/core/src/reglages.rs:444
  - `utest` — crates/core/src/reglages.rs:485
  - `utest` — crates/core/src/reglages.rs:497
  - `impl` — crates/ffi/src/lib.rs:1133

#### `req~source-de-reference-unique~2`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (9) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/DialogueReglages.kt:6
  - `impl` — crates/core/src/reglages.rs:186
  - `impl` — crates/core/src/reglages.rs:216
  - `impl` — crates/core/src/reglages.rs:242
  - `utest` — crates/core/src/reglages.rs:369
  - `utest` — crates/core/src/reglages.rs:405
  - `utest` — crates/core/src/reglages.rs:426
  - `utest` — crates/core/src/reglages.rs:459
  - `utest` — crates/ffi/src/lib.rs:1807

#### `req~autorite-de-la-reference~2`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (6) :
  - `impl` — crates/core/src/fusion.rs:81
  - `utest` — crates/core/src/fusion.rs:513
  - `impl` — crates/core/src/reglages.rs:290
  - `utest` — crates/core/src/reglages.rs:538
  - `utest` — crates/core/src/reglages.rs:549
  - `utest` — crates/core/src/synchronisation/tests.rs:378

#### `req~fusion-trois-voies~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (4) :
  - `impl` — crates/core/src/fusion.rs:45
  - `utest` — crates/core/src/fusion.rs:283
  - `utest` — crates/core/src/fusion.rs:296
  - `utest` — crates/core/src/fusion.rs:309

#### `req~modification-unilaterale-appliquee~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (3) :
  - `impl` — crates/core/src/fusion.rs:60
  - `utest` — crates/core/src/fusion.rs:339
  - `utest` — crates/core/src/fusion.rs:355

#### `req~divergence-soumise-a-decision~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (5) :
  - `impl` — crates/core/src/fusion.rs:82
  - `utest` — crates/core/src/fusion.rs:400
  - `impl` — crates/core/src/synchronisation.rs:273
  - `utest` — crates/core/src/synchronisation/tests.rs:103
  - `utest` — crates/core/src/synchronisation/tests.rs:154

#### `req~multivalues-par-valeur-normalisee~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (4) :
  - `impl` — crates/core/src/fusion.rs:201
  - `utest` — crates/core/src/fusion.rs:436
  - `impl` — crates/core/src/normalisation.rs:18
  - `utest` — crates/core/src/normalisation.rs:149

#### `req~numero-unique-par-fiche~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (4) :
  - `impl` — crates/core/src/fiche.rs:87
  - `utest` — crates/core/src/synchronisation/tests.rs:1439
  - `utest` — crates/core/src/synchronisation/tests.rs:1455
  - `utest` — crates/core/src/synchronisation/tests.rs:1475

#### `req~type-d-une-valeur-propage~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (3) :
  - `impl` — crates/core/src/fiche.rs:241
  - `impl` — crates/core/src/fusion.rs:110
  - `utest` — crates/core/src/synchronisation/tests.rs:1381

#### `req~type-personnalise~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (9) :
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/stockage/ContactsLocaux.kt:74
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/synchro/LignesContacts.kt:157
  - `impl` — android/app/src/main/java/fr/lemesre/unicontacts/ui/EcranEdition.kt:284
  - `utest` — android/app/src/test/java/fr/lemesre/unicontacts/ui/SaisieFicheTest.kt:102
  - `utest` — crates/core/src/retrait/tests.rs:249
  - `utest` — crates/core/src/synchronisation/tests.rs:1568
  - `utest` — crates/core/src/synchronisation/tests.rs:1578
  - `impl` — crates/core/src/vcard/ecriture.rs:75
  - `impl` — crates/core/src/vcard/mod.rs:299

#### `req~synchronisation-non-bloquante~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (2) :
  - `impl` — crates/core/src/synchronisation.rs:106
  - `utest` — crates/core/src/synchronisation/tests.rs:233

#### `req~suppression-sans-destruction~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (2) :
  - `impl` — crates/core/src/synchronisation.rs:476
  - `utest` — crates/core/src/synchronisation/tests.rs:445

#### `req~detection-doublons~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (4) :
  - `impl` — crates/core/src/doublons.rs:47
  - `utest` — crates/core/src/doublons.rs:128
  - `utest` — crates/core/src/doublons.rs:143
  - `utest` — crates/core/src/synchronisation/tests.rs:624

#### `req~traitement-des-doublons~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (3) :
  - `impl` — crates/core/src/synchronisation.rs:409
  - `utest` — crates/core/src/synchronisation/tests.rs:552
  - `utest` — crates/core/src/synchronisation/tests.rs:605

### Bilan (couvertures réelles)

87/95 exigence(s) testable(s) couverte(s) par au moins une trace réelle (91.6 %) — 8 à couvrir.

## 2. L'inverse — outillage sans exigence

Fichiers d'outillage (`tools/`, hooks git, gabarits de forge) qui ne portent AUCUN tag de traçabilité (`->req~…`). **Avertissement honnête** : l'absence de tag ne prouve PAS l'absence d'exigence — un fichier peut très bien servir une exigence couverte ailleurs. Cette liste est une liste DE REVUE, pas un verdict. `examples/` et `templates/` en sont exclus (spécification propre, ou identifiants d'exemple seulement — même exclusion qu'OpenFastTrace, `tools/oft.sh`).

### `.githooks` (2)

- `.githooks/commit-msg`
- `.githooks/pre-commit`

### `.github` (2)

- `.github/PULL_REQUEST_TEMPLATE.md`
- `.github/dependabot.yml`

### `.github/ISSUE_TEMPLATE` (4)

- `.github/ISSUE_TEMPLATE/amelioration.yml`
- `.github/ISSUE_TEMPLATE/anomalie.yml`
- `.github/ISSUE_TEMPLATE/config.yml`
- `.github/ISSUE_TEMPLATE/question-ouverte.yml`

### `.github/workflows` (2)

- `.github/workflows/ci.yml`
- `.github/workflows/security.yml`

### `tools` (55)

- `tools/adr-new.sh`
- `tools/audit.sh`
- `tools/automatismes-test.sh`
- `tools/badges.sh`
- `tools/bootstrap-test.sh`
- `tools/bootstrap.sh`
- `tools/bump.sh`
- `tools/checks-test.sh`
- `tools/checks.sh`
- `tools/ci-test.sh`
- `tools/ci.sh`
- `tools/classification.sh`
- `tools/clean-test.sh`
- `tools/clean.sh`
- `tools/derive-test.sh`
- `tools/derive.sh`
- `tools/donnees-test.sh`
- `tools/donnees.sh`
- `tools/gabarit-test.sh`
- `tools/gabarit.sh`
- `tools/gabarit.txt`
- `tools/hygiene-compilation-test.sh`
- `tools/hygiene-compilation.sh`
- `tools/install-git.ps1`
- `tools/install-git.sh`
- `tools/issues.sh`
- `tools/journalisation-test.sh`
- `tools/journalisation.sh`
- `tools/journaux-revisions-editoriales.txt`
- `tools/journaux.sh`
- `tools/lexique.sh`
- `tools/liens-test.sh`
- `tools/liens.sh`
- `tools/locale-test.sh`
- `tools/oft-doublons-test.sh`
- `tools/oft-test.sh`
- `tools/oft.sh`
- `tools/paralleles-test.sh`
- `tools/paralleles.sh`
- `tools/perimetre-test.sh`
- `tools/perimetre.sh`
- `tools/radicale-requirements.txt`
- `tools/rattachement-herites.txt`
- `tools/rattachement-test.sh`
- `tools/releves.sh`
- `tools/revues.sh`
- `tools/rust-kit-test.sh`
- `tools/rust.sh`
- `tools/secrets-test.sh`
- `tools/secrets.sh`
- `tools/setup-test.sh`
- `tools/setup.sh`
- `tools/socle-test.sh`
- `tools/statuts-test.sh`
- `tools/todo.sh`

### `tools/bootstrap.d` (3)

- `tools/bootstrap.d/10-curl.sh`
- `tools/bootstrap.d/20-java.sh`
- `tools/bootstrap.d/50-rust.sh`

### `tools/hooks` (2)

- `tools/hooks/commit-msg.sh`
- `tools/hooks/pre-commit.sh`

**Total : 70/80 fichier(s) d'outillage sans trace de traçabilité.**

