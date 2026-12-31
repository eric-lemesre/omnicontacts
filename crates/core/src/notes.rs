//! Notes datées d'une fiche : ce dont on a parlé, et quand. Donnée du seul
//! référentiel, qu'aucune source ne reçoit (D-2027-02-17).

use crate::identifiants::FicheId;
use crate::referentiel::Referentiel;

/// Longueur admise d'une note, en caractères.
pub const LONGUEUR_MAX: usize = 4_000;

/// Note prise un jour donné.
#[derive(Debug, Clone, PartialEq, Eq, PartialOrd, Ord)]
pub struct NoteDatee {
    /// Jour, compté depuis le 1er janvier 1970.
    pub jour: i64,
    /// Texte.
    pub texte: String,
}

/// Notes refusées.
#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
pub enum ErreurNotes {
    /// Aucune fiche de cet identifiant.
    #[error("fiche inconnue : {0}")]
    FicheInconnue(FicheId),
    /// Note trop longue.
    #[error("une note compte au plus {LONGUEUR_MAX} caractères, celle-ci {0}")]
    TropLongue(usize),
}

/// Range les notes, la plus récente d'abord, sans vide ni répétition.
fn ranger(notes: &mut Vec<NoteDatee>) {
    for note in notes.iter_mut() {
        note.texte = note.texte.trim().to_owned();
    }
    notes.retain(|n| !n.texte.is_empty());
    notes.sort_by(|a, b| b.cmp(a));
    notes.dedup();
}

impl Referentiel {
    /// Notes datées d'une fiche, la plus récente d'abord.
    #[must_use]
    pub fn notes_datees(&self, fiche: FicheId) -> &[NoteDatee] {
        self.notes.get(&fiche).map_or(&[], Vec::as_slice)
    }

    /// Remplace les notes datées d'une fiche ; une note vide disparaît.
    ///
    /// # Errors
    ///
    /// [`ErreurNotes`] ; les notes en place demeurent.
    // [impl->req~notes-datees~1]
    pub fn definir_notes_datees(
        &mut self,
        fiche: FicheId,
        mut notes: Vec<NoteDatee>,
    ) -> Result<(), ErreurNotes> {
        if !self.fiches.contains_key(&fiche) {
            return Err(ErreurNotes::FicheInconnue(fiche));
        }
        ranger(&mut notes);
        let plus_longue = notes.iter().map(|n| n.texte.chars().count()).max();
        if let Some(longueur) = plus_longue.filter(|l| *l > LONGUEUR_MAX) {
            return Err(ErreurNotes::TropLongue(longueur));
        }
        if notes.is_empty() {
            self.notes.remove(&fiche);
        } else {
            self.notes.insert(fiche, notes);
        }
        Ok(())
    }

    /// Ajoute à une fiche les notes d'une autre, ou d'un fichier.
    pub(crate) fn reunir_notes(&mut self, fiche: FicheId, autres: Vec<NoteDatee>) {
        if autres.is_empty() {
            return;
        }
        let notes = self.notes.entry(fiche).or_default();
        notes.extend(autres);
        ranger(notes);
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::champ::Champ;
    use crate::fiche::Fiche;
    use crate::stockage::Stockage;
    use crate::temps::Horodatage;
    use crate::vcard::Version;
    use std::collections::BTreeMap;

    type Essai = Result<(), Box<dyn std::error::Error>>;

    const T0: Horodatage = Horodatage::depuis_millis(1_000);

    fn note(jour: i64, texte: &str) -> NoteDatee {
        NoteDatee {
            jour,
            texte: texte.to_owned(),
        }
    }

    /// Référentiel d'une fiche, qui porte ces notes.
    fn avec_notes(
        notes: Vec<NoteDatee>,
    ) -> Result<(Referentiel, FicheId), Box<dyn std::error::Error>> {
        let mut referentiel = Referentiel::new();
        let mut fiche = Fiche::nouvelle();
        fiche.modifier(Champ::NomAffiche, &["Essai Unicontacts"], T0)?;
        let id = referentiel.ajouter(fiche);
        referentiel.definir_notes_datees(id, notes)?;
        Ok((referentiel, id))
    }

    // [utest->req~notes-datees~1]
    #[test]
    fn la_plus_recente_vient_d_abord_et_une_vide_disparait() -> Essai {
        let (referentiel, id) = avec_notes(vec![note(1, " a "), note(3, "c"), note(2, "  ")])?;
        assert_eq!(referentiel.notes_datees(id), [note(3, "c"), note(1, "a")]);
        Ok(())
    }

    // [utest->req~notes-datees~1]
    #[test]
    fn une_note_trop_longue_est_refusee_sans_rien_changer() -> Essai {
        let (mut referentiel, id) = avec_notes(vec![note(1, "a")])?;
        let longue = note(2, &"é".repeat(LONGUEUR_MAX + 1));
        let refus = referentiel.definir_notes_datees(id, vec![longue]);
        assert_eq!(refus, Err(ErreurNotes::TropLongue(LONGUEUR_MAX + 1)));
        assert_eq!(referentiel.notes_datees(id), [note(1, "a")]);
        Ok(())
    }

    // [utest->req~notes-datees~1]
    #[test]
    fn les_notes_suivent_la_fiche_dans_la_base_et_la_corbeille() -> Essai {
        let (mut referentiel, id) = avec_notes(vec![note(1, "a")])?;
        let mut stockage = Stockage::en_memoire()?;
        referentiel.supprimer_fiche(id, &[], T0)?;
        assert!(referentiel.notes_datees(id).is_empty());
        stockage.enregistrer_le(&referentiel, T0)?;

        let mut relu = stockage.charger()?;
        assert!(relu.notes_datees(id).is_empty());
        relu.sortir_de_la_corbeille(id)?;
        stockage.enregistrer_le(&relu, T0)?;
        assert_eq!(stockage.charger()?.notes_datees(id), [note(1, "a")]);
        Ok(())
    }

    // [utest->req~notes-datees~1]
    #[test]
    fn deux_fiches_reunies_gardent_leurs_notes() -> Essai {
        let (mut referentiel, id) = avec_notes(vec![note(1, "a"), note(2, "b")])?;
        let autre = referentiel.ajouter(Fiche::nouvelle());
        referentiel.definir_notes_datees(autre, vec![note(1, "a"), note(3, "c")])?;
        referentiel.rediriger_fiche(autre, id);
        assert_eq!(
            referentiel.notes_datees(id),
            [note(3, "c"), note(2, "b"), note(1, "a")]
        );
        assert!(referentiel.notes_datees(autre).is_empty());
        Ok(())
    }

    // [utest->req~notes-datees~1]
    #[test]
    fn les_notes_reviennent_d_un_fichier_de_l_application() -> Essai {
        let (referentiel, id) = avec_notes(vec![note(20_000, "vue ; au, salon")])?;
        let texte = referentiel.exporter(&[id], Version::V4, &BTreeMap::new());
        let mut autre = Referentiel::new();
        autre.importer_fichier("essai", &texte, T0)?;
        let venue = autre.fiches().next().ok_or("fiche")?.id();
        assert_eq!(autre.notes_datees(venue), [note(20_000, "vue ; au, salon")]);
        Ok(())
    }
}
