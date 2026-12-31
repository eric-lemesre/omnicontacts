# Audit — canaux

<!-- Miroir de spec/02-exigences/canaux.md. Les verdicts sont écrits À LA MAIN :
     c'est le jugement que la porte ne sait pas rendre. Le tableau de bord
     docs/audit/README.md, lui, est généré — ne pas l'éditer.
     Squelette des lignes manquantes :
       sh tools/audit.sh --squelette canaux -->

Miroir de [`spec/02-exigences/canaux.md`](../../spec/02-exigences/canaux.md).
Verdicts admis : `conforme` · `écart` · `non examiné`.

Exigences du lot 4 (D-2026-11-13), jugées sur le code de `crates/core`,
`crates/ffi` et `android/`, et sur l'exécution des procédures de
`docs/verification-manuelle/android.md`.

| Exigence | Verdict | Preuve / écart |
| --- | --- | --- |
| `req~canaux-par-identifiant~1` | conforme | appel et SMS par numéro, e-mail par adresse ; messageries rattachées à un numéro, une adresse ou un pseudonyme, refusées sur un numéro absent, disparues avec lui (`crates/core/src/canaux.rs`, ADR-0014) ; tests `canaux::tests::identifiants` |
| `req~classements-pro-perso~2` | conforme | classements pro et perso par clé de canal, limités aux canaux disponibles, un seul renseigné valant pour les deux (`Referentiel::classement`, `canal_prefere`) ; tests `canaux::tests::classements`, test du pont |
| `req~note-par-canal~1` | conforme | note libre par clé de canal, retirée si vide, présentée sous le bouton du canal ; tests `canaux::tests::notes` |
| `req~detection-assistee-canaux~2` | écart | réalisée, vérification sur l'appareil à exécuter : `LecteurMessageries` lit les contacts que WhatsApp, Signal et Telegram déclarent, `DetectionCanaux` les rapproche des numéros (tests JVM `CanauxTest`), icône de l'application à côté du numéro (`ApplicationsMessageries`), canal enregistré seulement sur « Enregistrer » ; `mtest~detection-messageries-sur-l-appareil~1` |
| `req~actions-triees-par-preference~2` | écart | réalisée, vérification sur l'appareil à exécuter : un bouton par canal, préférés pro et perso marqués, adresse d'action par canal (`ActionsCanaux`, tests JVM `CanauxTest`), sans mode global ; `mtest~actions-canaux-sur-l-appareil~1` |
| `req~numero-compose~1` | conforme | `ActionsCanaux.numero` ; `CanauxTest` |
| `req~filtre-par-canal~1` | conforme | `Filtre::canal`, appliqué par `Referentiel::filtrer` sur les canaux disponibles, choix du canal dans le filtre de la liste ; tests `canaux::tests::filtre` |
| `req~identifiants-de-plateformes~1` | écart | réalisée, vérification sur l'appareil à exécuter : `Plateformes.kt`, `EcranMessagerie` (`EcranCanaux.kt`) ; `mtest~identifiants-de-plateformes-sur-l-appareil~1` |
| `req~assistant-de-compte~2` | écart | réalisée, vérification sur l'appareil à exécuter : `Plateformes.kt`, `AssistantCompte` (`EcranCanaux.kt`), `recevoirCompte` ; `mtest~assistant-de-compte-sur-l-appareil~1` |
| `req~cles-publiques-openpgp~1` | écart | réalisée, vérification sur l'appareil à exécuter : `openpgp.rs`, `crates/core/src/cles.rs` ; `mtest~cles-publiques-sur-l-appareil~1` |
| `req~recherche-de-cles~1` | écart | réalisée, vérification sur l'appareil à exécuter : `crates/fournisseurs/src/cles.rs`, `EcranCles.kt` ; `mtest~cles-publiques-sur-l-appareil~1` |
| `req~icone-de-cle~1` | écart | réalisée, vérification sur l'appareil à exécuter : `PortraitMarque`, `fiches_avec_cle` ; `mtest~cles-publiques-sur-l-appareil~1` |
| `req~cles-expirees~1` | écart | réalisée, vérification sur l'appareil à exécuter : `attester` (`openpgp.rs`), `EtatCleFfi`, `BlocCle` ; `mtest~cles-echangees-sur-l-appareil~1` ; icône et date vues sur l'appareil le 2026-12-31 ; reste le passage à une clé valide |
| `req~cles-dans-les-comptes~1` | écart | réalisée, vérification sur l'appareil à exécuter : `cles::accorder`, `reprendre_cles` ; `mtest~cles-echangees-sur-l-appareil~1` |

## Écarts ouverts

- `req~detection-assistee-canaux~2`, `req~actions-triees-par-preference~2` :
  réalisées, à vérifier sur le Fairphone (`docs/verification-manuelle/android.md`,
  ToDo-0005).
