//! Modifications récentes : à chaque enregistrement, les valeurs qu'un champ
//! avait et celles qu'il prend, gardées trente jours (D-2027-02-15).
//!
//! La comparaison se fait dans la transaction d'enregistrement : quoi qui ait
//! changé la fiche — une saisie, une source, une fusion —, rien n'y échappe.
//! Relations et groupes n'y sont pas : ils se défont sur leur propre écran.

use std::collections::BTreeMap;

use rusqlite::{Connection, Transaction, params};

use super::{Resultat, champ_de, identifiant, rang_sql, types_depuis_texte, types_en_texte};
use crate::champ::Champ;
use crate::corbeille::DUREE;
use crate::fiche::Fiche;
use crate::identifiants::FicheId;
use crate::referentiel::Referentiel;
use crate::temps::Horodatage;

/// Version 15 : modifications récentes. `fiche_id` ne renvoie pas à la table
/// des fiches, vidée et réécrite à chaque enregistrement.
pub(super) const SCHEMA_15: &str = "
CREATE TABLE modifications (
    id       INTEGER PRIMARY KEY AUTOINCREMENT,
    fiche_id TEXT    NOT NULL,
    le       INTEGER NOT NULL
) STRICT;
CREATE TABLE modifications_valeurs (
    modification_id INTEGER NOT NULL REFERENCES modifications (id) ON DELETE CASCADE,
    champ           TEXT    NOT NULL,
    apres           INTEGER NOT NULL CHECK (apres IN (0, 1)),
    rang            INTEGER NOT NULL,
    texte           TEXT    NOT NULL,
    types           TEXT    NOT NULL,
    PRIMARY KEY (modification_id, champ, apres, rang)
) STRICT;
";

/// Valeur d'un champ à un moment donné : son texte et ses types.
#[derive(Debug, Clone, PartialEq, Eq, PartialOrd, Ord)]
pub struct ValeurPassee {
    /// Texte.
    pub texte: String,
    /// Types (`home`, `work`, `cell`…).
    pub types: Vec<String>,
}

/// Changement d'un champ : une liste vide dit que le champ était, ou est
/// devenu, vide.
#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct Changement {
    /// Valeurs d'avant.
    pub avant: Vec<ValeurPassee>,
    /// Valeurs d'après.
    pub apres: Vec<ValeurPassee>,
}

/// Ce qu'un enregistrement a changé dans une fiche.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Modification {
    /// Numéro, croissant.
    pub numero: i64,
    /// Fiche modifiée.
    pub fiche: FicheId,
    /// Date de l'enregistrement.
    pub le: Horodatage,
    /// Champs changés.
    pub champs: BTreeMap<Champ, Changement>,
}

type Valeurs = BTreeMap<Champ, Vec<ValeurPassee>>;

const fn suivi(champ: Champ) -> bool {
    !matches!(champ, Champ::Relation | Champ::Groupes)
}

/// Valeurs suivies que porte la base, par fiche. À lire avant de la vider.
pub(super) fn valeurs_enregistrees(connexion: &Connection) -> Resultat<BTreeMap<FicheId, Valeurs>> {
    let mut fiches: BTreeMap<FicheId, Valeurs> = BTreeMap::new();
    let mut requete = connexion.prepare_cached(
        "SELECT fiche_id, champ, texte, types FROM valeurs ORDER BY fiche_id, champ, rang",
    )?;
    let mut lignes = requete.query([])?;
    while let Some(l) = lignes.next()? {
        let champ = champ_de(&l.get::<_, String>(1)?, "valeurs.champ")?;
        if !suivi(champ) {
            continue;
        }
        fiches
            .entry(identifiant(&l.get::<_, String>(0)?, "valeurs.fiche_id")?)
            .or_default()
            .entry(champ)
            .or_default()
            .push(ValeurPassee {
                texte: l.get(2)?,
                types: types_depuis_texte(&l.get::<_, String>(3)?).collect(),
            });
    }
    Ok(fiches)
}

fn valeurs_de(fiche: &Fiche) -> Valeurs {
    fiche
        .champs()
        .filter(|(champ, _)| suivi(*champ))
        .map(|(champ, valeurs)| {
            let valeurs = valeurs.iter().map(|v| ValeurPassee {
                texte: v.texte.clone(),
                types: v.types.clone(),
            });
            (champ, valeurs.collect())
        })
        .collect()
}

/// Vrai si seules les places diffèrent.
fn memes_valeurs(a: &[ValeurPassee], b: &[ValeurPassee]) -> bool {
    let trier = |v: &[ValeurPassee]| {
        let mut v = v.to_vec();
        v.sort();
        v
    };
    a == b || (a.len() == b.len() && trier(a) == trier(b))
}

fn changements(mut avant: Valeurs, apres: Valeurs) -> BTreeMap<Champ, Changement> {
    let mut changes: BTreeMap<Champ, Changement> = BTreeMap::new();
    for (champ, apres) in apres {
        let avant = avant.remove(&champ).unwrap_or_default();
        if !memes_valeurs(&avant, &apres) {
            changes.insert(champ, Changement { avant, apres });
        }
    }
    // Les champs restants ont été vidés.
    changes.extend(avant.into_iter().map(|(champ, avant)| {
        let apres = Vec::new();
        (champ, Changement { avant, apres })
    }));
    changes
}

/// Note ce qui a changé depuis `avant`, puis oublie ce qui a plus de trente
/// jours et ce qui touche une fiche effacée. Une fiche encore sans valeur
/// vient d'être créée : ce n'est pas une modification.
// [impl->req~modifications-recentes~1]
pub(super) fn noter(
    transaction: &Transaction<'_>,
    mut avant: BTreeMap<FicheId, Valeurs>,
    referentiel: &Referentiel,
    le: Horodatage,
) -> Resultat<()> {
    let mut modification =
        transaction.prepare_cached("INSERT INTO modifications (fiche_id, le) VALUES (?1, ?2)")?;
    let mut valeur = transaction.prepare_cached(
        "INSERT INTO modifications_valeurs (modification_id, champ, apres, rang, texte, types)
         VALUES (?1, ?2, ?3, ?4, ?5, ?6)",
    )?;
    for fiche in referentiel.fiches() {
        let Some(avant) = avant.remove(&fiche.id()) else {
            continue;
        };
        let changes = changements(avant, valeurs_de(fiche));
        if changes.is_empty() {
            continue;
        }
        let numero = modification.insert(params![fiche.id().to_string(), le.millis()])?;
        for (champ, changement) in &changes {
            for (apres, valeurs) in [(false, &changement.avant), (true, &changement.apres)] {
                for (rang, v) in valeurs.iter().enumerate() {
                    valeur.execute(params![
                        numero,
                        champ.propriete_vcard(),
                        apres,
                        rang_sql(rang),
                        v.texte,
                        types_en_texte(&v.types),
                    ])?;
                }
            }
        }
    }
    transaction.execute(
        "DELETE FROM modifications WHERE le < ?1 OR fiche_id NOT IN (SELECT id FROM fiches)",
        [le.millis().saturating_sub(DUREE)],
    )?;
    Ok(())
}

/// Modifications des trente jours avant `maintenant`, la plus récente d'abord.
pub(super) fn lire(connexion: &Connection, maintenant: Horodatage) -> Resultat<Vec<Modification>> {
    let mut lues: Vec<Modification> = Vec::new();
    let mut requete = connexion.prepare_cached(
        "SELECT m.id, m.fiche_id, m.le, v.champ, v.apres, v.texte, v.types
         FROM modifications m JOIN modifications_valeurs v ON v.modification_id = m.id
         WHERE m.le >= ?1 ORDER BY m.id DESC, v.champ, v.apres, v.rang",
    )?;
    let mut lignes = requete.query([maintenant.millis().saturating_sub(DUREE)])?;
    while let Some(l) = lignes.next()? {
        let numero: i64 = l.get(0)?;
        if lues.last().is_none_or(|m| m.numero != numero) {
            lues.push(Modification {
                numero,
                fiche: identifiant(&l.get::<_, String>(1)?, "modifications.fiche_id")?,
                le: Horodatage::depuis_millis(l.get(2)?),
                champs: BTreeMap::new(),
            });
        }
        let champ = champ_de(&l.get::<_, String>(3)?, "modifications_valeurs.champ")?;
        let valeur = ValeurPassee {
            texte: l.get(5)?,
            types: types_depuis_texte(&l.get::<_, String>(6)?).collect(),
        };
        if let Some(modification) = lues.last_mut() {
            let changement = modification.champs.entry(champ).or_default();
            if l.get(4)? {
                changement.apres.push(valeur);
            } else {
                changement.avant.push(valeur);
            }
        }
    }
    Ok(lues)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::stockage::Stockage;

    type Essai = Result<(), Box<dyn std::error::Error>>;

    const T0: Horodatage = Horodatage::depuis_millis(1_000);
    const T1: Horodatage = Horodatage::depuis_millis(2_000);

    /// Base portant une fiche au numéro 0639980000.
    fn base() -> Result<(Stockage, Referentiel, FicheId), Box<dyn std::error::Error>> {
        let mut stockage = Stockage::en_memoire()?;
        let mut referentiel = Referentiel::new();
        let mut fiche = Fiche::nouvelle();
        fiche.modifier(Champ::Telephone, &["0639980000"], T0)?;
        let id = referentiel.ajouter(fiche);
        stockage.enregistrer_le(&referentiel, T0)?;
        Ok((stockage, referentiel, id))
    }

    /// Changement d'un champ dans l'unique modification lue.
    fn changement(
        lues: &[Modification],
        champ: Champ,
    ) -> Result<&Changement, Box<dyn std::error::Error>> {
        let [seule] = lues else {
            return Err(format!("{} modifications", lues.len()).into());
        };
        Ok(seule.champs.get(&champ).ok_or("champ inchangé")?)
    }

    fn textes(valeurs: &[ValeurPassee]) -> Vec<&str> {
        valeurs.iter().map(|v| v.texte.as_str()).collect()
    }

    // [utest->req~modifications-recentes~1]
    #[test]
    fn une_modification_garde_l_avant_et_l_apres() -> Essai {
        let (mut stockage, mut referentiel, id) = base()?;
        let fiche = referentiel.fiche_mut(id).ok_or("fiche")?;
        fiche.modifier(Champ::Telephone, &["0639980001"], T1)?;
        fiche.modifier(Champ::Note, &["vue au salon"], T1)?;
        stockage.enregistrer_le(&referentiel, T1)?;

        let lues = stockage.modifications(T1)?;
        let ou_et_quand: Vec<_> = lues.iter().map(|m| (m.fiche, m.le)).collect();
        assert_eq!(ou_et_quand, [(id, T1)]);
        let telephone = changement(&lues, Champ::Telephone)?;
        assert_eq!(textes(&telephone.avant), ["0639980000"]);
        assert_eq!(textes(&telephone.apres), ["0639980001"]);
        assert!(changement(&lues, Champ::Note)?.avant.is_empty());
        Ok(())
    }

    // [utest->req~modifications-recentes~1]
    #[test]
    fn un_champ_vide_garde_ce_qu_il_portait() -> Essai {
        let (mut stockage, mut referentiel, id) = base()?;
        let fiche = referentiel.fiche_mut(id).ok_or("fiche")?;
        fiche.modifier(Champ::Telephone, &[], T1)?;
        stockage.enregistrer_le(&referentiel, T1)?;

        let lues = stockage.modifications(T1)?;
        let telephone = changement(&lues, Champ::Telephone)?;
        assert_eq!(textes(&telephone.avant), ["0639980000"]);
        assert!(telephone.apres.is_empty());
        Ok(())
    }

    // [utest->req~modifications-recentes~1]
    #[test]
    fn ni_une_creation_ni_un_enregistrement_sans_changement_ne_comptent() -> Essai {
        let (mut stockage, mut referentiel, _) = base()?;
        referentiel.ajouter(Fiche::nouvelle());
        stockage.enregistrer_le(&referentiel, T1)?;
        assert_eq!(stockage.modifications(T1)?, []);
        Ok(())
    }

    // [utest->req~modifications-recentes~1]
    #[test]
    fn une_modification_s_oublie_apres_trente_jours() -> Essai {
        let (mut stockage, mut referentiel, id) = base()?;
        let fiche = referentiel.fiche_mut(id).ok_or("fiche")?;
        fiche.modifier(Champ::Note, &["vue au salon"], T1)?;
        stockage.enregistrer_le(&referentiel, T1)?;

        let echeance = Horodatage::depuis_millis(T1.millis() + DUREE);
        assert_eq!(stockage.modifications(echeance)?.len(), 1);
        let apres = Horodatage::depuis_millis(echeance.millis() + 1);
        assert_eq!(stockage.modifications(apres)?, []);
        // L'enregistrement suivant l'efface de la base.
        stockage.enregistrer_le(&referentiel, apres)?;
        assert_eq!(stockage.modifications(T1)?, []);
        Ok(())
    }

    // [utest->req~modifications-recentes~1]
    #[test]
    fn une_fiche_effacee_emporte_ses_modifications() -> Essai {
        let (mut stockage, mut referentiel, id) = base()?;
        let fiche = referentiel.fiche_mut(id).ok_or("fiche")?;
        fiche.modifier(Champ::Note, &["vue au salon"], T1)?;
        stockage.enregistrer_le(&referentiel, T1)?;
        stockage.enregistrer_le(&Referentiel::new(), T1)?;
        assert_eq!(stockage.modifications(T1)?, []);
        Ok(())
    }
}
