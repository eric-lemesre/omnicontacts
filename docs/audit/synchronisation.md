# Audit — synchronisation

<!-- Miroir de spec/02-exigences/synchronisation.md. Les verdicts sont écrits À LA MAIN :
     c'est le jugement que la porte ne sait pas rendre. Le tableau de bord
     docs/audit/README.md, lui, est généré — ne pas l'éditer.
     Squelette des lignes manquantes :
       sh tools/audit.sh --squelette synchronisation -->

Miroir de [`spec/02-exigences/synchronisation.md`](../../spec/02-exigences/synchronisation.md).
Verdicts admis : `conforme` · `écart` · `non examiné`.

Exigences des lots 1 (D-2026-11-09), 2 (D-2026-11-11) et 5 (D-2026-11-15), jugées sur le code
et les tests des crates `crates/core` (ToDo-0002) et `crates/carddav`
(ToDo-0003). Les exigences encore proposées n'ont pas de ligne : elles ne se
jugent pas avant leur lot.

| Exigence | Verdict | Preuve / écart |
| --- | --- | --- |
| `req~source-carddav~1` | conforme | `crates/carddav` : REPORT addressbook-query, PUT sous `If-Match` (ou `If-None-Match: *`), DELETE ; carte désignée par son UID ; écriture refusée annulée dans le référentiel (`annuler_ecriture`), suppression reprogrammée ; mot de passe masqué au `Debug`, URL à identifiants refusée ; `tests/radicale.rs` (`sh tools/radicale.sh test`, Radicale 3.9.1 épinglé, ADR-0008) éprouve les deux critères, la conservation des propriétés inconnues, la modification concurrente et les suppressions |
| `req~reglages-par-source~1` | conforme | `reglages.rs` : `Reglages::default()` porte les quatre valeurs par défaut, `Sources::ajouter` les applique ; `synchronisation.rs` n'écrit vers une source que si sa direction le permet (lecture seule : base alignée sur la source, écriture seule : recouverte) ; tests des deux critères |
| `req~decouverte-du-carnet~1` | écart | réalisée : `crates/carddav/src/decouverte.rs` (adresse connue, principal, dossier de carnets ; redirections contrôlées une à une), `Fournisseurs.kt`, `EcranAjoutCarnet.kt`, champs déclarés au remplissage automatique (`ChampsConnexion.kt`) ; tests unitaires contre un serveur local (découverte, collections exclues, refus, redirection vers un autre hôte), test d'intégration contre Radicale ; à vérifier sur le Fairphone avec un vrai compte (`mtest~decouverte-du-carnet-sur-l-appareil~1`) |
| `req~ajout-en-lecture-seule~1` | écart | réalisée : `Coeur::ajouter_source` règle la direction avant le seul enregistrement, case cochée d'avance dans `EcranAjoutCarnet.kt` ; test unitaire des deux choix, relus après réouverture ; case et serveur inchangé à vérifier sur le Fairphone (`mtest~ajout-en-lecture-seule-sur-l-appareil~1`) |
| `req~retrait-d-une-source~1` | écart | réalisée : `crates/core/src/retrait.rs` (`apercu_retrait`, `retirer_source` : un sort exigé pour chaque contact venu de la seule source, refus sans effet), `Carte::transposer` (photo et propriétés non interprétées portées à la source d'arrivée), rattachement d'un doublon certain par `importer` ; `EcranRetrait.kt` ; tests du cœur des cinq critères et des refus, tests JVM du choix commun et des exceptions ; geste joué en émulateur le 2026-12-28 ; à vérifier sur le Fairphone (`mtest~retrait-d-une-source-sur-l-appareil~1`) |
| `req~autorite-par-champ~1` | conforme | `Sources::qui_fait_foi` : la source désignée pour le champ, à défaut la référence générale ; `fusion.rs` : la source gagnante impose sa valeur ; tests des deux critères (Google pour les téléphones, Nextcloud pour les adresses) |
| `req~source-de-reference-unique~2` | conforme | `crates/core/src/reglages.rs` : `Sources::regler` et `designer_pour_champ` refusent une seconde référence au même niveau, l'erreur nomme la source en place ; tests des deux critères |
| `req~autorite-de-la-reference~2` | conforme | `Sources::gagnant` : la source qui fait foi pour le champ l'emporte si ses conflits sont réglés sur « l'autorité gagne », jamais la référence générale sur le champ d'une autre ; `fusionner` retient alors sa valeur sans divergence ; tests des deux critères |
| `req~fusion-trois-voies~1` | conforme | `crates/core/src/fusion.rs` : `fusionner` compare référentiel, source et base par clés normalisées, champ par champ ; test du critère (téléphone côté source, adresse côté référentiel, sans divergence) |
| `req~modification-unilaterale-appliquee~1` | conforme | `fusionner` : un seul côté changé s'applique à l'autre, un même changement des deux côtés n'écrit rien ; tests des deux critères |
| `req~divergence-soumise-a-decision~1` | conforme | `fusionner` signale la divergence sans gagnant et garde la valeur du référentiel ; `Referentiel::synchroniser` soumet une décision de divergence (mise à jour, jamais dupliquée ; close quand l'accord revient) ; test du critère au niveau du moteur |
| `req~type-personnalise~1` | conforme | `vcard/mod.rs` (`libelle_de`), `vcard/ecriture.rs` (`produites`), `TypesValeur.kt`, `LignesContacts.kt`, `ContactsLocaux.kt` ; tests de lecture, d'écriture et de remplacement, et de relecture du stockage |
| `req~type-d-une-valeur-propage~1` | conforme | `fusion.rs` (`fusionner_types`, à trois voies avec la dernière carte connue) appelée par `synchronisation.rs` ; tests des trois critères et de la lecture seule |
| `req~multivalues-par-valeur-normalisee~1` | conforme | `normalisation.rs` (clés) et `fusion.rs` (combinaison valeur par valeur ; divergence seulement pour une valeur remplacée différemment des deux côtés) ; tests des deux critères |
| `req~numero-unique-par-fiche~1` | conforme | `fiche.rs` (`sans_doublon`, à la relecture, à la saisie et à l'import), `vcard/ecriture.rs` (écriture gardée d'abord) ; tests `un_numero_en_double_sur_la_source_est_unique_sur_la_fiche_sans_ecriture` et `une_carte_reecrite_perd_ses_numeros_en_double_et_garde_le_plus_complet` |
| `req~adresse-unique-par-fiche~1` | conforme | `cle_d_unicite`, `sans_doublon`, `accorder` (`synchronisation.rs`) ; `synchronisation/tests.rs`, un test par critère et le changement venu de la source |
| `req~synchronisation-non-bloquante~1` | conforme | `Referentiel::synchroniser` fusionne chaque champ et chaque fiche indépendamment des décisions ouvertes ; test du critère (nom en attente, téléphone de la même fiche et autre fiche appliqués) |
| `req~suppression-sans-destruction~1` | conforme | `traiter_disparition` : sur « demander », la fiche et son lien restent intacts et une décision de suppression est soumise ; une copie illisible ne vaut pas suppression ; test du critère |
| `req~detection-doublons~1` | conforme | `crates/core/src/doublons.rs` : téléphone et e-mail par clés normalisées, nom plié (casse, accents, ponctuation, ordre des mots) ; certain ou probable selon D-2026-11-10 ; tests des deux critères, dont l'import de même e-mail |
| `req~traitement-des-doublons~1` | conforme | `Referentiel::synchroniser` (import) : un doublon certain se rattache à la fiche existante et s'y fusionne, un probable donne une seconde fiche et une décision ; tests des deux critères |
| `req~import-stockage-local~1` | écart | réalisée : `crates/core/src/import.rs` (source d'import en lecture seule, suppressions ignorées ; copie vCard 4.0 rapprochée par `synchroniser`), pont `importer` et `copies_liees`, `android/…/stockage/` et `SectionStockageLocal.kt` ; tests du cœur des trois critères (doublons, import rejoué, originaux retirés : fiches intactes et détachées), test du pont après réouverture, tests JVM de la traduction ; lecture et retrait dans le vrai stockage local à vérifier sur le Fairphone (`mtest~import-stockage-local-sur-l-appareil~1`) |
| `req~source-sim-lecture-seule~1` | écart | réalisée : source d'import en lecture seule (`ajouter_source_import`), `android/…/stockage/CarteSim.kt` (`SimPhonebookContract`, ADN de chaque abonnement, source sautée sans annuaire lisible), relecture par `AdaptateurSynchro`, aucun code d'écriture ; tests du cœur des deux critères (entrée en fiche nom et numéro, fiche modifiée sans écriture), tests JVM de la traduction ; lecture de la vraie SIM à vérifier sur le Fairphone (`mtest~sim-en-lecture-seule-sur-l-appareil~1`) |
| `req~source-google~1` | écart | réalisée : `crates/carddav/src/oauth.rs` (PKCE S256, `state`, échange et renouvellement, `invalid_grant` distingué, jetons masqués au `Debug`), client CardDAV sous `Bearer` listant par `PROPFIND` puis `addressbook-multiget`, pont `synchroniser_google`, `EcouteGoogle.kt`, `ConnexionGoogle.kt` et `SectionGoogle.kt` (ADR-0028), `EcouteGoogleTest`, jeton de renouvellement chiffré par le coffre ; tests unitaires du deuxième critère contre un serveur local et du vecteur de la RFC 7636, test d'intégration du troisième contre Radicale ; premier critère à vérifier sur le Fairphone avec un vrai compte, après création du client OAuth par l'utilisateur (`mtest~google-sans-services-play~1`) |
| `req~comptes-du-telephone~2` | écart | réalisée : `stockage/ComptesTelephone.kt`, `AdaptateurSynchro.lireComptes`, `import.rs` (relations, groupes) ; `ComptesTelephoneTest`, `import/tests.rs` ; import constaté sur le Fairphone (4 622 contacts réunis en 2 510 fiches), procédure entière à exécuter (`mtest~comptes-du-telephone-repris~1`) |
| `req~contacts-jamais-envoyes~1` | écart | réalisée, vérification sur l'appareil à exécuter : `EnvoiCompte.kt`, `StockageLocal.envoi`, `EcranSources`, `EcranEcriture` ; `EnvoiCompteTest` ; `mtest~contacts-jamais-envoyes-sur-l-appareil~1` |
| `req~copie-en-masse~1` | écart | réalisée, vérification sur l'appareil à exécuter : `Referentiel::copier_vers_la_source`, `seulement_dans`, `DialogueCopie.kt` ; `mtest~copie-en-masse-sur-l-appareil~1` |
| `req~ecriture-vers-les-comptes~1` | écart | réalisée : `envoi.rs`, `synchronisation.rs`, `stockage/PlanEnvoi.kt`, `stockage/EcrivainCompte.kt`, `ui/EcranEcriture.kt` ; `envoi/tests.rs`, `PlanEnvoiTest`, `EcritureTest` ; procédure sur l'appareil à exécuter |
| `req~partage-par-contact~1` | écart | réalisée : `Partage`, `partager_fiche`, `ajouter_a_la_source`, `retirer_de_la_source`, `ui/Origines.kt` ; `envoi/tests.rs`, `EcritureTest` ; procédure sur l'appareil à exécuter |

## Écarts ouverts

- `req~import-stockage-local~1` : procédure sur l'appareil à exécuter (ToDo-0006).
- `req~source-sim-lecture-seule~1` : procédure sur l'appareil à exécuter (ToDo-0006).
- `req~source-google~1` : client OAuth à créer par l'utilisateur, puis procédure sur l'appareil (ToDo-0006).
