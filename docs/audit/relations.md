# Audit — relations

<!-- Miroir de spec/02-exigences/relations.md. Les verdicts sont écrits À LA MAIN :
     c'est le jugement que la porte ne sait pas rendre. Le tableau de bord
     docs/audit/README.md, lui, est généré — ne pas l'éditer.
     Squelette des lignes manquantes :
       sh tools/audit.sh --squelette relations -->

Miroir de [`spec/02-exigences/relations.md`](../../spec/02-exigences/relations.md).
Verdicts admis : `conforme` · `écart` · `non examiné`.

Exigences du lot 4 (D-2026-11-13), jugées sur le code de `crates/core`,
`crates/ffi` et `android/`.

| Exigence | Verdict | Preuve / écart |
| --- | --- | --- |
| `req~fiche-moi~1` | conforme | une seule fiche « moi » (`Referentiel::designer_moi`, `crates/core/src/relations.rs`), oubliée quand elle est supprimée, enregistrée (table `moi`) ; tests `relations::tests::fiche_moi` |
| `req~liens-types~1` | conforme | types prédéfinis et personnalisés (`TypeRelation`), lien entre deux fiches quelconques, sans doublon ni lien sur soi ; liens vers une fiche supprimée retirés ; tests `relations::tests::liens` |
| `req~reciproques-automatiques~2` | conforme | un seul enregistrement par lien (`Referentiel::lier`), lu des deux côtés sous l'inverse fixé, déclaré ou usuel (`relations_montrees`) ; écritures équivalentes réunies, retirées ensemble (`delier`) ; tests `relations::tests::reciproques` |
| `req~reciproques-deduites~1` | conforme | `Referentiel::relations_montrees` et `proches` (`crates/core/src/relations.rs`), montrées et publiées par le pont ; tests `reciproques_deduites` |
| `req~lien-par-identifiant-maitre~1` | conforme | valeur `type;identifiant` du champ `Relation`, jamais le nom ; lien intact au renommage, dans le référentiel comme à travers une source 3.0 (mémoire des écritures, ADR-0011) ; tests `relations::tests::identifiant_maitre`, `synchronisation::tests::relations` |
| `req~relations-sans-fiche~1` | écart | réalisée : `Referentiel::relations_sans_fiche` (relations écrites par un nom, absentes de la mémoire de la copie), portrait neutre dans `EcranRelations.kt` ; tests `synchronisation::tests::relations` ; vérification sur l'appareil à exécuter (`mtest~relations-sans-fiche-sur-l-appareil~1`) |
| `req~relier-une-relation~1` | écart | réalisée : `Referentiel::relier` (mémoire et base de la copie, carte non réécrite) et `fiches_ressemblantes` (`relations/reliure.rs`), dialogue dans `EcranRelations.kt` ; tests `synchronisation::tests::relations`, `relations::tests::ressemblance` ; vérification sur l'appareil à exécuter (`mtest~relier-une-relation-sur-l-appareil~1`) |
| `req~section-proches~2` | écart | réalisée, vérification sur l'appareil à exécuter : `Referentiel::proches_par_categorie`, `ElementsListe.kt`, `OmniContactsApp.categories` ; `mtest~section-proches-sur-l-appareil~2` |
| `req~categories-de-liens~1` | écart | réalisée, vérification sur l'appareil à exécuter : `TypeRelation::categorie`, `SOIGNANTS`, `EcranRelations.kt` ; `mtest~section-proches-sur-l-appareil~2` |
| `req~synchronisation-relations~1` | conforme | `RELATED` en 4.0 (UID de la copie, sinon nom), convention Apple en 3.0, relation impossible à porter gardée au référentiel sans être réputée retirée, propriété non résolue conservée (`vcard/relations.rs`, `synchronisation.rs`, ADR-0011) ; champ « Relation » d'Android (`LignesContacts.relation`) ; tests `synchronisation::tests::relations`, `LignesContactsTest` |
| `req~relations-de-la-fiche-au-choix~1` | écart | réalisée, vérification sur l'appareil à exécuter : `VoletsRelations.kt`, `SectionRelations`, `ui/ReglageNoms.kt` ; `mtest~relations-de-la-fiche-sur-l-appareil~1` |

## Écarts ouverts

- `req~section-proches~2` : réalisée, à vérifier sur le Fairphone
  (`docs/verification-manuelle/android.md`, ToDo-0005).
