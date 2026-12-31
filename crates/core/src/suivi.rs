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
    /// Rangée hors de la liste, sans être supprimée.
    pub archivee: bool,
    /// Personne décédée.
    pub decedee: bool,
}

impl Suivi {
    /// Vrai si la fiche ne se rappelle plus à l'utilisateur.
    // [impl->req~archives~1]
    // [impl->req~personne-decedee~1]
    #[must_use]
    pub const fn au_repos(&self) -> bool {
        self.archivee || self.decedee
    }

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
            // Réunie à une fiche de la liste, elle y reste visible.
            archivee: self.archivee && autre.archivee,
            decedee: self.decedee || autre.decedee,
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

    /// Range une fiche hors de la liste, ou l'y remet.
    ///
    /// # Errors
    ///
    /// [`FicheInconnue`].
    // [impl->req~archives~1]
    pub fn archiver(&mut self, fiche: FicheId, archivee: bool) -> Result<(), FicheInconnue> {
        self.suivre(fiche, |s| s.archivee = archivee)
    }

    /// Note qu'une personne est décédée, ou revient sur une erreur.
    ///
    /// # Errors
    ///
    /// [`FicheInconnue`].
    // [impl->req~personne-decedee~1]
    pub fn marquer_decedee(&mut self, fiche: FicheId, decedee: bool) -> Result<(), FicheInconnue> {
        self.suivre(fiche, |s| s.decedee = decedee)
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

    // [utest->req~archives~1]
    // [utest->req~personne-decedee~1]
    #[test]
    fn une_fiche_au_repos_ne_se_rappelle_plus_puis_revient() -> Resultat {
        type Marquer = fn(&mut Referentiel, FicheId, bool) -> Result<(), FicheInconnue>;
        for marquer in [
            Referentiel::archiver as Marquer,
            Referentiel::marquer_decedee,
        ] {
            let mut referentiel = Referentiel::new();
            let mut fiche = Fiche::nouvelle();
            let jour = Horodatage::depuis_millis(0);
            fiche.modifier(crate::champ::Champ::Anniversaire, &["--04-12"], jour)?;
            let alix = referentiel.ajouter(fiche);
            referentiel.regler_rythme(alix, Some(30))?;
            let vues = |r: &Referentiel| {
                let dates = r.a_venir(jour, &crate::groupes::Filtre::default());
                (dates.len(), r.relances(0).len())
            };
            let avant = vues(&referentiel);

            marquer(&mut referentiel, alix, true)?;
            let mut stockage = crate::stockage::Stockage::en_memoire()?;
            stockage.enregistrer(&referentiel)?;
            let mut relu = stockage.charger()?;
            let pendant = vues(&relu);
            marquer(&mut relu, alix, false)?;

            assert_eq!((avant, pendant, vues(&relu)), ((1, 1), (0, 0), (1, 1)));
        }
        Ok(())
    }

    // [utest->req~archives~1]
    #[test]
    fn une_archive_reunie_a_une_fiche_visible_revient_dans_la_liste() {
        let archive = Suivi {
            archivee: true,
            decedee: true,
            ..Suivi::default()
        };

        let reuni = archive.reuni(Suivi::default());

        assert_eq!((reuni.archivee, reuni.decedee), (false, true));
    }

    #[test]
    fn une_fiche_inconnue_est_refusee() {
        let inconnue = Fiche::nouvelle().id();

        let refus = Referentiel::new().marquer_favori(inconnue, true);

        assert_eq!(refus, Err(FicheInconnue(inconnue)));
    }
}
