//! Rappels des dates : qui rappeler, et quoi un jour donné. Le réglage est
//! celui de l'appareil ; l'exception d'une fiche est au référentiel et tient
//! quand le réglage change.
// [impl->req~rappels-d-anniversaire~1]
// [impl->req~exception-de-rappel~1]
// [impl->req~personnes-rappelees-au-choix~1]

use std::collections::BTreeSet;

use crate::dates::{AVenir, TypeDate};
use crate::groupes::{Filtre, est_dans};
use crate::identifiants::FicheId;
use crate::referentiel::Referentiel;
use crate::relations::Categorie;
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
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Portee {
    /// Tout le monde.
    Tous,
    /// Quiconque répond à l'un des choix ; sans aucun, seulement les fiches
    /// ajoutées une à une.
    Choisis {
        /// Vrai pour les favoris.
        favoris: bool,
        /// Proches de la fiche « moi », par catégorie de lien.
        categories: BTreeSet<Categorie>,
        /// Groupes, par leur chemin, sous-groupes compris.
        groupes: Vec<String>,
    },
}

/// Réglage général des rappels.
#[derive(Debug, Clone, PartialEq, Eq)]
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
    pub const fn rappelle(&self, dans_jours: u32) -> bool {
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

    /// Fiches rappelées d'office par le réglage, exceptions à part.
    fn d_office(&self, portee: &Portee) -> BTreeSet<FicheId> {
        let mut fiches: BTreeSet<FicheId> = match portee {
            Portee::Tous => self.fiches.keys().copied().collect(),
            Portee::Choisis {
                favoris,
                categories,
                groupes,
            } => {
                let proches = self
                    .proches_par_categorie()
                    .into_iter()
                    .filter(|(categorie, _)| categories.contains(categorie))
                    .flat_map(|(_, fiches)| fiches);
                let des_groupes = self.fiches.keys().copied().filter(|fiche| {
                    !groupes.is_empty()
                        && self
                            .groupes_de(*fiche)
                            .iter()
                            .any(|g| groupes.iter().any(|choisi| est_dans(g, choisi)))
                });
                proches
                    .chain(des_groupes)
                    .chain(self.favoris().filter(|_| *favoris))
                    .collect()
            }
        };
        if let Some(moi) = self.moi() {
            fiches.remove(&moi);
        }
        fiches
    }

    /// Dates des personnes rappelées, quel que soit le jour du rappel, de la
    /// plus proche à la plus lointaine. Sa propre fiche n'y est que sur
    /// demande expresse.
    #[must_use]
    pub fn dates_rappelees(&self, jour: Horodatage, regle: &Regle) -> Vec<AVenir> {
        let d_office = self.d_office(&regle.portee);
        let mut dates = self.a_venir(jour, &Filtre::default());
        dates.retain(|d| {
            (regle.toutes_dates || d.date.type_date == TypeDate::Naissance)
                && match self.suivi(d.fiche).rappel {
                    Rappel::Toujours => true,
                    Rappel::Jamais => false,
                    Rappel::Suivre => d_office.contains(&d.fiche),
                }
        });
        dates
    }

    /// Dates à rappeler ce jour même.
    #[must_use]
    pub fn rappels(&self, jour: Horodatage, regle: &Regle) -> Vec<AVenir> {
        let mut dates = self.dates_rappelees(jour, regle);
        dates.retain(|d| regle.rappelle(d.dans_jours));
        dates
    }

    /// Ajoute une fiche aux rappels, ou l'en retire. L'exception ne se pose
    /// que si le réglage ne donne pas déjà ce résultat.
    ///
    /// # Errors
    ///
    /// [`FicheInconnue`].
    pub fn choisir_rappel(
        &mut self,
        fiche: FicheId,
        voulu: bool,
        portee: &Portee,
    ) -> Result<(), FicheInconnue> {
        let rappel = match (voulu, self.d_office(portee).contains(&fiche)) {
            (true, false) => Rappel::Toujours,
            (false, true) => Rappel::Jamais,
            _ => Rappel::Suivre,
        };
        self.regler_rappel(fiche, rappel)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::fiche::Fiche;
    use crate::relations::TypeRelation;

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

    fn choisis(favoris: bool, categories: &[Categorie], groupes: &[&str]) -> Portee {
        Portee::Choisis {
            favoris,
            categories: categories.iter().copied().collect(),
            groupes: groupes.iter().map(|&g| g.to_owned()).collect(),
        }
    }

    // [utest->req~personnes-rappelees-au-choix~1]
    #[test]
    fn une_categorie_ou_un_groupe_choisit_les_personnes_rappelees() -> Essai {
        let mut referentiel = Referentiel::new();
        let moi = referentiel.ajouter(Fiche::nouvelle());
        let niece = avec(&mut referentiel, TypeDate::Naissance, "--04-01")?;
        let dentiste = avec(&mut referentiel, TypeDate::Naissance, "--04-01")?;
        let client = avec(&mut referentiel, TypeDate::Naissance, "--04-01")?;
        referentiel.designer_moi(Some(moi))?;
        referentiel.lier(moi, TypeRelation::depuis_texte("Nièce"), niece, JOUR)?;
        referentiel.lier(moi, TypeRelation::depuis_texte("Dentiste"), dentiste, JOUR)?;
        referentiel.ranger(client, &["Travail/Clients"], JOUR)?;
        let avec_portee = |portee| rappelees(&referentiel, Regle { portee, ..REGLE });

        assert_eq!(
            avec_portee(choisis(false, &[Categorie::Famille], &[])),
            [niece]
        );
        assert_eq!(avec_portee(choisis(false, &[], &["Travail"])), [client]);
        assert_eq!(
            avec_portee(choisis(false, &[Categorie::Sante], &["Travail"])).len(),
            2
        );
        Ok(())
    }

    // [utest->req~personnes-rappelees-au-choix~1]
    #[test]
    fn cocher_une_personne_ne_pose_une_exception_que_si_le_reglage_en_differe() -> Essai {
        let mut referentiel = Referentiel::new();
        let fiche = avec(&mut referentiel, TypeDate::Naissance, "--04-01")?;
        let aucun = choisis(false, &[], &[]);

        for (voulu, portee, attendu) in [
            (true, &aucun, Rappel::Toujours),
            (false, &aucun, Rappel::Suivre),
            (false, &Portee::Tous, Rappel::Jamais),
            (true, &Portee::Tous, Rappel::Suivre),
        ] {
            referentiel.choisir_rappel(fiche, voulu, portee)?;
            assert_eq!(referentiel.suivi(fiche).rappel, attendu);
        }
        Ok(())
    }

    fn rappelees(referentiel: &Referentiel, regle: Regle) -> Vec<FicheId> {
        let dates = referentiel.rappels(JOUR, &regle);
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
        assert_eq!(avec_portee(choisis(false, &[], &[])), [ajoutee]);
        assert_eq!(
            avec_portee(choisis(true, &Categorie::TOUTES, &[])),
            [ajoutee]
        );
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
            portee: choisis(true, &[], &[]),
            ..REGLE
        };

        assert_eq!(rappelees(&referentiel, regle.clone()), [favori]);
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
        assert_eq!(jours(avance.clone()), [0, 3]);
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
