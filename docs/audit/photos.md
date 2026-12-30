# Audit — photos

<!-- Miroir de spec/02-exigences/photos.md. Les verdicts sont écrits À LA MAIN :
     c'est le jugement que la porte ne sait pas rendre. Le tableau de bord
     docs/audit/README.md, lui, est généré — ne pas l'éditer.
     Squelette des lignes manquantes :
       sh tools/audit.sh --squelette photos -->

Miroir de [`spec/02-exigences/photos.md`](../../spec/02-exigences/photos.md).
Verdicts admis : `conforme` · `écart` · `non examiné`.

| Exigence | Verdict | Preuve / écart |
| --- | --- | --- |
| `req~fournisseurs-desactives-par-defaut~1` | conforme | `Recuperation.actifs`, vide d'origine, `EcranServicesPhotos` ; `RecuperationTest` |
| `req~recuperation-a-la-demande~1` | conforme | seul `Recuperation.lancer`, appelé par le bouton « Chercher », interroge un service ; redirections non suivies (`transport.rs`) ; tests du module |
| `req~lancement-recuperation~1` | écart | réalisée, vérification sur l'appareil à exécuter : `EcranRecherchePhotos`, demandes et serveurs annoncés ; `mtest~photos-en-ligne~1` |
| `req~revue-des-photos-recuperees~1` | écart | réalisée, vérification sur l'appareil à exécuter : `Recuperation`, `EcranRevuePhotos` ; `mtest~photos-en-ligne~1` |
| `req~photos-candidates~1` | conforme | `photos.rs` (candidates, une retenue, réunion, corbeille), schéma 9, `EcranPhotos.kt` ; tests du cœur et du pont |
| `req~photo-poussee-redimensionnee~1` | conforme | `Cadrage` et `Images.cadrer` (512 points), `Carte::avec_photo`, une seule écriture par source, `EcrivainContacts.kt` ; tests du cœur et `CadrageTest` |
| `req~photo-manuelle~2` | écart | réalisée, vérification sur l'appareil à exécuter : galerie, prise de vue, image partagée (`Images.kt`, `EcranPhotos.kt`) ; `mtest~photo-ajoutee-a-la-main~1` |
| `req~liens-vers-les-services-de-photos~1` | écart | réalisée, vérification sur l'appareil à exécuter : `LiensPhotos.kt`, `EcranPhotos.kt` ; `mtest~liens-de-photos-sur-l-appareil~1` |
| `req~photos-manquantes-en-serie~1` | écart | réalisée, vérification sur l'appareil à exécuter : `Serie.kt`, `EcranPhotosManquantes.kt` ; `mtest~photos-manquantes-sur-l-appareil~1` |
| `req~visages-d-immich~1` | écart | réalisée, vérification sur un vrai serveur à exécuter : `immich.rs`, `ReglageImmich.kt`, `EcranImmich.kt` ; `mtest~immich-sur-l-appareil~1` |
| `req~assistants-de-services~1` | écart | réalisée, vérification sur l'appareil à exécuter : `Assistant.kt`, `EcranImmich.kt` ; `mtest~assistants-sur-l-appareil~1` |
| `req~relations-de-linkedin~1` | écart | réalisée, vérification sur l'appareil à exécuter : `ExportLinkedIn.kt`, `EcranLinkedIn.kt`, `declarer_comptes` ; `mtest~assistants-sur-l-appareil~1` |

## Écarts ouverts

- Aucun.
