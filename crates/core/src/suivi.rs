//! Ce que l'utilisateur retient d'une fiche pour lui-même : favori, exception
//! aux rappels, rythme des échanges. Donnée du seul référentiel, qu'aucune
//! source ne porte.

use crate::identifiants::FicheId;
use crate::rappels::Rappel;
use crate::recontacter::Cadence;
use crate::referentiel::Referentiel;

/// Suivi d'une fiche.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Default)]
pub struct Suivi {
    /// Épinglée en haut de la liste.
    pub favori: bool,
    /// Exception aux rappels.
    pub rappel: Rappel,
    /// Rythme voulu et dernier échange.
    pub cadence: Cadence,
}

impl Suivi {
    /// Suivi de deux fiches réunies.
    #[must_use]
    pub(crate) fn reuni(self, autre: Self) -> Self {
        Self {
            favori: self.favori || autre.favori,
            rappel: if self.rappel == Rappel::Suivre {
                autre.rappel
            } else {
                self.rappel
            },
            cadence: self.cadence.reuni(autre.cadence),
        }
    }
}

/// Aucune fiche de cet identifiant.
#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
#[error("fiche inconnue : {0}")]
pub struct FicheInconnue(pub FicheId);

impl Referentiel {
    /// Suivi d'une fiche ; celui d'origine si rien n'a été réglé.
    #[must_use]
    pub fn suivi(&self, fiche: FicheId) -> Suivi {
        self.suivis.get(&fiche).copied().unwrap_or_default()
    }

    /// Change le suivi d'une fiche.
    pub(crate) fn suivre(
        &mut self,
        fiche: FicheId,
        changer: impl FnOnce(&mut Suivi),
    ) -> Result<(), FicheInconnue> {
        if !self.fiches.contains_key(&fiche) {
            return Err(FicheInconnue(fiche));
        }
        let mut suivi = self.suivi(fiche);
        changer(&mut suivi);
        if suivi == Suivi::default() {
            self.suivis.remove(&fiche);
        } else {
            self.suivis.insert(fiche, suivi);
        }
        Ok(())
    }

    /// Met une fiche parmi les favoris, ou l'en retire.
    ///
    /// # Errors
    ///
    /// [`FicheInconnue`].
    // [impl->req~favoris~1]
    pub fn marquer_favori(&mut self, fiche: FicheId, favori: bool) -> Result<(), FicheInconnue> {
        self.suivre(fiche, |s| s.favori = favori)
    }

    /// Fiches favorites.
    // [impl->req~favoris~1]
    pub fn favoris(&self) -> impl Iterator<Item = FicheId> {
        self.suivis
            .iter()
            .filter(|(_, s)| s.favori)
            .map(|(fiche, _)| *fiche)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::fiche::Fiche;
    use crate::temps::Horodatage;

    type Resultat = Result<(), Box<dyn std::error::Error>>;

    // [utest->req~favoris~1]
    #[test]
    fn un_favori_le_reste_apres_la_corbeille_et_la_reouverture() -> Resultat {
        let mut referentiel = Referentiel::new();
        let alix = referentiel.ajouter(Fiche::nouvelle());
        referentiel.marquer_favori(alix, true)?;
        referentiel.supprimer_fiche(alix, &[], Horodatage::depuis_millis(1))?;
        let pendant = referentiel.favoris().count();
        let mut stockage = crate::stockage::Stockage::en_memoire()?;
        stockage.enregistrer(&referentiel)?;
        let mut relu = stockage.charger()?;

        relu.sortir_de_la_corbeille(alix)?;

        assert_eq!((pendant, relu.favoris().collect()), (0, vec![alix]));
        Ok(())
    }

    // [utest->req~favoris~1]
    #[test]
    fn un_favori_reuni_a_une_autre_fiche_lui_donne_sa_place() -> Resultat {
        let mut referentiel = Referentiel::new();
        let absorbee = referentiel.ajouter(Fiche::nouvelle());
        let reunie = referentiel.ajouter(Fiche::nouvelle());
        referentiel.marquer_favori(absorbee, true)?;

        referentiel.rediriger_fiche(absorbee, reunie);

        assert_eq!(referentiel.favoris().collect::<Vec<_>>(), [reunie]);
        Ok(())
    }

    // [utest->req~favoris~1]
    #[test]
    fn retirer_un_favori_ne_laisse_aucune_trace() -> Resultat {
        let mut referentiel = Referentiel::new();
        let alix = referentiel.ajouter(Fiche::nouvelle());
        let avant = referentiel.clone();
        referentiel.marquer_favori(alix, true)?;

        referentiel.marquer_favori(alix, false)?;

        assert_eq!(referentiel, avant);
        Ok(())
    }

    // [utest->req~exception-de-rappel~1]
    #[test]
    fn une_exception_survit_a_la_base_et_a_la_reunion() -> Resultat {
        let mut referentiel = Referentiel::new();
        let absorbee = referentiel.ajouter(Fiche::nouvelle());
        let reunie = referentiel.ajouter(Fiche::nouvelle());
        referentiel.regler_rappel(absorbee, Rappel::Jamais)?;
        referentiel.rediriger_fiche(absorbee, reunie);
        referentiel.fiches.remove(&absorbee);
        let mut stockage = crate::stockage::Stockage::en_memoire()?;
        stockage.enregistrer(&referentiel)?;

        assert_eq!(stockage.charger()?.suivi(reunie).rappel, Rappel::Jamais);
        Ok(())
    }

    #[test]
    fn une_fiche_inconnue_est_refusee() {
        let inconnue = Fiche::nouvelle().id();

        let refus = Referentiel::new().marquer_favori(inconnue, true);

        assert_eq!(refus, Err(FicheInconnue(inconnue)));
    }
}
