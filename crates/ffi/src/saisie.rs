//! Saisie d'une fiche, reçue de l'écran de modification.
// [impl->req~edition-par-blocs~1]

use unicontacts_core::dates::{Date, DateDeFiche, TypeDate};
use unicontacts_core::referentiel::Referentiel;
use unicontacts_core::relations::TypeRelation;
use unicontacts_core::{Champ, FicheId, Horodatage};

use crate::{ChampFfi, ErreurFfi, identifiant};

/// Valeur saisie, avec ses types.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ValeurSaisieFfi {
    /// Valeur.
    pub texte: String,
    /// Types (`home`, `work`, `cell`…).
    pub types: Vec<String>,
}

/// Champ changé, avec toutes ses valeurs ; aucune : le champ s'efface.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ChampSaisiFfi {
    /// Champ.
    pub champ: ChampFfi,
    /// Valeurs, dans leur ordre.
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
    /// Groupes de la fiche, s'ils ont changé.
    pub groupes: Option<Vec<String>>,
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
    for ChampSaisiFfi { champ, valeurs } in &saisie.champs {
        let champ = champ_de_texte(*champ)?;
        let valeurs: Vec<(&str, &[String])> = valeurs
            .iter()
            .map(|v| (v.texte.trim(), v.types.as_slice()))
            .filter(|(texte, _)| !texte.is_empty())
            .collect();
        fiche
            .modifier_avec_types(champ, &valeurs, date)
            .map_err(ErreurFfi::refuse)?;
    }
    if let Some(groupes) = &saisie.groupes {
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
