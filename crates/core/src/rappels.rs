//! Rappels des dates : qui rappeler, et quoi un jour donné. Le réglage est
//! celui de l'appareil ; l'exception d'une fiche est au référentiel et tient
//! quand le réglage change.
// [impl->req~rappels-d-anniversaire~1]
// [impl->req~exception-de-rappel~1]

use std::collections::BTreeSet;

use crate::dates::{AVenir, TypeDate};
use crate::groupes::Filtre;
use crate::identifiants::FicheId;
use crate::referentiel::Referentiel;
use crate::suivi::FicheInconnue;
use crate::temps::Horodatage;

/// Rappel d'une fiche, au regard du réglage général.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Default)]
pub enum Rappel {
    /// Selon le réglage général.
    #[default]
    Suivre,
    /// Toujours, quel que soit le réglage.
    Toujours,
    /// Jamais, quel que soit le réglage.
    Jamais,
}

impl Rappel {
    const TOUS: [Self; 3] = [Self::Suivre, Self::Toujours, Self::Jamais];

    /// Code enregistré.
    #[must_use]
    pub const fn code(self) -> &'static str {
        match self {
            Self::Suivre => "suivre",
            Self::Toujours => "toujours",
            Self::Jamais => "jamais",
        }
    }

    /// Rappel de ce code.
    #[must_use]
    pub fn depuis_code(code: &str) -> Option<Self> {
        Self::TOUS.into_iter().find(|r| r.code() == code)
    }
}

/// Personnes rappelées d'office.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Portee {
    /// Tout le monde.
    Tous,
    /// Les proches de la fiche « moi » et les favoris.
    ProchesEtFavoris,
    /// Personne : seulement les fiches ajoutées une à une.
    Ajoutes,
}

/// Réglage général des rappels.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Regle {
    /// Personnes rappelées d'office.
    pub portee: Portee,
    /// Vrai pour toutes les dates ; sinon les seuls anniversaires.
    pub toutes_dates: bool,
    /// Jours d'avance du rappel préalable ; 0 : aucun.
    pub avance: u32,
    /// Vrai pour rappeler chaque jour, du rappel préalable à la date.
    pub chaque_jour: bool,
}

impl Regle {
    /// Vrai si une date qui tombe dans ce nombre de jours se rappelle.
    #[must_use]
    pub const fn rappelle(self, dans_jours: u32) -> bool {
        dans_jours == 0
            || dans_jours == self.avance
            || (self.chaque_jour && dans_jours < self.avance)
    }
}

impl Referentiel {
    /// Règle l'exception d'une fiche.
    ///
    /// # Errors
    ///
    /// [`FicheInconnue`].
    pub fn regler_rappel(&mut self, fiche: FicheId, rappel: Rappel) -> Result<(), FicheInconnue> {
        self.suivre(fiche, |s| s.rappel = rappel)
    }

    /// Dates à rappeler ce jour, de la plus proche à la plus lointaine. Sa
    /// propre fiche n'y est que sur demande expresse.
    #[must_use]
    pub fn rappels(&self, jour: Horodatage, regle: Regle) -> Vec<AVenir> {
        let d_office: BTreeSet<FicheId> = match regle.portee {
            Portee::Tous => self.fiches.keys().copied().collect(),
            Portee::ProchesEtFavoris => self.proches().into_iter().chain(self.favoris()).collect(),
            Portee::Ajoutes => BTreeSet::new(),
        };
        let concernee = |fiche: FicheId| match self.suivi(fiche).rappel {
            Rappel::Toujours => true,
            Rappel::Jamais => false,
            Rappel::Suivre => self.moi() != Some(fiche) && d_office.contains(&fiche),
        };
        let mut dates = self.a_venir(jour, &Filtre::default());
        dates.retain(|d| {
            regle.rappelle(d.dans_jours)
                && (regle.toutes_dates || d.date.type_date == TypeDate::Naissance)
                && concernee(d.fiche)
        });
        dates
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::fiche::Fiche;

    type Essai = Result<(), Box<dyn std::error::Error>>;

    /// 1er avril 2026.
    const JOUR: Horodatage = Horodatage::depuis_millis(20_544 * 86_400_000);

    const REGLE: Regle = Regle {
        portee: Portee::Tous,
        toutes_dates: false,
        avance: 0,
        chaque_jour: false,
    };

    fn avec(
        referentiel: &mut Referentiel,
        type_date: TypeDate,
        date: &str,
    ) -> Result<FicheId, Box<dyn std::error::Error>> {
        let id = referentiel.ajouter(Fiche::nouvelle());
        referentiel.ajouter_date(id, type_date, date, JOUR)?;
        Ok(id)
    }

    fn rappelees(referentiel: &Referentiel, regle: Regle) -> Vec<FicheId> {
        let dates = referentiel.rappels(JOUR, regle);
        dates.into_iter().map(|d| d.fiche).collect()
    }

    // [utest->req~exception-de-rappel~1]
    #[test]
    fn l_exception_d_une_fiche_tient_quel_que_soit_le_reglage() -> Essai {
        let mut referentiel = Referentiel::new();
        let ajoutee = avec(&mut referentiel, TypeDate::Naissance, "1970-04-01")?;
        let retiree = avec(&mut referentiel, TypeDate::Naissance, "--04-01")?;
        let ordinaire = avec(&mut referentiel, TypeDate::Naissance, "--04-01")?;
        referentiel.regler_rappel(ajoutee, Rappel::Toujours)?;
        referentiel.regler_rappel(retiree, Rappel::Jamais)?;
        let avec_portee = |portee| {
            let mut fiches = rappelees(&referentiel, Regle { portee, ..REGLE });
            fiches.sort();
            fiches
        };
        let mut toutes = vec![ajoutee, ordinaire];
        toutes.sort();

        assert_eq!(avec_portee(Portee::Tous), toutes);
        assert_eq!(avec_portee(Portee::Ajoutes), [ajoutee]);
        assert_eq!(avec_portee(Portee::ProchesEtFavoris), [ajoutee]);
        Ok(())
    }

    // [utest->req~rappels-d-anniversaire~1]
    #[test]
    fn un_favori_est_rappele_avec_les_proches_et_soi_seulement_sur_demande() -> Essai {
        let mut referentiel = Referentiel::new();
        let moi = avec(&mut referentiel, TypeDate::Naissance, "--04-01")?;
        let favori = avec(&mut referentiel, TypeDate::Naissance, "--04-01")?;
        referentiel.designer_moi(Some(moi))?;
        referentiel.marquer_favori(favori, true)?;
        let regle = Regle {
            portee: Portee::ProchesEtFavoris,
            ..REGLE
        };

        assert_eq!(rappelees(&referentiel, regle), [favori]);
        assert_eq!(rappelees(&referentiel, REGLE), [favori]);
        referentiel.regler_rappel(moi, Rappel::Toujours)?;
        assert_eq!(rappelees(&referentiel, regle).len(), 2);
        Ok(())
    }

    // [utest->req~rappels-d-anniversaire~1]
    #[test]
    fn seuls_les_anniversaires_se_rappellent_a_moins_de_demander_toutes_les_dates() -> Essai {
        let mut referentiel = Referentiel::new();
        let mariage = avec(&mut referentiel, TypeDate::Mariage, "2001-04-01")?;

        assert_eq!(rappelees(&referentiel, REGLE), []);
        let toutes = Regle {
            toutes_dates: true,
            ..REGLE
        };
        assert_eq!(rappelees(&referentiel, toutes), [mariage]);
        Ok(())
    }

    // [utest->req~rappels-d-anniversaire~1]
    #[test]
    fn l_avance_rappelle_une_fois_ou_chaque_jour() {
        let jours = |regle: Regle| -> Vec<u32> { (0..=5).filter(|j| regle.rappelle(*j)).collect() };
        let avance = Regle { avance: 3, ..REGLE };

        assert_eq!(jours(REGLE), [0]);
        assert_eq!(jours(avance), [0, 3]);
        assert_eq!(
            jours(Regle {
                chaque_jour: true,
                ..avance
            }),
            [0, 1, 2, 3]
        );
    }

    #[test]
    fn un_code_de_rappel_se_relit() {
        let relus = Rappel::TOUS.map(|r| Rappel::depuis_code(r.code()));

        assert_eq!(relus, Rappel::TOUS.map(Some));
    }
}
