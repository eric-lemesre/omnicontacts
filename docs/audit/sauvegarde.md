# Audit — sauvegarde

<!-- Miroir de spec/02-exigences/sauvegarde.md. Les verdicts sont écrits À LA
     MAIN. Le tableau de bord docs/audit/README.md est généré. -->

Miroir de [`spec/02-exigences/sauvegarde.md`](../../spec/02-exigences/sauvegarde.md).
Verdicts admis : `conforme` · `écart` · `non examiné`.

| Exigence | Verdict | Preuve / écart |
| --- | --- | --- |
| `req~sauvegarde-chiffree~1` | conforme | `Stockage::copier_vers` (copie d'un référentiel qui use de chaque table, relue identique) ; `Enveloppe.kt` et `Archive.kt` (`SauvegardeTest` : mot de passe faux, octet altéré, en-tête forgé, aucun secret) |
| `req~sauvegarde-automatique~1` | écart | réalisée : `Sauvegardes.kt` (écriture relue, puis élagage), `TravailSauvegarde.kt` ; échéance et choix des copies testés sur la JVM ; vérification sur l'appareil à exécuter (`mtest~sauvegarde-et-restauration-sur-l-appareil~1`) |
| `req~restauration-complete~1` | écart | réalisée : `Stockage::lire_copie` (étrangère, absente, tronquée : refus testés), `restaurer_base` en une transaction, `ReglagesSources.restaurer` ; vérification sur l'appareil à exécuter (`mtest~sauvegarde-et-restauration-sur-l-appareil~1`) |
