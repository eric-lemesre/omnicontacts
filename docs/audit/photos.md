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
| `req~photos-candidates~1` | conforme | `photos.rs` (candidates, une retenue, réunion, corbeille), schéma 9, `EcranPhotos.kt` ; tests du cœur et du pont |
| `req~photo-poussee-redimensionnee~1` | conforme | `Cadrage` et `Images.cadrer` (512 points), `Carte::avec_photo`, une seule écriture par source, `EcrivainContacts.kt` ; tests du cœur et `CadrageTest` |
| `req~photo-manuelle~2` | écart | réalisée, vérification sur l'appareil à exécuter : galerie, prise de vue, image partagée (`Images.kt`, `EcranPhotos.kt`) ; `mtest~photo-ajoutee-a-la-main~1` |

## Écarts ouverts

- Aucun.
