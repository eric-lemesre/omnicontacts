//! Stockage du référentiel dans une base SQLite locale (ADR-0003).
//!
//! Le référentiel se charge en entier et s'enregistre en entier, dans une
//! seule transaction d'écriture : un carnet d'adresses tient en mémoire, et
//! la base reste à chaque instant l'image d'un état cohérent.
//!
//! Discipline de transaction : l'écriture prend son verrou d'emblée
//! (`BEGIN IMMEDIATE`, sans escalade d'un verrou de lecture) ; elle ne
//! contient que des ordres SQL préparés, jamais d'attente extérieure (réseau,
//! analyse de vCard) ; elle touche les tables toujours dans le même ordre —
//! enfants avant parents pour vider, parents avant enfants pour remplir.

mod historique;

use std::collections::{BTreeMap, BTreeSet};
use std::path::Path;

use rusqlite::{
    Connection, OpenFlags, OptionalExtension, Transaction, TransactionBehavior, params,
};

use crate::canaux::{Canal, TypeCanal};
use crate::champ::{Champ, Origine, Provenance, Valeur};
use crate::cles::ClePublique;
use crate::corbeille::{FicheSupprimee, Reliure};
use crate::decisions::{
    Action, Decision, IssueDoublon, IssueSuppression, Nature, Resolution, Statut, Versions,
};
use crate::fiche::{Fiche, Lien};
use crate::identifiants::{DecisionId, FicheId, SourceId};
use crate::notes::NoteDatee;
use crate::photos::Photo;
use crate::rappels::Rappel;
use crate::recontacter::Cadence;
use crate::referentiel::Referentiel;
use crate::reglages::{Autorite, Conflits, Direction, Partage, Reglages, Source, Suppressions};
use crate::relations::TypeRelation;
use crate::suivi::Suivi;
use crate::temps::Horodatage;
use crate::vcard::Version;

pub use historique::{Changement, Modification, ValeurPassee};

/// Version du schéma que ce code écrit et sait lire.
const VERSION_SCHEMA: i64 = 16;

/// Migrations du schéma : chacune mène de la version précédente à la sienne.
const MIGRATIONS: [(i64, &str); 16] = [
    (1, SCHEMA_1),
    (2, SCHEMA_2),
    (3, SCHEMA_3),
    (4, SCHEMA_4),
    (5, SCHEMA_5),
    (6, SCHEMA_6),
    (7, SCHEMA_7),
    (8, SCHEMA_8),
    (9, SCHEMA_9),
    (10, SCHEMA_10),
    (11, SCHEMA_11),
    (12, SCHEMA_12),
    (13, SCHEMA_13),
    (14, SCHEMA_14),
    (15, historique::SCHEMA_15),
    (16, SCHEMA_16),
];

/// Schéma d'origine.
const SCHEMA_1: &str = "
CREATE TABLE sources (
    id           TEXT PRIMARY KEY,
    nom          TEXT NOT NULL,
    version      TEXT NOT NULL CHECK (version IN ('3.0', '4.0')),
    direction    TEXT NOT NULL,
    autorite     TEXT NOT NULL,
    suppressions TEXT NOT NULL,
    conflits     TEXT NOT NULL
) STRICT;
CREATE TABLE autorite_par_champ (
    champ     TEXT PRIMARY KEY,
    source_id TEXT NOT NULL REFERENCES sources (id) ON DELETE CASCADE
) STRICT;
CREATE TABLE fiches (
    id TEXT PRIMARY KEY
) STRICT;
CREATE TABLE valeurs (
    fiche_id TEXT    NOT NULL REFERENCES fiches (id) ON DELETE CASCADE,
    champ    TEXT    NOT NULL,
    rang     INTEGER NOT NULL,
    texte    TEXT    NOT NULL,
    types    TEXT    NOT NULL,
    origine  TEXT,
    date     INTEGER NOT NULL,
    PRIMARY KEY (fiche_id, champ, rang)
) STRICT;
CREATE TABLE liens (
    fiche_id    TEXT    NOT NULL REFERENCES fiches (id) ON DELETE CASCADE,
    source_id   TEXT    NOT NULL REFERENCES sources (id),
    uid         TEXT    NOT NULL,
    etag        TEXT,
    carte       TEXT,
    a_restaurer INTEGER NOT NULL CHECK (a_restaurer IN (0, 1)),
    PRIMARY KEY (fiche_id, source_id),
    UNIQUE (source_id, uid)
) STRICT;
CREATE TABLE bases (
    fiche_id  TEXT    NOT NULL,
    source_id TEXT    NOT NULL,
    champ     TEXT    NOT NULL,
    rang      INTEGER NOT NULL,
    texte     TEXT    NOT NULL,
    PRIMARY KEY (fiche_id, source_id, champ, rang),
    FOREIGN KEY (fiche_id, source_id) REFERENCES liens (fiche_id, source_id) ON DELETE CASCADE
) STRICT;
CREATE TABLE decisions (
    id          TEXT    PRIMARY KEY,
    rang        INTEGER NOT NULL UNIQUE,
    nature      TEXT    NOT NULL,
    champ       TEXT,
    autre_fiche TEXT,
    fiche_id    TEXT    NOT NULL,
    source_id   TEXT    NOT NULL,
    creee_le    INTEGER NOT NULL,
    statut      TEXT    NOT NULL,
    resolution  TEXT
) STRICT;
CREATE TABLE decision_textes (
    decision_id TEXT    NOT NULL REFERENCES decisions (id) ON DELETE CASCADE,
    role        TEXT    NOT NULL CHECK (role IN ('referentiel', 'source', 'base', 'saisie')),
    rang        INTEGER NOT NULL,
    texte       TEXT    NOT NULL,
    PRIMARY KEY (decision_id, role, rang)
) STRICT;
CREATE TABLE a_supprimer (
    source_id TEXT NOT NULL,
    uid       TEXT NOT NULL,
    PRIMARY KEY (source_id, uid)
) STRICT;
CREATE TABLE ignorees (
    source_id TEXT NOT NULL,
    uid       TEXT NOT NULL,
    PRIMARY KEY (source_id, uid)
) STRICT;
";

/// Version 2 : relations (lot 4) — mémoire des relations par lien, fiche
/// « moi », inverses déclarés des types de relation.
const SCHEMA_2: &str = "
CREATE TABLE memoires (
    fiche_id  TEXT NOT NULL,
    source_id TEXT NOT NULL,
    rendu     TEXT NOT NULL,
    texte     TEXT NOT NULL,
    PRIMARY KEY (fiche_id, source_id, rendu),
    FOREIGN KEY (fiche_id, source_id) REFERENCES liens (fiche_id, source_id) ON DELETE CASCADE
) STRICT;
CREATE TABLE moi (
    seule    INTEGER PRIMARY KEY CHECK (seule = 1),
    fiche_id TEXT    NOT NULL REFERENCES fiches (id) ON DELETE CASCADE
) STRICT;
CREATE TABLE inverses (
    type    TEXT PRIMARY KEY,
    inverse TEXT NOT NULL
) STRICT;
";

/// Version 3 : groupes créés dans l'application, par leur chemin (lot 4).
const SCHEMA_3: &str = "
CREATE TABLE groupes (
    chemin TEXT PRIMARY KEY
) STRICT;
";

/// Version 4 : canaux (lot 4) — messageries déclarées, notes et classements
/// pro et perso, par fiche.
const SCHEMA_4: &str = "
CREATE TABLE canaux (
    fiche_id    TEXT    NOT NULL REFERENCES fiches (id) ON DELETE CASCADE,
    rang        INTEGER NOT NULL,
    type        TEXT    NOT NULL,
    identifiant TEXT    NOT NULL,
    PRIMARY KEY (fiche_id, rang)
) STRICT;
CREATE TABLE notes_canaux (
    fiche_id TEXT NOT NULL REFERENCES fiches (id) ON DELETE CASCADE,
    canal    TEXT NOT NULL,
    note     TEXT NOT NULL,
    PRIMARY KEY (fiche_id, canal)
) STRICT;
CREATE TABLE classements (
    fiche_id TEXT    NOT NULL REFERENCES fiches (id) ON DELETE CASCADE,
    contexte TEXT    NOT NULL CHECK (contexte IN ('pro', 'perso')),
    rang     INTEGER NOT NULL,
    canal    TEXT    NOT NULL,
    PRIMARY KEY (fiche_id, contexte, rang)
) STRICT;
";

/// Version 5 : corbeille (lot 7) — une fiche supprimée reste dans les mêmes
/// tables, datée, avec les relations d'autres fiches qui la désignaient.
const SCHEMA_5: &str = "
ALTER TABLE fiches ADD COLUMN supprimee_le INTEGER;
ALTER TABLE fiches ADD COLUMN etait_moi INTEGER NOT NULL DEFAULT 0 CHECK (etait_moi IN (0, 1));
CREATE TABLE relations_perdues (
    fiche_id TEXT    NOT NULL REFERENCES fiches (id) ON DELETE CASCADE,
    rang     INTEGER NOT NULL,
    porteuse TEXT    NOT NULL,
    texte    TEXT    NOT NULL,
    types    TEXT    NOT NULL,
    origine  TEXT,
    date     INTEGER NOT NULL,
    PRIMARY KEY (fiche_id, rang)
) STRICT;
CREATE TABLE reliures_perdues (
    fiche_id  TEXT NOT NULL REFERENCES fiches (id) ON DELETE CASCADE,
    porteuse  TEXT NOT NULL,
    source_id TEXT NOT NULL,
    rendu     TEXT NOT NULL,
    texte     TEXT NOT NULL,
    PRIMARY KEY (fiche_id, porteuse, source_id, rendu)
) STRICT;
";

/// Version 6 : suivi des fiches (lot 8) — favori.
const SCHEMA_6: &str = "
CREATE TABLE suivis (
    fiche_id TEXT    PRIMARY KEY REFERENCES fiches (id) ON DELETE CASCADE,
    favori   INTEGER NOT NULL CHECK (favori IN (0, 1))
) STRICT;
";

/// Version 7 : exception aux rappels (lot 9).
const SCHEMA_7: &str = "
ALTER TABLE suivis ADD COLUMN rappel TEXT NOT NULL DEFAULT 'suivre'
    CHECK (rappel IN ('suivre', 'toujours', 'jamais'));
";

/// Version 8 : rythme des échanges (lot 9) ; jours comptés depuis 1970.
const SCHEMA_8: &str = "
ALTER TABLE suivis ADD COLUMN rythme INTEGER CHECK (rythme > 0);
ALTER TABLE suivis ADD COLUMN dernier_echange INTEGER;
ALTER TABLE suivis ADD COLUMN reporte_au INTEGER;
";

/// Version 9 : photos candidates (lot 6). Les images sont à part : seules les
/// nouvelles s'écrivent, quand le reste se réécrit à chaque enregistrement.
const SCHEMA_9: &str = "
CREATE TABLE images (
    id     TEXT PRIMARY KEY,
    octets BLOB NOT NULL
) STRICT;
CREATE TABLE photos (
    fiche_id   TEXT    NOT NULL REFERENCES fiches (id) ON DELETE CASCADE,
    rang       INTEGER NOT NULL,
    image_id   TEXT    NOT NULL REFERENCES images (id),
    provenance TEXT    NOT NULL,
    date       INTEGER NOT NULL,
    retenue    INTEGER NOT NULL CHECK (retenue IN (0, 1)),
    PRIMARY KEY (fiche_id, rang)
) STRICT;
ALTER TABLE liens ADD COLUMN photo TEXT;
";

/// Version 11 : ce que chaque source reçoit d'une fiche (ADR-0027) ; `*` vaut
/// toute la fiche, sinon la liste des champs ; nul, le défaut de la source.
const SCHEMA_11: &str = "
ALTER TABLE sources ADD COLUMN partage TEXT NOT NULL DEFAULT '*';
ALTER TABLE liens ADD COLUMN partage TEXT;
";

/// Version 12 : rangements reçus de chaque service dont les groupes se suivent
/// (ADR-0029).
const SCHEMA_12: &str = "
CREATE TABLE groupes_recus (
    service  TEXT NOT NULL,
    chemin   TEXT NOT NULL,
    fiche_id TEXT NOT NULL REFERENCES fiches (id) ON DELETE CASCADE,
    PRIMARY KEY (service, chemin, fiche_id)
) STRICT;
";

/// Version 14 : fiches archivées, personnes décédées.
const SCHEMA_14: &str = "
ALTER TABLE suivis ADD COLUMN archivee INTEGER NOT NULL DEFAULT 0 CHECK (archivee IN (0, 1));
ALTER TABLE suivis ADD COLUMN decedee INTEGER NOT NULL DEFAULT 0 CHECK (decedee IN (0, 1));
";

/// Version 13 : traces des clés publiques communes à une fiche et à sa copie,
/// séparées par des virgules (ADR-0032).
const SCHEMA_13: &str = "
ALTER TABLE liens ADD COLUMN cles TEXT NOT NULL DEFAULT '';
";

/// Version 10 : clés publiques des contacts (ADR-0025).
const SCHEMA_10: &str = "
CREATE TABLE cles_publiques (
    fiche_id   TEXT    NOT NULL REFERENCES fiches (id) ON DELETE CASCADE,
    rang       INTEGER NOT NULL,
    empreinte  TEXT    NOT NULL,
    octets     BLOB    NOT NULL,
    provenance TEXT    NOT NULL,
    date       INTEGER NOT NULL,
    verifiee   INTEGER NOT NULL CHECK (verifiee IN (0, 1)),
    PRIMARY KEY (fiche_id, rang)
) STRICT;
";

/// Version 16 : notes datées, que seule l'application garde.
const SCHEMA_16: &str = "
CREATE TABLE notes_datees (
    fiche_id TEXT    NOT NULL REFERENCES fiches (id) ON DELETE CASCADE,
    rang     INTEGER NOT NULL,
    jour     INTEGER NOT NULL,
    texte    TEXT    NOT NULL,
    PRIMARY KEY (fiche_id, rang)
) STRICT;
";

/// Erreur de stockage.
#[derive(Debug, thiserror::Error)]
pub enum ErreurStockage {
    /// Erreur rendue par SQLite.
    #[error("base SQLite : {0}")]
    Sqlite(#[from] rusqlite::Error),
    /// La base a été écrite par une version plus récente du schéma.
    #[error("schéma de version {0} inconnu de cette version (au plus {VERSION_SCHEMA})")]
    SchemaInconnu(i64),
    /// Le fichier n'est pas une base du référentiel.
    #[error("ce fichier n'est pas une base du référentiel")]
    BaseEtrangere,
    /// Une valeur relue ne se décode pas : base altérée.
    #[error("valeur illisible dans la colonne {colonne} : « {valeur} »")]
    ValeurIllisible {
        /// Table et colonne.
        colonne: &'static str,
        /// Valeur relue.
        valeur: String,
    },
}

type Resultat<T> = Result<T, ErreurStockage>;

/// Base SQLite du référentiel.
#[derive(Debug)]
pub struct Stockage {
    connexion: Connection,
}

impl Stockage {
    /// Ouvre la base, la crée au besoin et met son schéma à jour.
    ///
    /// # Errors
    ///
    /// [`ErreurStockage`] si la base ne s'ouvre pas ou porte un schéma plus
    /// récent que ce code.
    pub fn ouvrir(chemin: &Path) -> Resultat<Self> {
        Self::preparer(Connection::open(chemin)?)
    }

    /// Base en mémoire, pour les essais.
    ///
    /// # Errors
    ///
    /// [`ErreurStockage::Sqlite`] si SQLite ne l'ouvre pas.
    pub fn en_memoire() -> Resultat<Self> {
        Self::preparer(Connection::open_in_memory()?)
    }

    /// Écrit une copie de la base, cohérente et d'un seul tenant, dans un
    /// fichier qui n'existe pas encore.
    ///
    /// # Errors
    ///
    /// [`ErreurStockage::Sqlite`] si le fichier existe déjà ou ne s'écrit
    /// pas.
    // [impl->req~sauvegarde-chiffree~1]
    pub fn copier_vers(&self, chemin: &Path) -> Resultat<()> {
        self.connexion
            .execute("VACUUM INTO ?1", [chemin.to_string_lossy()])?;
        Ok(())
    }

    /// Référentiel que porte une copie de la base. La copie est contrôlée,
    /// puis mise au schéma courant ; un fichier absent ou étranger est
    /// refusé, jamais créé ni adopté.
    ///
    /// # Errors
    ///
    /// [`ErreurStockage`] si le fichier n'est pas une base du référentiel,
    /// s'il est altéré ou d'un schéma plus récent.
    // [impl->req~restauration-complete~1]
    pub fn lire_copie(chemin: &Path) -> Resultat<Referentiel> {
        let connexion = Connection::open_with_flags(chemin, OpenFlags::SQLITE_OPEN_READ_WRITE)?;
        let version: i64 = connexion.pragma_query_value(None, "user_version", |l| l.get(0))?;
        if version < 1 {
            return Err(ErreurStockage::BaseEtrangere);
        }
        let controle: String =
            connexion.pragma_query_value(None, "integrity_check", |l| l.get(0))?;
        if controle != "ok" {
            return Err(ErreurStockage::BaseEtrangere);
        }
        Self::preparer(connexion)?.charger()
    }

    fn preparer(mut connexion: Connection) -> Resultat<Self> {
        connexion.pragma_update(None, "foreign_keys", true)?;
        connexion.pragma_update(None, "journal_mode", "WAL")?;
        connexion.busy_timeout(std::time::Duration::from_secs(5))?;
        let version: i64 = connexion.pragma_query_value(None, "user_version", |l| l.get(0))?;
        if version > VERSION_SCHEMA {
            return Err(ErreurStockage::SchemaInconnu(version));
        }
        if version < VERSION_SCHEMA {
            // Toutes les migrations dues en une transaction : la base passe
            // à la version courante, ou reste où elle était.
            let transaction =
                connexion.transaction_with_behavior(TransactionBehavior::Immediate)?;
            for (cible, schema) in MIGRATIONS {
                if cible > version {
                    transaction.execute_batch(schema)?;
                }
            }
            transaction.pragma_update(None, "user_version", VERSION_SCHEMA)?;
            transaction.commit()?;
        }
        Ok(Self { connexion })
    }

    /// Enregistre le référentiel entier, à la place du précédent, en une
    /// seule transaction.
    ///
    /// # Errors
    ///
    /// [`ErreurStockage::Sqlite`] ; la base garde alors l'état précédent.
    // [impl->req~fiche-maitre-identifiant-stable~1]
    // [impl->req~provenance-par-champ~1]
    // [impl->req~conservation-proprietes-inconnues~1]
    pub fn enregistrer(&mut self, referentiel: &Referentiel) -> Resultat<()> {
        self.enregistrer_le(referentiel, Horodatage::maintenant())
    }

    /// Comme [`Stockage::enregistrer`], à la date donnée : celle que porteront
    /// les modifications notées au passage.
    ///
    /// # Errors
    ///
    /// Les mêmes.
    // [impl->req~modifications-recentes~1]
    pub fn enregistrer_le(&mut self, referentiel: &Referentiel, le: Horodatage) -> Resultat<()> {
        let transaction = self
            .connexion
            .transaction_with_behavior(TransactionBehavior::Immediate)?;
        let avant = historique::valeurs_enregistrees(&transaction)?;
        vider(&transaction)?;
        ecrire_sources(&transaction, referentiel)?;
        ecrire_fiches(&transaction, referentiel)?;
        ecrire_photos(&transaction, referentiel)?;
        ecrire_cles(&transaction, referentiel)?;
        ecrire_notes(&transaction, referentiel)?;
        ecrire_decisions(&transaction, referentiel)?;
        ecrire_copies(&transaction, referentiel)?;
        historique::noter(&transaction, avant, referentiel, le)?;
        transaction.commit()?;
        Ok(())
    }

    /// Modifications des trente derniers jours, la plus récente d'abord.
    ///
    /// # Errors
    ///
    /// [`ErreurStockage`] si la lecture échoue ou si une valeur ne se décode
    /// pas.
    pub fn modifications(&self, maintenant: Horodatage) -> Resultat<Vec<Modification>> {
        historique::lire(&self.connexion, maintenant)
    }

    /// Charge le référentiel enregistré ; un référentiel vide si rien ne
    /// l'a encore été.
    ///
    /// # Errors
    ///
    /// [`ErreurStockage`] si la lecture échoue ou si une valeur ne se
    /// décode pas.
    pub fn charger(&self) -> Resultat<Referentiel> {
        let mut referentiel = Referentiel::new();
        lire_sources(&self.connexion, &mut referentiel)?;
        lire_fiches(&self.connexion, &mut referentiel)?;
        lire_decisions(&self.connexion, &mut referentiel)?;
        lire_copies(&self.connexion, &mut referentiel)?;
        lire_photos(&self.connexion, &mut referentiel)?;
        lire_cles(&self.connexion, &mut referentiel)?;
        lire_notes(&self.connexion, &mut referentiel)?;
        lire_corbeille(&self.connexion, &mut referentiel)?;
        Ok(referentiel)
    }
}

// ---------------------------------------------------------------- écriture

fn vider(transaction: &Transaction<'_>) -> Resultat<()> {
    transaction.execute_batch(
        "DELETE FROM photos;
         DELETE FROM cles_publiques;
         DELETE FROM notes_datees;
         DELETE FROM suivis;
         DELETE FROM reliures_perdues;
         DELETE FROM relations_perdues;
         DELETE FROM classements;
         DELETE FROM notes_canaux;
         DELETE FROM canaux;
         DELETE FROM groupes_recus;
         DELETE FROM groupes;
         DELETE FROM inverses;
         DELETE FROM moi;
         DELETE FROM memoires;
         DELETE FROM ignorees;
         DELETE FROM a_supprimer;
         DELETE FROM decision_textes;
         DELETE FROM decisions;
         DELETE FROM bases;
         DELETE FROM liens;
         DELETE FROM valeurs;
         DELETE FROM fiches;
         DELETE FROM autorite_par_champ;
         DELETE FROM sources;",
    )?;
    Ok(())
}

fn ecrire_sources(transaction: &Transaction<'_>, referentiel: &Referentiel) -> Resultat<()> {
    let mut source = transaction.prepare_cached(
        "INSERT INTO sources (id, nom, version, direction, autorite, suppressions, conflits, partage)
         VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8)",
    )?;
    for s in referentiel.sources().toutes() {
        let r = s.reglages;
        source.execute(params![
            s.id.to_string(),
            s.nom,
            s.version.texte(),
            code_direction(r.direction),
            code_autorite(r.autorite),
            code_suppressions(r.suppressions),
            code_conflits(r.conflits),
            code_partage(&s.partage),
        ])?;
    }
    let mut designation = transaction
        .prepare_cached("INSERT INTO autorite_par_champ (champ, source_id) VALUES (?1, ?2)")?;
    for (champ, id) in referentiel.sources().designations() {
        designation.execute(params![champ.propriete_vcard(), id.to_string()])?;
    }
    Ok(())
}

fn ecrire_fiches(transaction: &Transaction<'_>, referentiel: &Referentiel) -> Resultat<()> {
    let mut fiche = transaction
        .prepare_cached("INSERT INTO fiches (id, supprimee_le, etait_moi) VALUES (?1, ?2, ?3)")?;
    let mut valeur = transaction.prepare_cached(
        "INSERT INTO valeurs (fiche_id, champ, rang, texte, types, origine, date)
         VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7)",
    )?;
    let mut lien = transaction.prepare_cached(
        "INSERT INTO liens (fiche_id, source_id, uid, etag, carte, a_restaurer, photo, partage, cles)
         VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?9)",
    )?;
    let mut base = transaction.prepare_cached(
        "INSERT INTO bases (fiche_id, source_id, champ, rang, texte) VALUES (?1, ?2, ?3, ?4, ?5)",
    )?;
    let mut memoire = transaction.prepare_cached(
        "INSERT INTO memoires (fiche_id, source_id, rendu, texte) VALUES (?1, ?2, ?3, ?4)",
    )?;
    // Une copie reprise par une fiche présente n'appartient plus à celle de
    // la corbeille.
    let presentes: BTreeSet<(SourceId, &str)> = referentiel
        .fiches()
        .flat_map(Fiche::liens)
        .map(|l| (l.source, l.uid.as_str()))
        .collect();
    let toutes = referentiel.fiches().map(|f| (f, None)).chain(
        referentiel
            .corbeille
            .values()
            .map(|jetee| (&jetee.fiche, Some(jetee))),
    );
    for (f, jetee) in toutes {
        let id = f.id().to_string();
        fiche.execute(params![
            id,
            jetee.map(|j| j.le.millis()),
            jetee.is_some_and(|j| j.moi)
        ])?;
        for (champ, valeurs) in f.champs() {
            for (rang, v) in valeurs.iter().enumerate() {
                let origine = match v.provenance.origine {
                    Origine::Referentiel => None,
                    Origine::Source(source) => Some(source.to_string()),
                };
                valeur.execute(params![
                    id,
                    champ.propriete_vcard(),
                    rang_sql(rang),
                    v.texte,
                    types_en_texte(&v.types),
                    origine,
                    v.provenance.date.millis(),
                ])?;
            }
        }
        for l in f.liens() {
            if jetee.is_some() && presentes.contains(&(l.source, l.uid.as_str())) {
                continue;
            }
            let source = l.source.to_string();
            lien.execute(params![
                id,
                source,
                l.uid,
                l.etag,
                l.carte,
                l.a_restaurer,
                l.photo.map(|p| p.to_string()),
                l.partage.as_ref().map(code_partage),
                l.cles
                    .iter()
                    .map(String::as_str)
                    .collect::<Vec<_>>()
                    .join(","),
            ])?;
            for (champ, textes) in &l.base {
                for (rang, texte) in textes.iter().enumerate() {
                    base.execute(params![
                        id,
                        source,
                        champ.propriete_vcard(),
                        rang_sql(rang),
                        texte
                    ])?;
                }
            }
            for (rendu, texte) in &l.memoire {
                memoire.execute(params![id, source, rendu, texte])?;
            }
        }
    }
    if let Some(moi) = referentiel.moi() {
        transaction.execute(
            "INSERT INTO moi (seule, fiche_id) VALUES (1, ?1)",
            params![moi.to_string()],
        )?;
    }
    let mut inverse =
        transaction.prepare_cached("INSERT INTO inverses (type, inverse) VALUES (?1, ?2)")?;
    for (a, b) in referentiel.inverses().couples() {
        inverse.execute(params![a, b])?;
    }
    let mut groupe = transaction.prepare_cached("INSERT INTO groupes (chemin) VALUES (?1)")?;
    for chemin in &referentiel.groupes {
        groupe.execute(params![chemin])?;
    }
    let mut recu = transaction.prepare_cached(
        "INSERT INTO groupes_recus (service, chemin, fiche_id) VALUES (?1, ?2, ?3)",
    )?;
    for (service, rangements) in &referentiel.groupes_recus {
        // Une fiche supprimée depuis n'y a plus de rangement à suivre.
        for (chemin, fiche) in rangements {
            if referentiel.fiches.contains_key(fiche) {
                recu.execute(params![service, chemin, fiche.to_string()])?;
            }
        }
    }
    ecrire_canaux(transaction, referentiel)?;
    ecrire_suivis(transaction, referentiel)?;
    ecrire_relations_perdues(transaction, referentiel)
}

fn ecrire_notes(transaction: &Transaction<'_>, referentiel: &Referentiel) -> Resultat<()> {
    let mut note = transaction.prepare_cached(
        "INSERT INTO notes_datees (fiche_id, rang, jour, texte) VALUES (?1, ?2, ?3, ?4)",
    )?;
    let jetees = referentiel
        .corbeille
        .iter()
        .filter_map(|(id, jetee)| Some((id, jetee.notes.as_ref()?)));
    for (fiche, notes) in referentiel.notes.iter().chain(jetees) {
        for (rang, n) in notes.iter().enumerate() {
            note.execute(params![fiche.to_string(), rang_sql(rang), n.jour, n.texte])?;
        }
    }
    Ok(())
}

fn ecrire_suivis(transaction: &Transaction<'_>, referentiel: &Referentiel) -> Resultat<()> {
    let mut suivi = transaction.prepare_cached(
        "INSERT INTO suivis (fiche_id, favori, rappel, rythme, dernier_echange, reporte_au,
         archivee, decedee) VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8)",
    )?;
    let jetes = referentiel
        .corbeille
        .iter()
        .filter_map(|(id, jetee)| Some((id, jetee.suivi.as_ref()?)));
    for (fiche, s) in referentiel.suivis.iter().chain(jetes) {
        suivi.execute(params![
            fiche.to_string(),
            s.favori,
            s.rappel.code(),
            s.cadence.rythme,
            s.cadence.dernier,
            s.cadence.reporte_au,
            s.archivee,
            s.decedee
        ])?;
    }
    Ok(())
}

fn ecrire_photos(transaction: &Transaction<'_>, referentiel: &Referentiel) -> Resultat<()> {
    let mut presentes = BTreeSet::new();
    {
        let mut requete = transaction.prepare_cached("SELECT id FROM images")?;
        for id in requete.query_map([], |l| l.get::<_, String>(0))? {
            presentes.insert(id?);
        }
    }
    let mut image =
        transaction.prepare_cached("INSERT INTO images (id, octets) VALUES (?1, ?2)")?;
    let mut photo = transaction.prepare_cached(
        "INSERT INTO photos (fiche_id, rang, image_id, provenance, date, retenue)
         VALUES (?1, ?2, ?3, ?4, ?5, ?6)",
    )?;
    let jetes = referentiel
        .corbeille
        .iter()
        .filter_map(|(id, jetee)| Some((id, jetee.album.as_ref()?)));
    for (fiche, album) in referentiel.albums.iter().chain(jetes) {
        let retenue = album.retenue().map(|p| p.id);
        for (rang, p) in album.candidates().iter().enumerate() {
            let id = p.id.to_string();
            if !presentes.contains(&id) {
                image.execute(params![id, &*p.octets])?;
            }
            photo.execute(params![
                fiche.to_string(),
                rang_sql(rang),
                id,
                p.provenance,
                p.date.millis(),
                retenue == Some(p.id)
            ])?;
        }
    }
    transaction.execute(
        "DELETE FROM images WHERE id NOT IN (SELECT image_id FROM photos)",
        [],
    )?;
    Ok(())
}

fn ecrire_cles(transaction: &Transaction<'_>, referentiel: &Referentiel) -> Resultat<()> {
    let mut requete = transaction.prepare_cached(
        "INSERT INTO cles_publiques
             (fiche_id, rang, empreinte, octets, provenance, date, verifiee)
         VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7)",
    )?;
    let jetees = referentiel
        .corbeille
        .iter()
        .filter_map(|(id, jetee)| Some((id, jetee.cles.as_ref()?)));
    for (fiche, cles) in referentiel.cles.iter().chain(jetees) {
        for (rang, cle) in cles.iter().enumerate() {
            requete.execute(params![
                fiche.to_string(),
                rang_sql(rang),
                cle.empreinte,
                &*cle.octets,
                cle.provenance,
                cle.date.millis(),
                cle.verifiee
            ])?;
        }
    }
    Ok(())
}

fn ecrire_relations_perdues(
    transaction: &Transaction<'_>,
    referentiel: &Referentiel,
) -> Resultat<()> {
    let mut perdue = transaction.prepare_cached(
        "INSERT INTO relations_perdues (fiche_id, rang, porteuse, texte, types, origine, date)
         VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7)",
    )?;
    // Deux porteuses réunies peuvent donner deux fois le même rattachement.
    let mut reliure = transaction.prepare_cached(
        "INSERT OR IGNORE INTO reliures_perdues (fiche_id, porteuse, source_id, rendu, texte)
         VALUES (?1, ?2, ?3, ?4, ?5)",
    )?;
    for (id, jetee) in &referentiel.corbeille {
        for r in &jetee.reliures {
            reliure.execute(params![
                id.to_string(),
                r.porteuse.to_string(),
                r.source.to_string(),
                r.rendu,
                r.texte
            ])?;
        }
        for (rang, (porteuse, v)) in jetee.entrantes.iter().enumerate() {
            let origine = match v.provenance.origine {
                Origine::Referentiel => None,
                Origine::Source(source) => Some(source.to_string()),
            };
            perdue.execute(params![
                id.to_string(),
                rang_sql(rang),
                porteuse.to_string(),
                v.texte,
                types_en_texte(&v.types),
                origine,
                v.provenance.date.millis(),
            ])?;
        }
    }
    Ok(())
}

fn ecrire_canaux(transaction: &Transaction<'_>, referentiel: &Referentiel) -> Resultat<()> {
    let mut canal = transaction.prepare_cached(
        "INSERT INTO canaux (fiche_id, rang, type, identifiant) VALUES (?1, ?2, ?3, ?4)",
    )?;
    let mut note = transaction
        .prepare_cached("INSERT INTO notes_canaux (fiche_id, canal, note) VALUES (?1, ?2, ?3)")?;
    let mut classement = transaction.prepare_cached(
        "INSERT INTO classements (fiche_id, contexte, rang, canal) VALUES (?1, ?2, ?3, ?4)",
    )?;
    let jetes = referentiel
        .corbeille
        .iter()
        .filter_map(|(id, jetee)| Some((id, jetee.canaux.as_ref()?)));
    for (fiche, propres) in referentiel.canaux.iter().chain(jetes) {
        let id = fiche.to_string();
        for (rang, c) in propres.declares.iter().enumerate() {
            canal.execute(params![
                id,
                rang_sql(rang),
                c.type_canal.code(),
                c.identifiant
            ])?;
        }
        for (cle, texte) in &propres.notes {
            note.execute(params![id, cle, texte])?;
        }
        for (contexte, cles) in [("pro", &propres.pro), ("perso", &propres.perso)] {
            for (rang, cle) in cles.iter().enumerate() {
                classement.execute(params![id, contexte, rang_sql(rang), cle])?;
            }
        }
    }
    Ok(())
}

fn ecrire_decisions(transaction: &Transaction<'_>, referentiel: &Referentiel) -> Resultat<()> {
    let mut decision = transaction.prepare_cached(
        "INSERT INTO decisions
            (id, rang, nature, champ, autre_fiche, fiche_id, source_id, creee_le, statut, resolution)
         VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?9, ?10)",
    )?;
    let mut texte = transaction.prepare_cached(
        "INSERT INTO decision_textes (decision_id, role, rang, texte) VALUES (?1, ?2, ?3, ?4)",
    )?;
    for (rang, d) in referentiel.decisions().iter().enumerate() {
        let id = d.id.to_string();
        let (nature, champ, autre) = match d.nature {
            Nature::Divergence { champ } => ("divergence", Some(champ.propriete_vcard()), None),
            Nature::Suppression => ("suppression", None, None),
            Nature::DoublonProbable { autre } => ("doublon", None, Some(autre.to_string())),
            Nature::NouvellePhoto => ("photo", None, None),
        };
        decision.execute(params![
            id,
            rang_sql(rang),
            nature,
            champ,
            autre,
            d.fiche.to_string(),
            d.source.to_string(),
            d.creee_le.millis(),
            code_statut(d.statut),
            d.resolution.as_ref().map(code_resolution),
        ])?;
        let saisie = match &d.resolution {
            Some(Resolution::Divergence(Action::Saisir(textes))) => textes.as_slice(),
            _ => &[],
        };
        let roles = [
            ("referentiel", d.versions.referentiel.as_slice()),
            ("source", d.versions.source.as_slice()),
            ("base", d.versions.base.as_slice()),
            ("saisie", saisie),
        ];
        for (role, textes) in roles {
            for (rang, t) in textes.iter().enumerate() {
                texte.execute(params![id, role, rang_sql(rang), t])?;
            }
        }
    }
    Ok(())
}

fn ecrire_copies(transaction: &Transaction<'_>, referentiel: &Referentiel) -> Resultat<()> {
    let mut a_supprimer =
        transaction.prepare_cached("INSERT INTO a_supprimer (source_id, uid) VALUES (?1, ?2)")?;
    for (source, uid) in &referentiel.a_supprimer {
        a_supprimer.execute(params![source.to_string(), uid])?;
    }
    let mut ignoree =
        transaction.prepare_cached("INSERT INTO ignorees (source_id, uid) VALUES (?1, ?2)")?;
    for (source, uid) in &referentiel.ignorees {
        ignoree.execute(params![source.to_string(), uid])?;
    }
    Ok(())
}

// ---------------------------------------------------------------- lecture

fn lire_sources(connexion: &Connection, referentiel: &mut Referentiel) -> Resultat<()> {
    let mut requete = connexion.prepare(
        "SELECT id, nom, version, direction, autorite, suppressions, conflits, partage
         FROM sources",
    )?;
    let lignes = requete.query_map([], |l| {
        Ok((
            l.get::<_, String>(0)?,
            l.get::<_, String>(1)?,
            l.get::<_, String>(2)?,
            l.get::<_, String>(3)?,
            l.get::<_, String>(4)?,
            l.get::<_, String>(5)?,
            l.get::<_, String>(6)?,
            l.get::<_, String>(7)?,
        ))
    })?;
    for ligne in lignes {
        let (id, nom, version, direction, autorite, suppressions, conflits, partage) = ligne?;
        let source = Source {
            id: identifiant(&id, "sources.id")?,
            nom,
            version: Version::depuis_texte(&version)
                .ok_or_else(|| illisible("sources.version", &version))?,
            reglages: Reglages {
                direction: decoder(&direction, "sources.direction", direction_de)?,
                autorite: decoder(&autorite, "sources.autorite", autorite_de)?,
                suppressions: decoder(&suppressions, "sources.suppressions", suppressions_de)?,
                conflits: decoder(&conflits, "sources.conflits", conflits_de)?,
            },
            partage: decoder(&partage, "sources.partage", partage_de)?,
        };
        referentiel.sources.restaurer(source);
    }
    let mut requete = connexion.prepare("SELECT champ, source_id FROM autorite_par_champ")?;
    let lignes = requete.query_map([], |l| Ok((l.get::<_, String>(0)?, l.get::<_, String>(1)?)))?;
    for ligne in lignes {
        let (champ, source) = ligne?;
        referentiel.sources.restaurer_designation(
            champ_de(&champ, "autorite_par_champ.champ")?,
            identifiant(&source, "autorite_par_champ.source_id")?,
        );
    }
    Ok(())
}

fn lire_fiches(connexion: &Connection, referentiel: &mut Referentiel) -> Resultat<()> {
    let mut valeurs: BTreeMap<FicheId, BTreeMap<Champ, Vec<Valeur>>> = BTreeMap::new();
    let mut requete = connexion.prepare("SELECT id FROM fiches")?;
    for id in requete.query_map([], |l| l.get::<_, String>(0))? {
        valeurs.insert(identifiant(&id?, "fiches.id")?, BTreeMap::new());
    }

    let mut requete = connexion.prepare(
        "SELECT fiche_id, champ, texte, types, origine, date FROM valeurs ORDER BY fiche_id, champ, rang",
    )?;
    let lignes = requete.query_map([], |l| {
        Ok((
            l.get::<_, String>(0)?,
            l.get::<_, String>(1)?,
            l.get::<_, String>(2)?,
            l.get::<_, String>(3)?,
            l.get::<_, Option<String>>(4)?,
            l.get::<_, i64>(5)?,
        ))
    })?;
    for ligne in lignes {
        let (fiche, champ, texte, types, origine, date) = ligne?;
        let origine = match origine {
            None => Origine::Referentiel,
            Some(source) => Origine::Source(identifiant(&source, "valeurs.origine")?),
        };
        let provenance = Provenance {
            origine,
            date: Horodatage::depuis_millis(date),
        };
        let valeur = Valeur::new(texte, provenance).avec_types(types_depuis_texte(&types));
        valeurs
            .entry(identifiant(&fiche, "valeurs.fiche_id")?)
            .or_default()
            .entry(champ_de(&champ, "valeurs.champ")?)
            .or_default()
            .push(valeur);
    }

    let mut bases: BTreeMap<(FicheId, SourceId), BTreeMap<Champ, Vec<String>>> = BTreeMap::new();
    let mut requete = connexion.prepare(
        "SELECT fiche_id, source_id, champ, texte FROM bases ORDER BY fiche_id, source_id, champ, rang",
    )?;
    let lignes = requete.query_map([], |l| {
        Ok((
            l.get::<_, String>(0)?,
            l.get::<_, String>(1)?,
            l.get::<_, String>(2)?,
            l.get::<_, String>(3)?,
        ))
    })?;
    for ligne in lignes {
        let (fiche, source, champ, texte) = ligne?;
        bases
            .entry((
                identifiant(&fiche, "bases.fiche_id")?,
                identifiant(&source, "bases.source_id")?,
            ))
            .or_default()
            .entry(champ_de(&champ, "bases.champ")?)
            .or_default()
            .push(texte);
    }

    let mut memoires: BTreeMap<(FicheId, SourceId), BTreeMap<String, String>> = BTreeMap::new();
    let mut requete =
        connexion.prepare("SELECT fiche_id, source_id, rendu, texte FROM memoires")?;
    let lignes = requete.query_map([], |l| {
        Ok((
            l.get::<_, String>(0)?,
            l.get::<_, String>(1)?,
            l.get::<_, String>(2)?,
            l.get::<_, String>(3)?,
        ))
    })?;
    for ligne in lignes {
        let (fiche, source, rendu, texte) = ligne?;
        memoires
            .entry((
                identifiant(&fiche, "memoires.fiche_id")?,
                identifiant(&source, "memoires.source_id")?,
            ))
            .or_default()
            .insert(rendu, texte);
    }

    let mut liens: BTreeMap<FicheId, Vec<Lien>> = BTreeMap::new();
    let mut requete = connexion.prepare(
        "SELECT fiche_id, source_id, uid, etag, carte, a_restaurer, photo, partage, cles
         FROM liens",
    )?;
    let lignes = requete.query_map([], |l| {
        Ok((
            l.get::<_, String>(0)?,
            l.get::<_, String>(1)?,
            l.get::<_, String>(2)?,
            l.get::<_, Option<String>>(3)?,
            l.get::<_, Option<String>>(4)?,
            l.get::<_, bool>(5)?,
            l.get::<_, Option<String>>(6)?,
            l.get::<_, Option<String>>(7)?,
            l.get::<_, String>(8)?,
        ))
    })?;
    for ligne in lignes {
        let (fiche, source, uid, etag, carte, a_restaurer, photo, partage, cles) = ligne?;
        let (fiche, source) = (
            identifiant(&fiche, "liens.fiche_id")?,
            identifiant(&source, "liens.source_id")?,
        );
        let mut lien = Lien::new(source, uid);
        lien.etag = etag;
        lien.carte = carte;
        lien.a_restaurer = a_restaurer;
        lien.partage = partage
            .map(|p| decoder(&p, "liens.partage", partage_de))
            .transpose()?;
        lien.photo = photo.map(|p| identifiant(&p, "liens.photo")).transpose()?;
        lien.cles = cles
            .split(',')
            .filter(|c| !c.is_empty())
            .map(str::to_owned)
            .collect();
        lien.base = bases.remove(&(fiche, source)).unwrap_or_default();
        lien.memoire = memoires.remove(&(fiche, source)).unwrap_or_default();
        liens.entry(fiche).or_default().push(lien);
    }

    for (id, champs) in valeurs {
        let fiche = Fiche::restaurer(id, champs, liens.remove(&id).unwrap_or_default());
        referentiel.ajouter(fiche);
    }

    let moi: Option<String> = connexion
        .query_row("SELECT fiche_id FROM moi", [], |l| l.get(0))
        .optional()?;
    if let Some(moi) = moi {
        let moi = identifiant(&moi, "moi.fiche_id")?;
        referentiel
            .designer_moi(Some(moi))
            .map_err(|_| illisible("moi.fiche_id", &moi.to_string()))?;
    }
    let mut requete = connexion.prepare("SELECT type, inverse FROM inverses")?;
    let lignes = requete.query_map([], |l| Ok((l.get::<_, String>(0)?, l.get::<_, String>(1)?)))?;
    for ligne in lignes {
        let (a, b) = ligne?;
        referentiel
            .inverses_mut()
            .declarer(
                &TypeRelation::depuis_texte(&a),
                &TypeRelation::depuis_texte(&b),
            )
            .map_err(|_| illisible("inverses.type", &a))?;
    }
    let mut requete = connexion.prepare("SELECT chemin FROM groupes")?;
    for chemin in requete.query_map([], |l| l.get::<_, String>(0))? {
        referentiel.groupes.insert(chemin?);
    }
    let mut requete = connexion.prepare("SELECT service, chemin, fiche_id FROM groupes_recus")?;
    let rangements = requete.query_map([], |l| {
        Ok((
            l.get::<_, String>(0)?,
            l.get::<_, String>(1)?,
            l.get::<_, String>(2)?,
        ))
    })?;
    for rangement in rangements {
        let (service, chemin, fiche) = rangement?;
        let fiche = identifiant(&fiche, "groupes_recus.fiche_id")?;
        let recus = referentiel.groupes_recus.entry(service).or_default();
        recus.insert((chemin, fiche));
    }
    lire_suivis(connexion, referentiel)?;
    lire_canaux(connexion, referentiel)
}

fn lire_photos(connexion: &Connection, referentiel: &mut Referentiel) -> Resultat<()> {
    let mut requete = connexion.prepare(
        "SELECT fiche_id, image_id, octets, provenance, date, retenue
         FROM photos JOIN images ON images.id = image_id ORDER BY fiche_id, rang",
    )?;
    let lignes = requete.query_map([], |l| {
        Ok((
            l.get::<_, String>(0)?,
            l.get::<_, String>(1)?,
            l.get::<_, Vec<u8>>(2)?,
            l.get::<_, String>(3)?,
            l.get::<_, i64>(4)?,
            l.get::<_, bool>(5)?,
        ))
    })?;
    for ligne in lignes {
        let (fiche, id, octets, provenance, date, retenue) = ligne?;
        let photo = Photo {
            id: identifiant(&id, "photos.image_id")?,
            octets: octets.into(),
            provenance,
            date: Horodatage::depuis_millis(date),
        };
        referentiel
            .albums
            .entry(identifiant(&fiche, "photos.fiche_id")?)
            .or_default()
            .ranger(photo, retenue);
    }
    Ok(())
}

fn lire_cles(connexion: &Connection, referentiel: &mut Referentiel) -> Resultat<()> {
    let mut requete = connexion.prepare(
        "SELECT fiche_id, empreinte, octets, provenance, date, verifiee
         FROM cles_publiques ORDER BY fiche_id, rang",
    )?;
    let lignes = requete.query_map([], |l| {
        let cle = ClePublique {
            empreinte: l.get(1)?,
            octets: l.get::<_, Vec<u8>>(2)?.into(),
            provenance: l.get(3)?,
            date: Horodatage::depuis_millis(l.get(4)?),
            verifiee: l.get(5)?,
        };
        Ok((l.get::<_, String>(0)?, cle))
    })?;
    for ligne in lignes {
        let (fiche, cle) = ligne?;
        let fiche = identifiant(&fiche, "cles_publiques.fiche_id")?;
        referentiel.cles.entry(fiche).or_default().push(cle);
    }
    Ok(())
}

fn lire_notes(connexion: &Connection, referentiel: &mut Referentiel) -> Resultat<()> {
    let mut requete = connexion
        .prepare("SELECT fiche_id, jour, texte FROM notes_datees ORDER BY fiche_id, rang")?;
    let mut lignes = requete.query([])?;
    while let Some(l) = lignes.next()? {
        let fiche = identifiant(&l.get::<_, String>(0)?, "notes_datees.fiche_id")?;
        let note = NoteDatee {
            jour: l.get(1)?,
            texte: l.get(2)?,
        };
        referentiel.notes.entry(fiche).or_default().push(note);
    }
    Ok(())
}

fn lire_suivis(connexion: &Connection, referentiel: &mut Referentiel) -> Resultat<()> {
    let mut requete = connexion.prepare(
        "SELECT fiche_id, favori, rappel, rythme, dernier_echange, reporte_au, archivee, decedee
         FROM suivis",
    )?;
    let lignes = requete.query_map([], |l| {
        Ok((
            l.get::<_, String>(0)?,
            l.get::<_, bool>(1)?,
            l.get::<_, String>(2)?,
            Cadence {
                rythme: l.get(3)?,
                dernier: l.get(4)?,
                reporte_au: l.get(5)?,
            },
            l.get::<_, bool>(6)?,
            l.get::<_, bool>(7)?,
        ))
    })?;
    for ligne in lignes {
        let (fiche, favori, rappel, cadence, archivee, decedee) = ligne?;
        // La base n'admet que les trois codes.
        let rappel = Rappel::depuis_code(&rappel).unwrap_or_default();
        referentiel.suivis.insert(
            identifiant(&fiche, "suivis.fiche_id")?,
            Suivi {
                favori,
                rappel,
                cadence,
                archivee,
                decedee,
            },
        );
    }
    Ok(())
}

fn lire_canaux(connexion: &Connection, referentiel: &mut Referentiel) -> Resultat<()> {
    let mut requete = connexion
        .prepare("SELECT fiche_id, type, identifiant FROM canaux ORDER BY fiche_id, rang")?;
    let lignes = requete.query_map([], |l| {
        Ok((
            l.get::<_, String>(0)?,
            l.get::<_, String>(1)?,
            l.get::<_, String>(2)?,
        ))
    })?;
    for ligne in lignes {
        let (fiche, type_canal, designation) = ligne?;
        referentiel
            .canaux
            .entry(identifiant::<FicheId>(&fiche, "canaux.fiche_id")?)
            .or_default()
            .declares
            .push(Canal {
                type_canal: TypeCanal::depuis_texte(&type_canal),
                identifiant: designation,
            });
    }
    let mut requete = connexion.prepare("SELECT fiche_id, canal, note FROM notes_canaux")?;
    let lignes = requete.query_map([], |l| {
        Ok((
            l.get::<_, String>(0)?,
            l.get::<_, String>(1)?,
            l.get::<_, String>(2)?,
        ))
    })?;
    for ligne in lignes {
        let (fiche, canal, note) = ligne?;
        referentiel
            .canaux
            .entry(identifiant::<FicheId>(&fiche, "notes_canaux.fiche_id")?)
            .or_default()
            .notes
            .insert(canal, note);
    }
    let mut requete = connexion.prepare(
        "SELECT fiche_id, contexte, canal FROM classements ORDER BY fiche_id, contexte, rang",
    )?;
    let lignes = requete.query_map([], |l| {
        Ok((
            l.get::<_, String>(0)?,
            l.get::<_, String>(1)?,
            l.get::<_, String>(2)?,
        ))
    })?;
    for ligne in lignes {
        let (fiche, contexte, canal) = ligne?;
        let propres = referentiel
            .canaux
            .entry(identifiant::<FicheId>(&fiche, "classements.fiche_id")?)
            .or_default();
        match contexte.as_str() {
            "pro" => propres.pro.push(canal),
            "perso" => propres.perso.push(canal),
            autre => return Err(illisible("classements.contexte", autre)),
        }
    }
    Ok(())
}

fn lire_decisions(connexion: &Connection, referentiel: &mut Referentiel) -> Resultat<()> {
    let mut textes: BTreeMap<(String, String), Vec<String>> = BTreeMap::new();
    let mut requete = connexion.prepare(
        "SELECT decision_id, role, texte FROM decision_textes ORDER BY decision_id, role, rang",
    )?;
    let lignes = requete.query_map([], |l| {
        Ok((
            l.get::<_, String>(0)?,
            l.get::<_, String>(1)?,
            l.get::<_, String>(2)?,
        ))
    })?;
    for ligne in lignes {
        let (id, role, texte) = ligne?;
        textes.entry((id, role)).or_default().push(texte);
    }
    let mut prendre = |id: &str, role: &str| {
        textes
            .remove(&(id.to_owned(), role.to_owned()))
            .unwrap_or_default()
    };

    let mut requete = connexion.prepare(
        "SELECT id, nature, champ, autre_fiche, fiche_id, source_id, creee_le, statut, resolution
         FROM decisions ORDER BY rang",
    )?;
    let lignes = requete.query_map([], |l| {
        Ok((
            l.get::<_, String>(0)?,
            l.get::<_, String>(1)?,
            l.get::<_, Option<String>>(2)?,
            l.get::<_, Option<String>>(3)?,
            l.get::<_, String>(4)?,
            l.get::<_, String>(5)?,
            l.get::<_, i64>(6)?,
            l.get::<_, String>(7)?,
            l.get::<_, Option<String>>(8)?,
        ))
    })?;
    for ligne in lignes {
        let (id, nature, champ, autre, fiche, source, creee_le, statut, resolution) = ligne?;
        let nature = match (nature.as_str(), champ, autre) {
            ("divergence", Some(champ), _) => Nature::Divergence {
                champ: champ_de(&champ, "decisions.champ")?,
            },
            ("suppression", _, _) => Nature::Suppression,
            ("doublon", _, Some(autre)) => Nature::DoublonProbable {
                autre: identifiant(&autre, "decisions.autre_fiche")?,
            },
            ("photo", _, _) => Nature::NouvellePhoto,
            _ => return Err(illisible("decisions.nature", &nature)),
        };
        let resolution = resolution
            .map(|code| resolution_de(&code, prendre(&id, "saisie")))
            .transpose()?;
        referentiel.decisions.push(Decision {
            id: identifiant::<DecisionId>(&id, "decisions.id")?,
            nature,
            fiche: identifiant(&fiche, "decisions.fiche_id")?,
            source: identifiant(&source, "decisions.source_id")?,
            versions: Versions {
                referentiel: prendre(&id, "referentiel"),
                source: prendre(&id, "source"),
                base: prendre(&id, "base"),
            },
            creee_le: Horodatage::depuis_millis(creee_le),
            statut: decoder(&statut, "decisions.statut", statut_de)?,
            resolution,
        });
    }
    Ok(())
}

/// Met à part les fiches supprimées, lues d'abord avec les autres.
fn lire_corbeille(connexion: &Connection, referentiel: &mut Referentiel) -> Resultat<()> {
    let mut requete = connexion
        .prepare("SELECT id, supprimee_le, etait_moi FROM fiches WHERE supprimee_le IS NOT NULL")?;
    let lignes = requete.query_map([], |l| {
        Ok((
            l.get::<_, String>(0)?,
            l.get::<_, i64>(1)?,
            l.get::<_, bool>(2)?,
        ))
    })?;
    for ligne in lignes {
        let (id, le, moi) = ligne?;
        let id: FicheId = identifiant(&id, "fiches.id")?;
        if let Some(fiche) = referentiel.fiches.remove(&id) {
            let jetee = FicheSupprimee {
                fiche,
                canaux: referentiel.canaux.remove(&id),
                suivi: referentiel.suivis.remove(&id),
                album: referentiel.albums.remove(&id),
                cles: referentiel.cles.remove(&id),
                notes: referentiel.notes.remove(&id),
                moi,
                entrantes: Vec::new(),
                reliures: Vec::new(),
                le: Horodatage::depuis_millis(le),
            };
            referentiel.corbeille.insert(id, jetee);
        }
    }
    let mut requete = connexion.prepare(
        "SELECT fiche_id, porteuse, texte, types, origine, date
         FROM relations_perdues ORDER BY fiche_id, rang",
    )?;
    let lignes = requete.query_map([], |l| {
        Ok((
            l.get::<_, String>(0)?,
            l.get::<_, String>(1)?,
            l.get::<_, String>(2)?,
            l.get::<_, String>(3)?,
            l.get::<_, Option<String>>(4)?,
            l.get::<_, i64>(5)?,
        ))
    })?;
    for ligne in lignes {
        let (fiche, porteuse, texte, types, origine, date) = ligne?;
        let origine = match origine {
            None => Origine::Referentiel,
            Some(source) => Origine::Source(identifiant(&source, "relations_perdues.origine")?),
        };
        let provenance = Provenance {
            origine,
            date: Horodatage::depuis_millis(date),
        };
        let valeur = Valeur::new(texte, provenance).avec_types(types_depuis_texte(&types));
        let fiche: FicheId = identifiant(&fiche, "relations_perdues.fiche_id")?;
        if let Some(jetee) = referentiel.corbeille.get_mut(&fiche) {
            jetee.entrantes.push((
                identifiant(&porteuse, "relations_perdues.porteuse")?,
                valeur,
            ));
        }
    }
    let mut requete = connexion.prepare(
        "SELECT fiche_id, porteuse, source_id, rendu, texte FROM reliures_perdues
         ORDER BY fiche_id, porteuse, source_id, rendu",
    )?;
    let lignes = requete.query_map([], |l| {
        Ok((
            l.get::<_, String>(0)?,
            l.get::<_, String>(1)?,
            l.get::<_, String>(2)?,
            l.get::<_, String>(3)?,
            l.get::<_, String>(4)?,
        ))
    })?;
    for ligne in lignes {
        let (fiche, porteuse, source, rendu, texte) = ligne?;
        let fiche: FicheId = identifiant(&fiche, "reliures_perdues.fiche_id")?;
        if let Some(jetee) = referentiel.corbeille.get_mut(&fiche) {
            jetee.reliures.push(Reliure {
                porteuse: identifiant(&porteuse, "reliures_perdues.porteuse")?,
                source: identifiant(&source, "reliures_perdues.source_id")?,
                rendu,
                texte,
            });
        }
    }
    Ok(())
}

fn lire_copies(connexion: &Connection, referentiel: &mut Referentiel) -> Resultat<()> {
    for (table, ensemble) in [
        ("a_supprimer", &mut referentiel.a_supprimer),
        ("ignorees", &mut referentiel.ignorees),
    ] {
        let mut requete = connexion.prepare(&format!("SELECT source_id, uid FROM {table}"))?;
        let lignes =
            requete.query_map([], |l| Ok((l.get::<_, String>(0)?, l.get::<_, String>(1)?)))?;
        for ligne in lignes {
            let (source, uid) = ligne?;
            ensemble.insert((identifiant(&source, "copies.source_id")?, uid));
        }
    }
    Ok(())
}

// ---------------------------------------------------------------- codes

/// Rang d'une valeur dans sa liste, en entier SQLite.
fn rang_sql(rang: usize) -> i64 {
    i64::try_from(rang).unwrap_or(i64::MAX)
}

fn illisible(colonne: &'static str, valeur: &str) -> ErreurStockage {
    ErreurStockage::ValeurIllisible {
        colonne,
        valeur: valeur.to_owned(),
    }
}

fn identifiant<T: std::str::FromStr>(texte: &str, colonne: &'static str) -> Resultat<T> {
    texte.parse().map_err(|_| illisible(colonne, texte))
}

fn decoder<T>(texte: &str, colonne: &'static str, lire: fn(&str) -> Option<T>) -> Resultat<T> {
    lire(texte).ok_or_else(|| illisible(colonne, texte))
}

fn champ_de(texte: &str, colonne: &'static str) -> Resultat<Champ> {
    Champ::depuis_propriete_vcard(texte).ok_or_else(|| illisible(colonne, texte))
}

const fn code_direction(d: Direction) -> &'static str {
    match d {
        Direction::Bidirectionnelle => "bidirectionnelle",
        Direction::LectureSeule => "lecture_seule",
        Direction::EcritureSeule => "ecriture_seule",
    }
}

fn direction_de(t: &str) -> Option<Direction> {
    [
        Direction::Bidirectionnelle,
        Direction::LectureSeule,
        Direction::EcritureSeule,
    ]
    .into_iter()
    .find(|d| code_direction(*d) == t)
}

const fn code_autorite(a: Autorite) -> &'static str {
    match a {
        Autorite::Referentiel => "referentiel",
        Autorite::CetteSource => "cette_source",
    }
}

fn autorite_de(t: &str) -> Option<Autorite> {
    [Autorite::Referentiel, Autorite::CetteSource]
        .into_iter()
        .find(|a| code_autorite(*a) == t)
}

const fn code_suppressions(s: Suppressions) -> &'static str {
    match s {
        Suppressions::Demander => "demander",
        Suppressions::Propager => "propager",
        Suppressions::Ignorer => "ignorer",
    }
}

fn suppressions_de(t: &str) -> Option<Suppressions> {
    [
        Suppressions::Demander,
        Suppressions::Propager,
        Suppressions::Ignorer,
    ]
    .into_iter()
    .find(|s| code_suppressions(*s) == t)
}

const fn code_conflits(c: Conflits) -> &'static str {
    match c {
        Conflits::Demander => "demander",
        Conflits::AutoriteGagne => "autorite_gagne",
    }
}

fn conflits_de(t: &str) -> Option<Conflits> {
    [Conflits::Demander, Conflits::AutoriteGagne]
        .into_iter()
        .find(|c| code_conflits(*c) == t)
}

fn code_partage(partage: &Partage) -> String {
    match partage {
        Partage::Tout => "*".to_owned(),
        Partage::Champs(champs) => champs
            .iter()
            .map(|c| c.propriete_vcard())
            .collect::<Vec<_>>()
            .join(","),
    }
}

fn partage_de(texte: &str) -> Option<Partage> {
    if texte == "*" {
        return Some(Partage::Tout);
    }
    texte
        .split(',')
        .filter(|nom| !nom.is_empty())
        .map(Champ::depuis_propriete_vcard)
        .collect::<Option<_>>()
        .map(Partage::Champs)
}

const fn code_statut(s: Statut) -> &'static str {
    match s {
        Statut::EnAttente => "en_attente",
        Statut::Reportee => "reportee",
        Statut::Resolue => "resolue",
    }
}

fn statut_de(t: &str) -> Option<Statut> {
    [Statut::EnAttente, Statut::Reportee, Statut::Resolue]
        .into_iter()
        .find(|s| code_statut(*s) == t)
}

fn code_resolution(r: &Resolution) -> &'static str {
    match r {
        Resolution::Divergence(Action::GarderReferentiel) => "garder_referentiel",
        Resolution::Divergence(Action::GarderSource) => "garder_source",
        Resolution::Divergence(Action::GarderLesDeux) => "garder_les_deux",
        Resolution::Divergence(Action::Saisir(_)) => "saisir",
        Resolution::Suppression(IssueSuppression::Propager) => "propager",
        Resolution::Suppression(IssueSuppression::Restaurer) => "restaurer",
        Resolution::Suppression(IssueSuppression::Detacher) => "detacher",
        Resolution::Doublon(IssueDoublon::Fusionner) => "fusionner",
        Resolution::Doublon(IssueDoublon::Distinguer) => "distinguer",
    }
}

fn resolution_de(code: &str, saisie: Vec<String>) -> Resultat<Resolution> {
    Ok(match code {
        "garder_referentiel" => Resolution::Divergence(Action::GarderReferentiel),
        "garder_source" => Resolution::Divergence(Action::GarderSource),
        "garder_les_deux" => Resolution::Divergence(Action::GarderLesDeux),
        "saisir" => Resolution::Divergence(Action::Saisir(saisie)),
        "propager" => Resolution::Suppression(IssueSuppression::Propager),
        "restaurer" => Resolution::Suppression(IssueSuppression::Restaurer),
        "detacher" => Resolution::Suppression(IssueSuppression::Detacher),
        "fusionner" => Resolution::Doublon(IssueDoublon::Fusionner),
        "distinguer" => Resolution::Doublon(IssueDoublon::Distinguer),
        _ => return Err(illisible("decisions.resolution", code)),
    })
}

/// Types d'une valeur en un texte ; la virgule qui les sépare s'échappe dans
/// un libellé personnalisé.
fn types_en_texte(types: &[String]) -> String {
    let echappes: Vec<String> = types
        .iter()
        .map(|t| t.replace('%', "%25").replace(',', "%2C"))
        .collect();
    echappes.join(",")
}

/// Types relus de leur texte.
fn types_depuis_texte(texte: &str) -> impl Iterator<Item = String> {
    texte
        .split(',')
        .filter(|t| !t.is_empty())
        .map(|t| t.replace("%2C", ",").replace("%25", "%"))
}

#[cfg(test)]
mod tests;
