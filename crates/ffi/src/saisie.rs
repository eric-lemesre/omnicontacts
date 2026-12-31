//! Saisie d'une fiche, reçue de l'écran de modification.
// [impl->req~edition-par-blocs~1]

use omnicontacts_core::champ::Valeur;
use omnicontacts_core::dates::{Date, DateDeFiche, TypeDate};
use omnicontacts_core::normalisation::cle;
use omnicontacts_core::referentiel::Referentiel;
use omnicontacts_core::relations::TypeRelation;
use omnicontacts_core::{Champ, FicheId, Horodatage};

use crate::{ChampFfi, ErreurFfi, identifiant};

/// Valeur saisie, avec ses types.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ValeurSaisieFfi {
    /// Valeur.
    pub texte: String,
    /// Types (`home`, `work`, `cell`…).
    pub types: Vec<String>,
}

/// Champ changé : ses valeurs à l'ouverture de la saisie, et celles qu'elle
/// laisse. Entre les deux, une synchronisation a pu modifier la fiche.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ChampSaisiFfi {
    /// Champ.
    pub champ: ChampFfi,
    /// Valeurs montrées à l'ouverture.
    pub initiales: Vec<ValeurSaisieFfi>,
    /// Valeurs voulues, dans leur ordre ; aucune : le champ s'efface.
    pub valeurs: Vec<ValeurSaisieFfi>,
}

/// Date ajoutée ou retirée.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct DateSaisieFfi {
    /// Code du type, ou libellé d'une date personnalisée.
    pub code: String,
    /// Date.
    pub texte: String,
}

/// Relation ajoutée ou retirée.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct RelationSaisieFfi {
    /// Code du type, ou libellé d'un type personnalisé.
    pub code: String,
    /// Inverse à déclarer pour un type personnalisé.
    pub inverse: Option<String>,
    /// Identifiant de la fiche liée.
    pub fiche_id: String,
}

/// Ce que la saisie change dans une fiche.
#[derive(Debug, Clone, PartialEq, Eq, Default, uniffi::Record)]
pub struct SaisieFicheFfi {
    /// Champs changés.
    pub champs: Vec<ChampSaisiFfi>,
    /// Groupes ajoutés.
    pub groupes_ajoutes: Vec<String>,
    /// Groupes retirés.
    pub groupes_retires: Vec<String>,
    /// Dates retirées.
    pub dates_retirees: Vec<DateSaisieFfi>,
    /// Dates ajoutées.
    pub dates_ajoutees: Vec<DateSaisieFfi>,
    /// Relations retirées.
    pub relations_retirees: Vec<RelationSaisieFfi>,
    /// Relations ajoutées.
    pub relations_ajoutees: Vec<RelationSaisieFfi>,
}

/// Applique une saisie. Une erreur laisse le référentiel à moitié modifié :
/// l'appelant travaille sur une copie.
pub fn appliquer(
    referentiel: &mut Referentiel,
    id: FicheId,
    saisie: &SaisieFicheFfi,
    date: Horodatage,
) -> Result<(), ErreurFfi> {
    let fiche = referentiel
        .fiche_mut(id)
        .ok_or_else(|| ErreurFfi::Introuvable(format!("fiche {id}")))?;
    for saisi in &saisie.champs {
        let champ = champ_de_texte(saisi.champ)?;
        let voulues = reporter(champ, saisi, fiche.valeurs(champ));
        let valeurs: Vec<(&str, &[String])> = voulues
            .iter()
            .map(|v| (v.texte.trim(), v.types.as_slice()))
            .filter(|(texte, _)| !texte.is_empty())
            .collect();
        fiche
            .modifier_avec_types(champ, &valeurs, date)
            .map_err(ErreurFfi::refuse)?;
    }
    if !(saisie.groupes_ajoutes.is_empty() && saisie.groupes_retires.is_empty()) {
        let mut groupes = fiche.textes(Champ::Groupes);
        groupes.retain(|g| !saisie.groupes_retires.contains(g));
        groupes.extend(saisie.groupes_ajoutes.iter().cloned());
        let groupes: Vec<&str> = groupes.iter().map(String::as_str).collect();
        referentiel
            .ranger(id, &groupes, date)
            .map_err(ErreurFfi::refuse)?;
    }
    // Les retraits d'abord : une naissance ajoutée remplace la précédente.
    for retiree in &saisie.dates_retirees {
        referentiel
            .retirer_date(id, &date_de_fiche(&retiree.code, &retiree.texte)?)
            .map_err(ErreurFfi::refuse)?;
    }
    for ajoutee in &saisie.dates_ajoutees {
        referentiel
            .ajouter_date(
                id,
                TypeDate::depuis_texte(&ajoutee.code),
                &ajoutee.texte,
                date,
            )
            .map_err(ErreurFfi::refuse)?;
    }
    for retiree in &saisie.relations_retirees {
        referentiel
            .delier(
                id,
                &TypeRelation::depuis_texte(&retiree.code),
                identifiant(&retiree.fiche_id, "fiche")?,
            )
            .map_err(ErreurFfi::refuse)?;
    }
    for ajoutee in &saisie.relations_ajoutees {
        let type_relation = TypeRelation::depuis_texte(&ajoutee.code);
        if let Some(inverse) = &ajoutee.inverse {
            referentiel
                .inverses_mut()
                .declarer(&type_relation, &TypeRelation::depuis_texte(inverse))
                .map_err(ErreurFfi::refuse)?;
        }
        referentiel
            .lier(
                id,
                type_relation,
                identifiant(&ajoutee.fiche_id, "fiche")?,
                date,
            )
            .map_err(ErreurFfi::refuse)?;
    }
    Ok(())
}

/// Valeurs à enregistrer d'un champ : ce que la saisie a changé, reporté sur
/// ce que la fiche porte maintenant. Une valeur ajoutée entre-temps par une
/// synchronisation demeure ; une valeur qu'elle a retirée ne revient pas, si
/// la saisie n'y a pas touché. Pour un champ à valeur unique, la saisie
/// l'emporte.
fn reporter(champ: Champ, saisi: &ChampSaisiFfi, actuelles: &[Valeur]) -> Vec<ValeurSaisieFfi> {
    if !champ.est_multivalue() {
        return saisi.valeurs.clone();
    }
    let memes = |a: &str, b: &str| cle(champ, a) == cle(champ, b);
    let mut voulues: Vec<ValeurSaisieFfi> = saisi
        .valeurs
        .iter()
        .filter_map(|v| {
            if !saisi.initiales.contains(v) {
                return Some(v.clone());
            }
            let identique = actuelles
                .iter()
                .any(|a| a.texte == v.texte && a.types == v.types);
            if identique {
                return Some(v.clone());
            }
            actuelles
                .iter()
                .find(|a| memes(&a.texte, &v.texte))
                .map(ValeurSaisieFfi::from)
        })
        .collect();
    for actuelle in actuelles {
        let connue = saisi
            .initiales
            .iter()
            .chain(&saisi.valeurs)
            .any(|v| memes(&v.texte, &actuelle.texte));
        if !connue {
            voulues.push(actuelle.into());
        }
    }
    voulues
}

impl From<&Valeur> for ValeurSaisieFfi {
    fn from(valeur: &Valeur) -> Self {
        Self {
            texte: valeur.texte.clone(),
            types: valeur.types.clone(),
        }
    }
}

/// Champ qui se saisit comme du texte.
pub fn champ_de_texte(champ: ChampFfi) -> Result<Champ, ErreurFfi> {
    if matches!(
        champ,
        ChampFfi::Relation | ChampFfi::Groupes | ChampFfi::Dates
    ) {
        return Err(ErreurFfi::Refuse(
            "relations, groupes et dates ont leurs propres opérations".to_owned(),
        ));
    }
    Ok(champ.into())
}

/// Date d'une fiche, d'après son code et son texte.
pub fn date_de_fiche(code: &str, texte: &str) -> Result<DateDeFiche, ErreurFfi> {
    Ok(DateDeFiche {
        type_date: TypeDate::depuis_texte(code),
        date: Date::lire(texte)
            .ok_or_else(|| ErreurFfi::Refuse(format!("date invalide : {texte}")))?,
    })
}
