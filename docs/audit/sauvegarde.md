# Audit — sauvegarde

<!-- Miroir de spec/02-exigences/sauvegarde.md. Les verdicts sont écrits À LA
     MAIN. Le tableau de bord docs/audit/README.md est généré. -->

Miroir de [`spec/02-exigences/sauvegarde.md`](../../spec/02-exigences/sauvegarde.md).
Verdicts admis : `conforme` · `écart` · `non examiné`.

| Exigence | Verdict | Preuve / écart |
| --- | --- | --- |
| `req~sauvegarde-chiffree~1` | conforme | `Stockage::copier_vers` (copie d'un référentiel qui use de chaque table, relue identique) ; `Enveloppe.kt` et `Archive.kt` (`SauvegardeTest` : mot de passe faux, octet altéré, en-tête forgé, aucun secret) |
| `req~sauvegarde-automatique~1` | écart | réalisée : `Sauvegardes.kt` (écriture relue, puis élagage), `TravailSauvegarde.kt` ; échéance et choix des copies testés sur la JVM ; vérification sur l'appareil à exécuter (`mtest~sauvegarde-et-restauration-sur-l-appareil~1`) |
| `req~restauration-complete~1` | écart | réalisée : `Stockage::lire_copie` (étrangère, absente, tronquée : refus testés), `restaurer_base` en une transaction, `ReglagesSources.restaurer` et `revenir` (secrets rendus au retour en arrière, testé) ; vérification sur l'appareil à exécuter (`mtest~sauvegarde-et-restauration-sur-l-appareil~1`) |
| `req~corbeille-de-trente-jours~1` | écart | réalisée : `corbeille.rs` (garde, échéance, vidage, suppression propagée : testés), table des fiches datée, `EcranCorbeille.kt` ; vérification sur l'appareil à exécuter (`mtest~corbeille-sur-l-appareil~1`) |
| `req~restauration-d-une-fiche~1` | écart | réalisée : `Referentiel::sortir_de_la_corbeille` (suppression annulée, copie reliée, recréée ou laissée à une autre fiche, lecture seule, relations et rattachements : testés) ; vérification sur l'appareil à exécuter (`mtest~corbeille-sur-l-appareil~1`) |
| `req~restauration-sur-un-autre-appareil~1` | conforme | `Referentiel::oublier_copies`, `ReglagesSources.propresAuTelephone`, appareil reconnu par `ANDROID_ID` (ADR-0020) ; un même rang de SIM portant une autre personne ne change pas la fiche restaurée (test du pont) |
| `req~export-vcard-complet~1` | écart | réalisée, vérification sur l'appareil à exécuter : `Referentiel::exporter` (`fichier.rs`), `Carte::complete` (`vcard/fichier.rs`), `FichierContacts.kt`, `EcranFichierContacts.kt` ; tests `fichier::tests` ; `mtest~fichier-de-contacts-sur-l-appareil~1` |
| `req~import-d-un-fichier-vcard~1` | écart | réalisée, vérification sur l'appareil à exécuter : `Referentiel::importer_fichier`, `lire_fichier`, `apercu_vcard` ; tests `fichier::tests` ; `mtest~fichier-de-contacts-sur-l-appareil~1` ; essayé le 2026-12-31 avec un contact fictif, retrait de la source compris ; reste l'export depuis l'appareil |
| `req~verrouillage~1` | écart | réalisée, vérification sur l'appareil à exécuter : `Protection.kt`, `EcranProtection.kt`, `ActivitePrincipale` ; `mtest~protection-de-l-application~1` |
| `req~captures-interdites~1` | écart | réalisée, vérification sur l'appareil à exécuter : `Protection.kt`, `EcranProtection.kt`, `ActivitePrincipale` ; `mtest~protection-de-l-application~1` |
| `req~modifications-recentes~1` | écart | réalisée, vérification sur l'appareil à exécuter : `stockage/historique.rs`, `EcranModifications` ; `mtest~modifications-recentes~1` |
| `req~annuler-une-modification~1` | écart | réalisée, vérification sur l'appareil à exécuter : `Coeur::annuler_modification`, `EcranModifications` ; `mtest~modifications-recentes~1` |
