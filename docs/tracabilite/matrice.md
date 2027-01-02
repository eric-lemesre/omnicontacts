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
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/OmniContactsApp.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/compte/Authentificateur.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/compte/Compte.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/ActivitePrincipale.kt:4
  - `impl` — android/build.gradle.kts:2
  - `impl` — android/settings.gradle.kts:2
  - `impl` — tools/android.sh:3
  - `impl` — tools/bootstrap.d/70-android.sh:3

#### `req~ecriture-sous-compte-unique~1`

- Niveau normatif : DOIT
- Needs: impl, mtest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/synchro/EcrivainContacts.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/synchro/LignesContacts.kt:4
  - `impl` — android/app/src/test/java/fr/lemesre/omnicontacts/synchro/LignesContactsTest.kt:2
  - `impl` — crates/ffi/src/lib.rs:11
  - `impl` — crates/ffi/src/lib.rs:616

#### `req~synchronisation-directe~1`

- Niveau normatif : DOIT
- Needs: impl, mtest
- Couvertures réelles (10) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sources/Coffre.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sources/ConfigurationsSources.kt:6
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/synchro/AdaptateurSynchro.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/DialogueIdentifiants.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranAjoutCarnet.kt:6
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranSources.kt:3
  - `impl` — android/app/src/test/java/fr/lemesre/omnicontacts/sources/ConfigurationsSourcesTest.kt:2
  - `impl` — crates/ffi/src/bin/uniffi-bindgen.rs:4
  - `impl` — crates/ffi/src/lib.rs:10
  - `impl` — crates/ffi/src/lib.rs:2577

#### `req~presentation-des-contacts~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (6) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/Composants.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranListe.kt:7
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/ElementsListe.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/LignesReglage.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/Theme.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/ElementsListeTest.kt:1

#### `req~edition-par-blocs~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (12) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/DialogueSaisie.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranEdition.kt:6
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/RouesDate.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/SaisieFiche.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/TypesValeur.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/RouesDateTest.kt:1
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/SaisieFicheTest.kt:2
  - `impl` — crates/ffi/src/lib.rs:740
  - `utest` — crates/ffi/src/lib.rs:3605
  - `utest` — crates/ffi/src/lib.rs:3632
  - `utest` — crates/ffi/src/lib.rs:3823
  - `impl` — crates/ffi/src/saisie.rs:2

#### `req~contact-sans-nom~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (10) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/synchro/LignesContacts.kt:44
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/SaisieFiche.kt:156
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/synchro/LignesContactsTest.kt:97
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/SaisieFicheTest.kt:171
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/SaisieFicheTest.kt:186
  - `utest` — crates/core/src/fichier/tests.rs:117
  - `utest` — crates/core/src/import/tests.rs:432
  - `utest` — crates/core/src/import/tests.rs:468
  - `impl` — crates/core/src/noms.rs:122
  - `impl` — crates/core/src/noms.rs:157

#### `req~saisie-homogene~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/SaisiePleinEcran.kt:4
  - `utest` — crates/ffi/src/lib.rs:3206

#### `req~origines-en-icones~2`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sources/ConfigurationsSources.kt:220
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/Origines.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/OriginesTest.kt:1
  - `impl` — crates/core/src/fiche.rs:338
  - `utest` — crates/ffi/src/lib.rs:3964

#### `req~textes-sans-vide~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/Theme.kt:69
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/ThemeTest.kt:1

#### `req~portrait-du-telephone~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (3) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/photos/PhotosTelephone.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/Composants.kt:249
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/photos/PhotosTelephoneTest.kt:1

#### `req~numeros-lisibles~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/canaux/Numeros.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/canaux/CanauxTest.kt:4

#### `req~format-des-numeros~2`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (4) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/canaux/Drapeaux.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/canaux/Numeros.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/ReglageNoms.kt:178
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/canaux/NumerosTest.kt:1

#### `req~consultation-avant-edition~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (4) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranEdition.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranFiche.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/SaisieFiche.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/SaisieFicheTest.kt:1

#### `req~partage-d-un-contact~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/partage/Partage.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/partage/PartageTest.kt:1
  - `impl` — crates/core/src/vcard/ecriture.rs:403
  - `impl` — crates/ffi/src/lib.rs:653
  - `utest` — crates/ffi/src/lib.rs:3793

#### `req~raccourci-d-accueil~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/partage/Raccourci.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/partage/PartageTest.kt:2

#### `req~adresse-sans-repetition~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (7) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/synchro/Adresses.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranFiche.kt:86
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/synchro/AdressesTest.kt:1
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/SaisieFicheTest.kt:231
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/SaisieFicheTest.kt:249
  - `impl` — crates/core/src/vcard/ecriture.rs:614
  - `utest` — crates/core/src/vcard/tests.rs:411

#### `req~adresse-sur-une-carte~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/canaux/Lieux.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/canaux/LieuxTest.kt:1

#### `req~ordre-des-noms~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (6) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/ReglageNoms.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/ElementsListeTest.kt:23
  - `impl` — crates/core/src/noms.rs:99
  - `utest` — crates/core/src/noms.rs:342
  - `impl` — crates/ffi/src/lib.rs:549
  - `utest` — crates/ffi/src/lib.rs:3707

#### `req~casse-des-noms~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (8) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/ReglageNoms.kt:146
  - `impl` — crates/core/src/noms.rs:23
  - `impl` — crates/core/src/noms.rs:46
  - `utest` — crates/core/src/noms.rs:292
  - `utest` — crates/core/src/noms.rs:307
  - `utest` — crates/core/src/noms.rs:316
  - `utest` — crates/core/src/noms.rs:326
  - `impl` — crates/ffi/src/lib.rs:550

#### `req~applications-dans-leur-tache~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/ActivitePrincipale.kt:165
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/OuverturesTest.kt:1

#### `req~version-signee-installable~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `utest` — tools/android-signature-test.sh:4
  - `impl` — tools/android.sh:81

#### `req~theme-au-choix~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (4) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/OmniContactsApp.kt:96
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/ReglageNoms.kt:134
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/ReglageTheme.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/ReglageThemeTest.kt:2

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
  - `impl` — crates/ffi/src/lib.rs:1583

#### `req~classements-pro-perso~2`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (8) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranMoyensPreferes.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/MoyensPreferesTest.kt:1
  - `impl` — crates/core/src/canaux.rs:370
  - `impl` — crates/core/src/canaux.rs:398
  - `impl` — crates/core/src/canaux.rs:425
  - `utest` — crates/core/src/canaux/tests.rs:113
  - `utest` — crates/core/src/canaux/tests.rs:141
  - `impl` — crates/ffi/src/lib.rs:1664

#### `req~note-par-canal~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (6) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranCanaux.kt:6
  - `impl` — crates/core/src/canaux.rs:206
  - `impl` — crates/core/src/canaux.rs:342
  - `utest` — crates/core/src/canaux/tests.rs:211
  - `utest` — crates/core/src/canaux/tests.rs:228
  - `impl` — crates/ffi/src/lib.rs:1647

#### `req~detection-assistee-canaux~2`

- Niveau normatif : DOIT
- Needs: impl, mtest
- Couvertures réelles (6) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/canaux/ApplicationsMessageries.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/canaux/DetectionCanaux.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/canaux/LecteurMessageries.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranCanaux.kt:5
  - `impl` — android/app/src/test/java/fr/lemesre/omnicontacts/canaux/CanauxTest.kt:3
  - `impl` — crates/ffi/src/lib.rs:1584

#### `req~actions-triees-par-preference~2`

- Niveau normatif : DOIT
- Needs: impl, mtest
- Couvertures réelles (4) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/canaux/ActionsCanaux.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranCanaux.kt:4
  - `impl` — android/app/src/test/java/fr/lemesre/omnicontacts/canaux/CanauxTest.kt:2
  - `impl` — crates/ffi/src/modele.rs:1419

#### `req~numero-compose~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/canaux/ActionsCanaux.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/canaux/CanauxTest.kt:134

#### `req~filtre-par-canal~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranGroupes.kt:8
  - `impl` — crates/core/src/canaux.rs:442
  - `utest` — crates/core/src/canaux/tests.rs:245
  - `utest` — crates/core/src/canaux/tests.rs:261
  - `impl` — crates/core/src/groupes.rs:374

#### `req~identifiants-de-plateformes~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (3) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/canaux/Plateformes.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranCanaux.kt:186
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/canaux/PlateformesTest.kt:1

#### `req~assistant-de-compte~2`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (7) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/ActivitePrincipale.kt:179
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranCanaux.kt:464
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/canaux/PlateformesTest.kt:61
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/canaux/PlateformesTest.kt:71
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/canaux/PlateformesTest.kt:88
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/canaux/PlateformesTest.kt:100
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/canaux/PlateformesTest.kt:110

#### `req~cles-publiques-openpgp~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (7) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranCles.kt:2
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/EcranClesTest.kt:1
  - `impl` — crates/core/src/cles.rs:3
  - `utest` — crates/core/src/cles.rs:221
  - `impl` — crates/ffi/src/lib.rs:1406
  - `impl` — crates/fournisseurs/src/openpgp.rs:4
  - `utest` — crates/fournisseurs/src/openpgp.rs:362

#### `req~recherche-de-cles~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (8) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/OmniContactsApp.kt:163
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranCles.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/EcranClesTest.kt:2
  - `impl` — crates/ffi/src/lib.rs:1483
  - `impl` — crates/ffi/src/lib.rs:1504
  - `impl` — crates/ffi/src/lib.rs:2887
  - `impl` — crates/fournisseurs/src/cles.rs:3
  - `utest` — crates/fournisseurs/src/cles.rs:278

#### `req~icone-de-cle~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (4) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/OmniContactsApp.kt:158
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/Composants.kt:299
  - `impl` — crates/ffi/src/lib.rs:1436
  - `utest` — crates/ffi/src/lib.rs:3086

#### `req~cles-expirees~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (6) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranCles.kt:197
  - `impl` — crates/ffi/src/lib.rs:1437
  - `impl` — crates/ffi/src/lib.rs:2699
  - `utest` — crates/ffi/src/lib.rs:3071
  - `impl` — crates/fournisseurs/src/openpgp.rs:218
  - `utest` — crates/fournisseurs/src/openpgp.rs:414

#### `req~cles-dans-les-comptes~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (7) :
  - `impl` — crates/core/src/cles.rs:69
  - `utest` — crates/core/src/synchronisation/tests.rs:1852
  - `utest` — crates/core/src/synchronisation/tests.rs:1879
  - `utest` — crates/core/src/synchronisation/tests.rs:1895
  - `utest` — crates/core/src/synchronisation/tests.rs:1915
  - `impl` — crates/core/src/vcard/fichier.rs:329
  - `impl` — crates/ffi/src/lib.rs:164

### spec/02-exigences/dates.md

#### `req~types-de-dates~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (9) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranDates.kt:3
  - `impl` — crates/core/src/dates.rs:8
  - `impl` — crates/core/src/dates.rs:418
  - `utest` — crates/core/src/dates/tests.rs:84
  - `utest` — crates/core/src/dates/tests.rs:112
  - `utest` — crates/core/src/dates/tests.rs:146
  - `utest` — crates/core/src/dates/tests.rs:351
  - `utest` — crates/core/src/synchronisation/tests.rs:1326
  - `impl` — crates/ffi/src/lib.rs:1038

#### `req~fete-du-prenom-proposee~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (9) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranDates.kt:4
  - `impl` — crates/core/src/dates.rs:357
  - `impl` — crates/core/src/dates.rs:490
  - `utest` — crates/core/src/dates/tests.rs:192
  - `utest` — crates/core/src/dates/tests.rs:208
  - `utest` — crates/core/src/dates/tests.rs:232
  - `utest` — crates/core/src/dates/tests.rs:248
  - `impl` — crates/ffi/src/lib.rs:1075
  - `impl` — tools/fetes.sh:17

#### `req~vue-a-venir~1`

- Niveau normatif : DOIT
- Needs: impl, mtest
- Couvertures réelles (3) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranAVenir.kt:3
  - `impl` — crates/core/src/dates.rs:529
  - `impl` — crates/ffi/src/lib.rs:1094

#### `req~statistiques-des-anniversaires~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranStatistiques.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/StatistiquesTest.kt:2

#### `req~synchronisation-dates~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (7) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/synchro/LignesContacts.kt:6
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/synchro/LignesContactsTest.kt:4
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
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/ActivitePrincipale.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranListe.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcransDecisions.kt:3
  - `impl` — crates/ffi/src/lib.rs:2485
  - `impl` — crates/ffi/src/lib.rs:2497

#### `req~vue-comparee~1`

- Niveau normatif : DOIT
- Needs: impl, mtest
- Couvertures réelles (3) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcransDecisions.kt:4
  - `impl` — crates/ffi/src/lib.rs:2498
  - `impl` — crates/ffi/src/modele.rs:2

#### `req~actions-de-resolution~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (6) :
  - `impl` — crates/core/src/decisions.rs:170
  - `utest` — crates/core/src/decisions.rs:261
  - `utest` — crates/core/src/decisions.rs:279
  - `impl` — crates/core/src/referentiel.rs:299
  - `utest` — crates/core/src/referentiel/tests.rs:141
  - `utest` — crates/core/src/synchronisation/tests.rs:408

#### `req~report-decision~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (3) :
  - `impl` — crates/core/src/referentiel.rs:216
  - `utest` — crates/core/src/referentiel/tests.rs:91
  - `utest` — crates/core/src/referentiel/tests.rs:109

#### `req~resolution-par-lot~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (4) :
  - `impl` — crates/core/src/referentiel.rs:232
  - `impl` — crates/core/src/referentiel.rs:281
  - `utest` — crates/core/src/referentiel/tests.rs:304
  - `utest` — crates/core/src/referentiel/tests.rs:314

#### `req~issues-suppression-detectee~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (6) :
  - `impl` — crates/core/src/decisions.rs:171
  - `utest` — crates/core/src/decisions.rs:298
  - `impl` — crates/core/src/referentiel.rs:350
  - `utest` — crates/core/src/referentiel/tests.rs:362
  - `impl` — crates/core/src/synchronisation.rs:652
  - `utest` — crates/core/src/synchronisation/tests.rs:467

#### `req~portee-suppression-locale~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (3) :
  - `impl` — crates/core/src/referentiel.rs:455
  - `impl` — crates/core/src/referentiel.rs:480
  - `utest` — crates/core/src/referentiel/tests.rs:451

### spec/02-exigences/groupes.md

#### `req~appartenance-multiple~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranGroupes.kt:4
  - `impl` — crates/core/src/groupes.rs:9
  - `impl` — crates/core/src/groupes.rs:234
  - `utest` — crates/core/src/groupes/tests.rs:59
  - `impl` — crates/ffi/src/lib.rs:1811

#### `req~groupes-hierarchiques~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (9) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranGroupes.kt:5
  - `impl` — crates/core/src/groupes.rs:10
  - `impl` — crates/core/src/groupes.rs:206
  - `impl` — crates/core/src/groupes.rs:278
  - `impl` — crates/core/src/groupes.rs:336
  - `utest` — crates/core/src/groupes/tests.rs:89
  - `utest` — crates/core/src/groupes/tests.rs:107
  - `impl` — crates/ffi/src/lib.rs:1794
  - `impl` — crates/ffi/src/lib.rs:1844

#### `req~groupes-proposes~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (4) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranGroupes.kt:396
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/EcranGroupesTest.kt:11
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/EcranGroupesTest.kt:25
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/EcranGroupesTest.kt:32

#### `req~filtre-par-groupes~2`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (9) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranGroupes.kt:6
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranListe.kt:6
  - `impl` — crates/core/src/groupes.rs:137
  - `impl` — crates/core/src/groupes.rs:373
  - `utest` — crates/core/src/groupes/tests.rs:166
  - `utest` — crates/core/src/groupes/tests.rs:178
  - `utest` — crates/core/src/groupes/tests.rs:191
  - `utest` — crates/core/src/groupes/tests.rs:204
  - `impl` — crates/ffi/src/lib.rs:1875

#### `req~groupes-en-categories~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (5) :
  - `utest` — crates/core/src/synchronisation/tests.rs:1134
  - `utest` — crates/core/src/synchronisation/tests.rs:1152
  - `impl` — crates/core/src/vcard/ecriture.rs:273
  - `impl` — crates/core/src/vcard/ecriture.rs:539
  - `impl` — crates/core/src/vcard/ecriture.rs:567

#### `req~renommage-groupe-operation-unique~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranGroupes.kt:7
  - `impl` — crates/core/src/groupes.rs:277
  - `utest` — crates/core/src/groupes/tests.rs:230
  - `utest` — crates/core/src/synchronisation/tests.rs:1197
  - `impl` — crates/ffi/src/lib.rs:1828

#### `req~membres-d-un-groupe~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranGroupes.kt:242
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/MembresTest.kt:1

#### `req~groupes-deduits-des-relations~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranGroupes.kt:78
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/EcranGroupesTest.kt:17

#### `req~reprise-des-groupes~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (6) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranGroupes.kt:274
  - `impl` — crates/core/src/groupes/reprise.rs:3
  - `utest` — crates/core/src/groupes/tests.rs:270
  - `utest` — crates/core/src/groupes/tests.rs:317
  - `impl` — crates/ffi/src/lib.rs:1695
  - `impl` — crates/ffi/src/lib.rs:1771

#### `req~groupes-suivis~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (19) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/OmniContactsApp.kt:213
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sources/ConnexionGoogle.kt:85
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sources/GroupesSuivis.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/synchro/AdaptateurSynchro.kt:179
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranGroupesSuivis.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/GroupesSuivisTest.kt:1
  - `impl` — crates/carddav/src/libelles.rs:3
  - `utest` — crates/carddav/src/libelles.rs:186
  - `impl` — crates/carddav/src/oauth.rs:157
  - `utest` — crates/carddav/src/oauth/tests.rs:222
  - `impl` — crates/core/src/groupes/service.rs:3
  - `utest` — crates/core/src/groupes/service.rs:114
  - `impl` — crates/core/src/referentiel.rs:76
  - `utest` — crates/core/src/stockage/tests.rs:381
  - `impl` — crates/ffi/src/lib.rs:1710
  - `impl` — crates/ffi/src/lib.rs:1727
  - `impl` — crates/ffi/src/lib.rs:1758
  - `impl` — crates/ffi/src/lib.rs:2717
  - `impl` — crates/ffi/src/modele.rs:655

### spec/02-exigences/liste.md

#### `req~appui-long-regle~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/AppuiLong.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/AppuiLongTest.kt:8

#### `req~parametres-reunis~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranListe.kt:157
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranParametres.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/ParametresTest.kt:11
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/ParametresTest.kt:20
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/ParametresTest.kt:27

#### `req~tri-sur-plusieurs-champs~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (8) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/OmniContactsApp.kt:186
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/ReglageNoms.kt:149
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/Tri.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/TriTest.kt:1
  - `impl` — crates/core/src/noms.rs:196
  - `utest` — crates/core/src/noms.rs:269
  - `impl` — crates/ffi/src/lib.rs:592
  - `utest` — crates/ffi/src/lib.rs:3679

#### `req~titre-de-l-accueil~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/ElementsListe.kt:51
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/ElementsListeTest.kt:97

#### `req~sections-repliables~2`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/OmniContactsApp.kt:132
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/Composants.kt:333
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/ElementsListe.kt:5
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/ElementsListeTest.kt:86
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/VoletsRelationsTest.kt:17

#### `req~favoris~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (10) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/ElementsListe.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/ElementsListeTest.kt:48
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/ElementsListeTest.kt:59
  - `impl` — crates/core/src/suivi.rs:88
  - `impl` — crates/core/src/suivi.rs:114
  - `utest` — crates/core/src/suivi.rs:131
  - `utest` — crates/core/src/suivi.rs:149
  - `utest` — crates/core/src/suivi.rs:163
  - `impl` — crates/ffi/src/lib.rs:924
  - `impl` — crates/ffi/src/lib.rs:942

#### `req~recherche-par-chiffres~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (4) :
  - `impl` — crates/core/src/chiffres.rs:3
  - `utest` — crates/core/src/chiffres.rs:80
  - `impl` — crates/core/src/groupes.rs:375
  - `utest` — crates/core/src/groupes/tests.rs:294

#### `req~archives~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (9) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranArchives.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranFiche.kt:172
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranListe.kt:109
  - `impl` — crates/core/src/suivi.rs:27
  - `impl` — crates/core/src/suivi.rs:98
  - `utest` — crates/core/src/suivi.rs:193
  - `utest` — crates/core/src/suivi.rs:226
  - `impl` — crates/ffi/src/lib.rs:957
  - `impl` — crates/ffi/src/lib.rs:971

#### `req~balayage~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/Balayage.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/BalayageTest.kt:2

#### `req~ecrire-a-plusieurs~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (4) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/canaux/Destinataires.kt:2
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/Selection.kt:2
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/ElementsListeTest.kt:67
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/SelectionTest.kt:2

#### `req~choix-des-champs-partages~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (8) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/partage/Partage.kt:39
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/DialoguePartage.kt:2
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/partage/PartageTest.kt:54
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/partage/PartageTest.kt:66
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/partage/PartageTest.kt:74
  - `impl` — crates/core/src/fiche.rs:200
  - `impl` — crates/ffi/src/lib.rs:654
  - `utest` — crates/ffi/src/lib.rs:3747

#### `req~code-qr-d-un-contact~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (8) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranCodeQr.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranListe.kt:93
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/CodeQrTest.kt:1
  - `utest` — crates/core/src/vcard/tests.rs:395
  - `utest` — crates/ffi/src/lib.rs:3794
  - `impl` — crates/ffi/src/qr.rs:2
  - `utest` — crates/ffi/src/qr.rs:66
  - `utest` — crates/ffi/src/qr.rs:80

#### `req~sonnerie-d-un-contact~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sonnerie/Sonnerie.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/sonnerie/SonnerieTest.kt:1

#### `req~appels-au-repondeur~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (3) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sonnerie/Repondeur.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranFiche.kt:189
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/sonnerie/RepondeurTest.kt:7

#### `req~notes-datees~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (10) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/SectionNotesDatees.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/NotesDateesTest.kt:12
  - `impl` — crates/core/src/notes.rs:52
  - `utest` — crates/core/src/notes.rs:118
  - `utest` — crates/core/src/notes.rs:126
  - `utest` — crates/core/src/notes.rs:137
  - `utest` — crates/core/src/notes.rs:154
  - `utest` — crates/core/src/notes.rs:169
  - `impl` — crates/ffi/src/lib.rs:365
  - `impl` — crates/ffi/src/lib.rs:386

### spec/02-exigences/photos.md

#### `req~fournisseurs-desactives-par-defaut~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (4) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/photos/Recuperation.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranRecherchePhotos.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/photos/RecuperationTest.kt:1
  - `impl` — crates/ffi/src/lib.rs:2828

#### `req~recuperation-a-la-demande~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (13) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/photos/Recuperation.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/photos/RecuperationTest.kt:2
  - `impl` — crates/ffi/src/lib.rs:1383
  - `utest` — crates/ffi/src/lib.rs:3533
  - `impl` — crates/fournisseurs/src/identite.rs:2
  - `impl` — crates/fournisseurs/src/lib.rs:7
  - `utest` — crates/fournisseurs/src/tests.rs:95
  - `utest` — crates/fournisseurs/src/tests.rs:108
  - `utest` — crates/fournisseurs/src/tests.rs:189
  - `utest` — crates/fournisseurs/src/tests.rs:207
  - `utest` — crates/fournisseurs/src/tests.rs:222
  - `impl` — crates/fournisseurs/src/transport.rs:2
  - `utest` — crates/fournisseurs/src/transport.rs:102

#### `req~lancement-recuperation~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (4) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranRecherchePhotos.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/RevuePhotosTest.kt:2
  - `impl` — crates/ffi/src/lib.rs:1349
  - `utest` — crates/ffi/src/lib.rs:3534

#### `req~revue-des-photos-recuperees~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (3) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/photos/Recuperation.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranRecherchePhotos.kt:5
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/RevuePhotosTest.kt:1

#### `req~photos-candidates~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (9) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranPhotos.kt:3
  - `impl` — crates/core/src/photos.rs:4
  - `utest` — crates/core/src/photos/tests.rs:27
  - `utest` — crates/core/src/photos/tests.rs:45
  - `utest` — crates/core/src/photos/tests.rs:89
  - `impl` — crates/ffi/src/lib.rs:1233
  - `impl` — crates/ffi/src/lib.rs:1290
  - `impl` — crates/ffi/src/lib.rs:1319
  - `utest` — crates/ffi/src/lib.rs:3567

#### `req~photo-poussee-redimensionnee~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (10) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/photos/Images.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/synchro/EcrivainContacts.kt:6
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/photos/CadrageTest.kt:1
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/synchro/LignesContactsTest.kt:41
  - `utest` — crates/core/src/photos/tests.rs:207
  - `utest` — crates/core/src/photos/tests.rs:224
  - `utest` — crates/core/src/photos/tests.rs:237
  - `utest` — crates/core/src/photos/tests.rs:248
  - `impl` — crates/core/src/synchronisation.rs:357
  - `impl` — crates/core/src/vcard/ecriture.rs:432

#### `req~photo-manuelle~2`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (3) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/photos/Images.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranPhotos.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/PhotosTest.kt:1

#### `req~liens-vers-les-services-de-photos~2`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (3) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/photos/LiensPhotos.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranPhotos.kt:201
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/photos/LiensPhotosTest.kt:1

#### `req~photos-manquantes-en-serie~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (4) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/photos/PhotosTelephone.kt:88
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/photos/Serie.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranPhotosManquantes.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/photos/SerieTest.kt:1

#### `req~visages-d-immich~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (7) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/photos/ReglageImmich.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranImmich.kt:2
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/photos/RapprochementTest.kt:1
  - `impl` — crates/ffi/src/lib.rs:2851
  - `impl` — crates/ffi/src/lib.rs:2871
  - `impl` — crates/fournisseurs/src/immich.rs:3
  - `utest` — crates/fournisseurs/src/immich.rs:264

#### `req~assistants-de-services~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (4) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/Assistant.kt:2
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranImmich.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranLinkedIn.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/AssistantsTest.kt:1

#### `req~relations-de-linkedin~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/photos/ExportLinkedIn.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranLinkedIn.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/photos/ExportLinkedInTest.kt:1
  - `impl` — crates/ffi/src/lib.rs:1605
  - `utest` — crates/ffi/src/lib.rs:3053

### spec/02-exigences/rappels.md

#### `req~rappels-d-anniversaire~2`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (10) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/rappels/Rappels.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/rappels/RecepteurRappels.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/rappels/ReglageRappels.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranRappels.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/rappels/RappelsTest.kt:2
  - `impl` — crates/core/src/rappels.rs:4
  - `utest` — crates/core/src/rappels.rs:289
  - `utest` — crates/core/src/rappels.rs:309
  - `utest` — crates/core/src/rappels.rs:324
  - `impl` — crates/ffi/src/lib.rs:1106

#### `req~personnes-rappelees-au-choix~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (11) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/rappels/ReglageRappels.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranRappels.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/PersonnesRappelees.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/rappels/RappelsTest.kt:101
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/rappels/RappelsTest.kt:111
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/rappels/RappelsTest.kt:134
  - `impl` — crates/core/src/rappels.rs:6
  - `utest` — crates/core/src/rappels.rs:213
  - `utest` — crates/core/src/rappels.rs:239
  - `impl` — crates/ffi/src/lib.rs:1123
  - `impl` — crates/ffi/src/lib.rs:1142

#### `req~gateau-des-rappeles~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (4) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/OmniContactsApp.kt:153
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/Composants.kt:300
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/PersonnesRappelees.kt:90
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/rappels/RappelsTest.kt:124

#### `req~exception-de-rappel~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranRappels.kt:4
  - `impl` — crates/core/src/rappels.rs:5
  - `utest` — crates/core/src/rappels.rs:263
  - `utest` — crates/core/src/suivi.rs:177
  - `impl` — crates/ffi/src/lib.rs:1566

#### `req~a-venir-triee-et-cherchee~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranAVenir.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/AVenirTest.kt:2

#### `req~signes-de-naissance~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (6) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranAVenir.kt:169
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranDates.kt:87
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranRappels.kt:152
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/AVenirTest.kt:45
  - `impl` — crates/core/src/signes.rs:3
  - `utest` — crates/core/src/signes.rs:109

#### `req~qui-recontacter~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (9) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/partage/Relais.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranRecontacter.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/RecontacterTest.kt:2
  - `impl` — crates/core/src/recontacter.rs:5
  - `utest` — crates/core/src/recontacter.rs:144
  - `impl` — crates/ffi/src/lib.rs:1163
  - `impl` — crates/ffi/src/lib.rs:1189
  - `impl` — crates/ffi/src/lib.rs:1204
  - `impl` — crates/ffi/src/lib.rs:1219

#### `req~widgets~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (2) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/widget/Widgets.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/widget/WidgetsTest.kt:2

#### `req~croisement-des-signes~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (6) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranDates.kt:88
  - `impl` — crates/core/src/signes.rs:90
  - `utest` — crates/core/src/signes.rs:173
  - `utest` — crates/core/src/signes.rs:187
  - `utest` — crates/core/src/signes.rs:199
  - `utest` — crates/ffi/src/lib.rs:3142

#### `req~personne-decedee~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranFiche.kt:179
  - `impl` — crates/core/src/suivi.rs:28
  - `impl` — crates/core/src/suivi.rs:108
  - `utest` — crates/core/src/suivi.rs:194
  - `impl` — crates/ffi/src/lib.rs:989

### spec/02-exigences/referentiel.md

#### `req~fiche-maitre-identifiant-stable~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (9) :
  - `impl` — crates/core/src/fiche.rs:153
  - `impl` — crates/core/src/fiche.rs:361
  - `utest` — crates/core/src/fiche.rs:379
  - `utest` — crates/core/src/fiche.rs:393
  - `utest` — crates/core/src/fiche.rs:405
  - `impl` — crates/core/src/identifiants.rs:52
  - `utest` — crates/core/src/identifiants.rs:75
  - `impl` — crates/core/src/stockage.rs:435
  - `utest` — crates/core/src/stockage/tests.rs:166

#### `req~provenance-par-champ~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (10) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/Origines.kt:147
  - `impl` — crates/core/src/champ.rs:127
  - `impl` — crates/core/src/fiche.rs:222
  - `impl` — crates/core/src/fiche.rs:264
  - `impl` — crates/core/src/fiche.rs:294
  - `utest` — crates/core/src/fiche.rs:421
  - `utest` — crates/core/src/fiche.rs:445
  - `impl` — crates/core/src/stockage.rs:436
  - `utest` — crates/core/src/stockage/tests.rs:167
  - `impl` — crates/core/src/temps.rs:11

#### `req~conservation-proprietes-inconnues~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (6) :
  - `impl` — crates/core/src/stockage.rs:437
  - `utest` — crates/core/src/stockage/tests.rs:168
  - `impl` — crates/core/src/vcard/ecriture.rs:252
  - `impl` — crates/core/src/vcard/ecriture.rs:270
  - `utest` — crates/core/src/vcard/tests.rs:363
  - `utest` — crates/core/src/vcard/tests.rs:381

#### `req~vcard-3-et-4~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (8) :
  - `impl` — crates/core/src/vcard/ecriture.rs:227
  - `impl` — crates/core/src/vcard/ecriture.rs:253
  - `impl` — crates/core/src/vcard/ecriture.rs:271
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
  - `utest` — crates/core/src/lib.rs:56

### spec/02-exigences/relations.md

#### `req~fiche-moi~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (7) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranFiche.kt:5
  - `impl` — crates/core/src/relations.rs:531
  - `utest` — crates/core/src/relations/tests.rs:31
  - `utest` — crates/core/src/relations/tests.rs:46
  - `impl` — crates/ffi/src/lib.rs:853
  - `impl` — crates/ffi/src/lib.rs:868
  - `utest` — crates/ffi/src/lib.rs:3351

#### `req~liens-types~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (7) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranRelations.kt:4
  - `impl` — crates/core/src/relations.rs:8
  - `impl` — crates/core/src/relations.rs:703
  - `utest` — crates/core/src/relations/tests.rs:74
  - `utest` — crates/core/src/relations/tests.rs:94
  - `impl` — crates/ffi/src/lib.rs:766
  - `utest` — crates/ffi/src/lib.rs:3205

#### `req~reciproques-automatiques~2`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (14) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranRelations.kt:5
  - `impl` — crates/core/src/relations.rs:193
  - `impl` — crates/core/src/relations.rs:465
  - `impl` — crates/core/src/relations.rs:704
  - `impl` — crates/core/src/relations.rs:733
  - `utest` — crates/core/src/relations/tests.rs:183
  - `utest` — crates/core/src/relations/tests.rs:203
  - `utest` — crates/core/src/relations/tests.rs:223
  - `utest` — crates/core/src/relations/tests.rs:238
  - `utest` — crates/core/src/relations/tests.rs:311
  - `utest` — crates/core/src/relations/tests.rs:327
  - `utest` — crates/core/src/relations/tests.rs:347
  - `impl` — crates/ffi/src/lib.rs:767
  - `impl` — crates/ffi/src/lib.rs:1013

#### `req~reciproques-deduites~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (11) :
  - `impl` — crates/core/src/relations.rs:210
  - `impl` — crates/core/src/relations.rs:588
  - `utest` — crates/core/src/relations/tests.rs:428
  - `utest` — crates/core/src/relations/tests.rs:452
  - `utest` — crates/core/src/relations/tests.rs:498
  - `utest` — crates/core/src/relations/tests.rs:513
  - `utest` — crates/core/src/relations/tests.rs:525
  - `utest` — crates/core/src/relations/tests.rs:540
  - `utest` — crates/core/src/relations/tests.rs:566
  - `utest` — crates/core/src/relations/tests.rs:583
  - `utest` — crates/core/src/relations/tests.rs:605

#### `req~lien-par-identifiant-maitre~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (4) :
  - `impl` — crates/core/src/relations.rs:9
  - `utest` — crates/core/src/relations/tests.rs:369
  - `utest` — crates/core/src/relations/tests.rs:389
  - `utest` — crates/core/src/synchronisation/tests.rs:920

#### `req~relations-sans-fiche~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (7) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranRelations.kt:6
  - `impl` — crates/core/src/relations.rs:621
  - `utest` — crates/core/src/synchronisation/tests.rs:1002
  - `utest` — crates/core/src/synchronisation/tests.rs:1025
  - `utest` — crates/core/src/synchronisation/tests.rs:1039
  - `impl` — crates/core/src/vcard/relations.rs:154
  - `impl` — crates/ffi/src/modele.rs:1380

#### `req~relier-une-relation~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (11) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranRelations.kt:7
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/ChoixPersonneTest.kt:1
  - `impl` — crates/core/src/relations/reliure.rs:7
  - `utest` — crates/core/src/relations/tests.rs:661
  - `utest` — crates/core/src/relations/tests.rs:673
  - `utest` — crates/core/src/relations/tests.rs:690
  - `utest` — crates/core/src/synchronisation/tests.rs:1053
  - `utest` — crates/core/src/synchronisation/tests.rs:1094
  - `utest` — crates/core/src/synchronisation/tests.rs:1770
  - `impl` — crates/ffi/src/lib.rs:805
  - `impl` — crates/ffi/src/lib.rs:831

#### `req~categories-de-liens~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranRelations.kt:326
  - `impl` — crates/core/src/relations.rs:33
  - `impl` — crates/core/src/relations.rs:163
  - `utest` — crates/core/src/relations/tests.rs:479
  - `utest` — crates/ffi/src/lib.rs:3170

#### `req~relations-de-la-fiche-au-choix~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (4) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/OmniContactsApp.kt:138
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/ReglageNoms.kt:166
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/VoletsRelations.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/VoletsRelationsTest.kt:1

#### `req~section-proches~2`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (7) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/OmniContactsApp.kt:123
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranListe.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/ElementsListe.kt:6
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/ReglageNoms.kt:155
  - `impl` — crates/core/src/relations.rs:659
  - `impl` — crates/ffi/src/lib.rs:883
  - `utest` — crates/ffi/src/lib.rs:3169

#### `req~synchronisation-relations~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (14) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/synchro/LignesContacts.kt:5
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/synchro/LignesContactsTest.kt:3
  - `impl` — crates/core/src/synchronisation.rs:766
  - `utest` — crates/core/src/synchronisation/tests.rs:790
  - `utest` — crates/core/src/synchronisation/tests.rs:814
  - `utest` — crates/core/src/synchronisation/tests.rs:835
  - `utest` — crates/core/src/synchronisation/tests.rs:866
  - `utest` — crates/core/src/synchronisation/tests.rs:887
  - `utest` — crates/core/src/synchronisation/tests.rs:919
  - `utest` — crates/core/src/synchronisation/tests.rs:953
  - `utest` — crates/core/src/synchronisation/tests.rs:1110
  - `impl` — crates/core/src/vcard/ecriture.rs:272
  - `impl` — crates/core/src/vcard/relations.rs:3
  - `impl` — crates/ffi/src/modele.rs:1464

### spec/02-exigences/sauvegarde.md

#### `req~sauvegarde-chiffree~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (10) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sauvegarde/Archive.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sauvegarde/Enveloppe.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/sauvegarde/SauvegardeTest.kt:17
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/sauvegarde/SauvegardeTest.kt:26
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/sauvegarde/SauvegardeTest.kt:39
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/sauvegarde/SauvegardeTest.kt:49
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/sauvegarde/SauvegardeTest.kt:135
  - `impl` — crates/core/src/stockage.rs:375
  - `utest` — crates/core/src/stockage/tests.rs:274
  - `impl` — crates/ffi/src/lib.rs:503

#### `req~sauvegarde-automatique~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sauvegarde/Sauvegardes.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sauvegarde/TravailSauvegarde.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranSauvegarde.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/sauvegarde/SauvegardeTest.kt:76
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/sauvegarde/SauvegardeTest.kt:124

#### `req~restauration-complete~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (15) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sauvegarde/Archive.kt:72
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sauvegarde/Archive.kt:88
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sauvegarde/Sauvegardes.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranSauvegarde.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/sauvegarde/SauvegardeTest.kt:60
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/sauvegarde/SauvegardeTest.kt:86
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/sauvegarde/SauvegardeTest.kt:101
  - `impl` — crates/core/src/stockage.rs:390
  - `utest` — crates/core/src/stockage/tests.rs:275
  - `utest` — crates/core/src/stockage/tests.rs:289
  - `utest` — crates/core/src/stockage/tests.rs:304
  - `impl` — crates/ffi/src/lib.rs:247
  - `impl` — crates/ffi/src/lib.rs:525
  - `utest` — crates/ffi/src/lib.rs:3252
  - `utest` — crates/ffi/src/lib.rs:3303

#### `req~corbeille-de-trente-jours~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (13) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranCorbeille.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/CorbeilleTest.kt:9
  - `impl` — crates/core/src/corbeille.rs:75
  - `impl` — crates/core/src/corbeille.rs:85
  - `impl` — crates/core/src/corbeille.rs:251
  - `utest` — crates/core/src/corbeille/tests.rs:42
  - `utest` — crates/core/src/corbeille/tests.rs:57
  - `utest` — crates/core/src/corbeille/tests.rs:68
  - `utest` — crates/core/src/stockage/tests.rs:438
  - `impl` — crates/ffi/src/lib.rs:194
  - `impl` — crates/ffi/src/lib.rs:327
  - `impl` — crates/ffi/src/lib.rs:477
  - `impl` — crates/ffi/src/lib.rs:491

#### `req~modifications-recentes~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (11) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranModifications.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/ModificationsTest.kt:13
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/ModificationsTest.kt:20
  - `impl` — crates/core/src/stockage.rs:448
  - `impl` — crates/core/src/stockage/historique.rs:145
  - `utest` — crates/core/src/stockage/historique.rs:261
  - `utest` — crates/core/src/stockage/historique.rs:280
  - `utest` — crates/core/src/stockage/historique.rs:295
  - `utest` — crates/core/src/stockage/historique.rs:305
  - `utest` — crates/core/src/stockage/historique.rs:323
  - `impl` — crates/ffi/src/lib.rs:412

#### `req~annuler-une-modification~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (4) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranModifications.kt:4
  - `impl` — crates/ffi/src/lib.rs:442
  - `utest` — crates/ffi/src/lib.rs:2954
  - `utest` — crates/ffi/src/lib.rs:2987

#### `req~restauration-d-une-fiche~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (13) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranCorbeille.kt:4
  - `impl` — crates/core/src/corbeille.rs:150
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
  - `impl` — crates/ffi/src/lib.rs:351

#### `req~restauration-sur-un-autre-appareil~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (6) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sauvegarde/Archive.kt:93
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sauvegarde/Sauvegardes.kt:5
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/sauvegarde/SauvegardeTest.kt:113
  - `impl` — crates/core/src/retrait.rs:137
  - `impl` — crates/ffi/src/lib.rs:526
  - `utest` — crates/ffi/src/lib.rs:3273

#### `req~export-vcard-complet~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (10) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/OmniContactsApp.kt:201
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/fichier/FichierContacts.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/photos/PhotosTelephone.kt:74
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranFichierContacts.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/fichier/FichierContactsTest.kt:1
  - `impl` — crates/core/src/fichier.rs:110
  - `utest` — crates/core/src/fichier/tests.rs:1
  - `impl` — crates/core/src/vcard/fichier.rs:202
  - `impl` — crates/core/src/vcard/fichier.rs:304
  - `impl` — crates/ffi/src/lib.rs:2138

#### `req~import-d-un-fichier-vcard~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (9) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/fichier/FichierContacts.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranFichierContacts.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/fichier/FichierContactsTest.kt:2
  - `impl` — crates/core/src/fichier.rs:215
  - `utest` — crates/core/src/fichier/tests.rs:2
  - `impl` — crates/core/src/synchronisation.rs:619
  - `impl` — crates/core/src/vcard/fichier.rs:21
  - `impl` — crates/ffi/src/lib.rs:2165
  - `impl` — crates/ffi/src/lib.rs:2180

#### `req~verrouillage~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (5) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/OmniContactsApp.kt:86
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/protection/Protection.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranProtection.kt:2
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/protection/ProtectionTest.kt:2
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/protection/ProtectionTest.kt:19

#### `req~captures-interdites~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (3) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/protection/Protection.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranProtection.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/protection/ProtectionTest.kt:26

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
- Couvertures réelles (26) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/OmniContactsApp.kt:210
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sources/ConfigurationsSources.kt:7
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sources/ConnexionGoogle.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sources/EcouteGoogle.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/synchro/AdaptateurSynchro.kt:7
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/SectionGoogle.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/sauvegarde/SauvegardeTest.kt:143
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/sources/EcouteGoogleTest.kt:3
  - `impl` — crates/carddav/src/client.rs:120
  - `impl` — crates/carddav/src/client.rs:143
  - `impl` — crates/carddav/src/client.rs:207
  - `utest` — crates/carddav/src/client.rs:446
  - `utest` — crates/carddav/src/client.rs:458
  - `utest` — crates/carddav/src/client.rs:468
  - `impl` — crates/carddav/src/multistatus.rs:74
  - `utest` — crates/carddav/src/multistatus.rs:230
  - `impl` — crates/carddav/src/oauth.rs:156
  - `impl` — crates/carddav/src/oauth.rs:188
  - `impl` — crates/carddav/src/oauth.rs:205
  - `utest` — crates/carddav/src/oauth/tests.rs:1
  - `itest` — crates/carddav/tests/radicale.rs:366
  - `impl` — crates/ffi/src/lib.rs:2602
  - `impl` — crates/ffi/src/lib.rs:2631
  - `impl` — crates/ffi/src/lib.rs:2658
  - `utest` — crates/ffi/src/lib.rs:4130
  - `utest` — crates/ffi/src/lib.rs:4154

#### `req~import-stockage-local~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (11) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/stockage/ContactsLocaux.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/stockage/StockageLocal.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/SectionStockageLocal.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/stockage/ContactsLocauxTest.kt:3
  - `impl` — crates/core/src/import.rs:145
  - `impl` — crates/core/src/import.rs:169
  - `utest` — crates/core/src/import/tests.rs:1
  - `impl` — crates/ffi/src/lib.rs:2008
  - `impl` — crates/ffi/src/lib.rs:2095
  - `impl` — crates/ffi/src/lib.rs:2473
  - `utest` — crates/ffi/src/lib.rs:4087

#### `req~comptes-du-telephone~2`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (18) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sources/ConfigurationsSources.kt:215
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sources/ConfigurationsSources.kt:235
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/stockage/ComptesLus.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/stockage/ComptesTelephone.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/stockage/ContactsLocaux.kt:70
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/stockage/StockageLocal.kt:28
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/synchro/AdaptateurSynchro.kt:140
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/ActivitePrincipale.kt:241
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranSources.kt:142
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/stockage/ComptesTelephoneTest.kt:1
  - `utest` — crates/core/src/import/tests.rs:299
  - `utest` — crates/core/src/import/tests.rs:333
  - `utest` — crates/core/src/import/tests.rs:348
  - `utest` — crates/core/src/import/tests.rs:367
  - `utest` — crates/core/src/import/tests.rs:400
  - `utest` — crates/core/src/import/tests.rs:414
  - `impl` — crates/core/src/synchronisation.rs:629
  - `impl` — crates/core/src/vcard/mod.rs:160

#### `req~contacts-jamais-envoyes~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (6) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/stockage/ComptesTelephone.kt:32
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/stockage/EnvoiCompte.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/stockage/StockageLocal.kt:65
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranEcriture.kt:159
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranSources.kt:38
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/stockage/EnvoiCompteTest.kt:1

#### `req~ecriture-vers-les-comptes~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (19) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/stockage/EcrivainCompte.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/stockage/PlanEnvoi.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/stockage/StockageLocal.kt:52
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/synchro/AdaptateurSynchro.kt:201
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/synchro/LignesContacts.kt:78
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranEcriture.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/stockage/PlanEnvoiTest.kt:2
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/EcritureTest.kt:2
  - `impl` — crates/core/src/envoi.rs:208
  - `impl` — crates/core/src/envoi.rs:258
  - `impl` — crates/core/src/envoi.rs:309
  - `impl` — crates/core/src/envoi.rs:331
  - `utest` — crates/core/src/envoi/tests.rs:1
  - `impl` — crates/core/src/synchronisation.rs:256
  - `impl` — crates/ffi/src/lib.rs:2199
  - `impl` — crates/ffi/src/lib.rs:2390
  - `impl` — crates/ffi/src/lib.rs:2429
  - `impl` — crates/ffi/src/lib.rs:2679
  - `utest` — crates/ffi/src/lib.rs:2997

#### `req~partage-par-contact~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (17) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranEcriture.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/Origines.kt:168
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/EcritureTest.kt:3
  - `impl` — crates/core/src/envoi.rs:384
  - `impl` — crates/core/src/envoi.rs:407
  - `impl` — crates/core/src/envoi.rs:476
  - `utest` — crates/core/src/envoi/tests.rs:2
  - `impl` — crates/core/src/reglages.rs:71
  - `impl` — crates/core/src/reglages.rs:366
  - `impl` — crates/core/src/reglages.rs:396
  - `impl` — crates/core/src/synchronisation.rs:354
  - `impl` — crates/ffi/src/lib.rs:2215
  - `impl` — crates/ffi/src/lib.rs:2231
  - `impl` — crates/ffi/src/lib.rs:2260
  - `impl` — crates/ffi/src/lib.rs:2284
  - `impl` — crates/ffi/src/lib.rs:2372
  - `impl` — crates/ffi/src/lib.rs:2688

#### `req~copie-en-masse~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (12) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/DialogueCopie.kt:3
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranSources.kt:122
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/Selection.kt:102
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/DialogueCopieTest.kt:2
  - `impl` — crates/core/src/envoi.rs:439
  - `impl` — crates/core/src/envoi.rs:460
  - `utest` — crates/core/src/envoi/tests.rs:305
  - `utest` — crates/core/src/envoi/tests.rs:323
  - `utest` — crates/core/src/envoi/tests.rs:343
  - `impl` — crates/ffi/src/lib.rs:2301
  - `impl` — crates/ffi/src/lib.rs:2334
  - `impl` — crates/ffi/src/lib.rs:2355

#### `req~source-sim-lecture-seule~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (7) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/stockage/CarteSim.kt:5
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/synchro/AdaptateurSynchro.kt:6
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranSources.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/SectionStockageLocal.kt:5
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/stockage/EntreesSimTest.kt:2
  - `impl` — crates/core/src/import.rs:146
  - `utest` — crates/core/src/import/tests.rs:2

#### `req~reglages-par-source~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (9) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/DialogueReglages.kt:4
  - `impl` — crates/core/src/reglages.rs:57
  - `impl` — crates/core/src/reglages.rs:182
  - `impl` — crates/core/src/reglages.rs:264
  - `utest` — crates/core/src/reglages.rs:426
  - `impl` — crates/core/src/synchronisation.rs:337
  - `utest` — crates/core/src/synchronisation/tests.rs:308
  - `impl` — crates/ffi/src/lib.rs:1952
  - `utest` — crates/ffi/src/lib.rs:3393

#### `req~decouverte-du-carnet~1`

- Niveau normatif : DOIT
- Needs: impl, utest, itest, mtest
- Couvertures réelles (8) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sources/Fournisseurs.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/ChampsConnexion.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranAjoutCarnet.kt:4
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/sources/FournisseursTest.kt:1
  - `impl` — crates/carddav/src/decouverte.rs:7
  - `utest` — crates/carddav/src/decouverte/tests.rs:1
  - `itest` — crates/carddav/tests/radicale.rs:403
  - `impl` — crates/ffi/src/lib.rs:271

#### `req~ajout-en-lecture-seule~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (3) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranAjoutCarnet.kt:5
  - `impl` — crates/ffi/src/lib.rs:1979
  - `utest` — crates/ffi/src/lib.rs:3369

#### `req~retrait-d-une-source~1`

- Niveau normatif : DOIT
- Needs: impl, utest, mtest
- Couvertures réelles (17) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/sources/ConfigurationsSources.kt:81
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranRetrait.kt:4
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/SortsRetrait.kt:3
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/SortsRetraitTest.kt:2
  - `impl` — crates/core/src/reglages.rs:196
  - `impl` — crates/core/src/retrait.rs:63
  - `impl` — crates/core/src/retrait.rs:96
  - `utest` — crates/core/src/retrait/tests.rs:112
  - `utest` — crates/core/src/retrait/tests.rs:142
  - `utest` — crates/core/src/retrait/tests.rs:173
  - `utest` — crates/core/src/retrait/tests.rs:190
  - `utest` — crates/core/src/retrait/tests.rs:228
  - `utest` — crates/core/src/retrait/tests.rs:327
  - `utest` — crates/core/src/retrait/tests.rs:416
  - `impl` — crates/core/src/vcard/ecriture.rs:364
  - `impl` — crates/ffi/src/lib.rs:2024
  - `impl` — crates/ffi/src/lib.rs:2062

#### `req~autorite-par-champ~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (9) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/DialogueReglages.kt:5
  - `utest` — crates/core/src/fusion.rs:514
  - `impl` — crates/core/src/reglages.rs:265
  - `impl` — crates/core/src/reglages.rs:291
  - `impl` — crates/core/src/reglages.rs:317
  - `utest` — crates/core/src/reglages.rs:535
  - `utest` — crates/core/src/reglages.rs:576
  - `utest` — crates/core/src/reglages.rs:588
  - `impl` — crates/ffi/src/lib.rs:1953

#### `req~source-de-reference-unique~2`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (9) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/DialogueReglages.kt:6
  - `impl` — crates/core/src/reglages.rs:236
  - `impl` — crates/core/src/reglages.rs:266
  - `impl` — crates/core/src/reglages.rs:292
  - `utest` — crates/core/src/reglages.rs:460
  - `utest` — crates/core/src/reglages.rs:496
  - `utest` — crates/core/src/reglages.rs:517
  - `utest` — crates/core/src/reglages.rs:550
  - `utest` — crates/ffi/src/lib.rs:3419

#### `req~autorite-de-la-reference~2`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (6) :
  - `impl` — crates/core/src/fusion.rs:81
  - `utest` — crates/core/src/fusion.rs:513
  - `impl` — crates/core/src/reglages.rs:340
  - `utest` — crates/core/src/reglages.rs:629
  - `utest` — crates/core/src/reglages.rs:640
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
  - `impl` — crates/core/src/synchronisation.rs:336
  - `utest` — crates/core/src/synchronisation/tests.rs:103
  - `utest` — crates/core/src/synchronisation/tests.rs:154

#### `req~multivalues-par-valeur-normalisee~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (4) :
  - `impl` — crates/core/src/fusion.rs:201
  - `utest` — crates/core/src/fusion.rs:436
  - `impl` — crates/core/src/normalisation.rs:18
  - `utest` — crates/core/src/normalisation.rs:168

#### `req~adresse-unique-par-fiche~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (7) :
  - `impl` — crates/core/src/fiche.rs:101
  - `impl` — crates/core/src/normalisation.rs:39
  - `impl` — crates/core/src/synchronisation.rs:789
  - `utest` — crates/core/src/synchronisation/tests.rs:1468
  - `utest` — crates/core/src/synchronisation/tests.rs:1484
  - `utest` — crates/core/src/synchronisation/tests.rs:1503
  - `utest` — crates/core/src/synchronisation/tests.rs:1521

#### `req~numero-unique-par-fiche~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (4) :
  - `impl` — crates/core/src/fiche.rs:100
  - `utest` — crates/core/src/synchronisation/tests.rs:1536
  - `utest` — crates/core/src/synchronisation/tests.rs:1552
  - `utest` — crates/core/src/synchronisation/tests.rs:1572

#### `req~type-d-une-valeur-propage~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (3) :
  - `impl` — crates/core/src/fiche.rs:265
  - `impl` — crates/core/src/fusion.rs:110
  - `utest` — crates/core/src/synchronisation/tests.rs:1381

#### `req~type-personnalise~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (9) :
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/stockage/ContactsLocaux.kt:97
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/synchro/LignesContacts.kt:180
  - `impl` — android/app/src/main/java/fr/lemesre/omnicontacts/ui/EcranEdition.kt:289
  - `utest` — android/app/src/test/java/fr/lemesre/omnicontacts/ui/SaisieFicheTest.kt:102
  - `utest` — crates/core/src/retrait/tests.rs:249
  - `utest` — crates/core/src/synchronisation/tests.rs:1665
  - `utest` — crates/core/src/synchronisation/tests.rs:1675
  - `impl` — crates/core/src/vcard/ecriture.rs:78
  - `impl` — crates/core/src/vcard/mod.rs:326

#### `req~synchronisation-non-bloquante~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (2) :
  - `impl` — crates/core/src/synchronisation.rs:130
  - `utest` — crates/core/src/synchronisation/tests.rs:233

#### `req~suppression-sans-destruction~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (2) :
  - `impl` — crates/core/src/synchronisation.rs:651
  - `utest` — crates/core/src/synchronisation/tests.rs:445

#### `req~detection-doublons~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (4) :
  - `impl` — crates/core/src/doublons.rs:48
  - `utest` — crates/core/src/doublons.rs:137
  - `utest` — crates/core/src/doublons.rs:152
  - `utest` — crates/core/src/synchronisation/tests.rs:624

#### `req~traitement-des-doublons~1`

- Niveau normatif : DOIT
- Needs: impl, utest
- Couvertures réelles (3) :
  - `impl` — crates/core/src/synchronisation.rs:527
  - `utest` — crates/core/src/synchronisation/tests.rs:552
  - `utest` — crates/core/src/synchronisation/tests.rs:605

### Bilan (couvertures réelles)

152/153 exigence(s) testable(s) couverte(s) par au moins une trace réelle (99.3 %) — 1 à couvrir.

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

**Total : 70/81 fichier(s) d'outillage sans trace de traçabilité.**

