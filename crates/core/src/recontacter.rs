//! « Qui recontacter ? » : un rythme par personne, le dernier échange, un
//! report. Tout vient de l'utilisateur ou d'une action de l'application,
//! jamais du journal d'appels. Les jours se comptent depuis le 1er janvier
//! 1970, dans le calendrier du téléphone.
// [impl->req~qui-recontacter~1]

use std::cmp::Ordering;

use crate::identifiants::FicheId;
use crate::referentiel::Referentiel;
use crate::suivi::FicheInconnue;

/// Cadence des échanges avec une personne.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Default)]
pub struct Cadence {
    /// Jours voulus entre deux échanges ; aucun : personne non suivie.
    pub rythme: Option<u32>,
    /// Jour du dernier échange noté.
    pub dernier: Option<i64>,
    /// Jour avant lequel ne rien proposer.
    pub reporte_au: Option<i64>,
}

impl Cadence {
    /// Cadence de deux fiches réunies : le premier rythme, l'échange le plus
    /// récent et le report décidé depuis lui.
    pub(crate) fn reuni(self, autre: Self) -> Self {
        Self {
            rythme: self.rythme.or(autre.rythme),
            dernier: self.dernier.max(autre.dernier),
            reporte_au: match self.dernier.cmp(&autre.dernier) {
                Ordering::Greater => self.reporte_au,
                Ordering::Less => autre.reporte_au,
                Ordering::Equal => self.reporte_au.max(autre.reporte_au),
            },
        }
    }

    /// Jours d'ici le prochain échange voulu ; négatif : en retard. Sans
    /// échange noté, c'est aujourd'hui. Aucun si la personne n'est pas suivie.
    fn dans_jours(self, jour: i64) -> Option<i64> {
        let rythme = i64::from(self.rythme?);
        let voulu = self.dernier.map_or(jour, |d| d.saturating_add(rythme));
        Some(
            voulu
                .max(self.reporte_au.unwrap_or(voulu))
                .saturating_sub(jour),
        )
    }
}

/// Personne suivie.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Relance {
    /// Fiche concernée.
    pub fiche: FicheId,
    /// Jours voulus entre deux échanges.
    pub rythme: u32,
    /// Jour du dernier échange noté.
    pub dernier: Option<i64>,
    /// Jours d'ici le prochain échange voulu ; négatif : en retard.
    pub dans_jours: i64,
}

impl Referentiel {
    /// Fixe le rythme des échanges avec une personne. Sans rythme, le dernier
    /// échange et le report s'oublient.
    ///
    /// # Errors
    ///
    /// [`FicheInconnue`].
    pub fn regler_rythme(
        &mut self,
        fiche: FicheId,
        rythme: Option<u32>,
    ) -> Result<(), FicheInconnue> {
        self.suivre(fiche, |s| {
            s.cadence = match rythme.filter(|r| *r > 0) {
                Some(rythme) => Cadence {
                    rythme: Some(rythme),
                    ..s.cadence
                },
                None => Cadence::default(),
            };
        })
    }

    /// Note le dernier échange d'une personne suivie, ou l'oublie ; le report
    /// tombe. Sans effet sur une personne non suivie.
    ///
    /// # Errors
    ///
    /// [`FicheInconnue`].
    pub fn noter_echange(
        &mut self,
        fiche: FicheId,
        jour: Option<i64>,
    ) -> Result<(), FicheInconnue> {
        self.suivre(fiche, |s| {
            if s.cadence.rythme.is_some() {
                s.cadence.dernier = jour;
                s.cadence.reporte_au = None;
            }
        })
    }

    /// Ne plus proposer une personne suivie avant ce jour.
    ///
    /// # Errors
    ///
    /// [`FicheInconnue`].
    pub fn differer(&mut self, fiche: FicheId, jour: i64) -> Result<(), FicheInconnue> {
        self.suivre(fiche, |s| {
            if s.cadence.rythme.is_some() {
                s.cadence.reporte_au = Some(jour);
            }
        })
    }

    /// Personnes suivies, sauf soi, de la plus en retard à la plus lointaine.
    #[must_use]
    pub fn relances(&self, jour: i64) -> Vec<Relance> {
        let mut relances: Vec<Relance> = self
            .suivis
            .iter()
            .filter(|(fiche, _)| self.fiches.contains_key(fiche) && self.moi() != Some(**fiche))
            .filter(|(_, s)| !s.au_repos())
            .filter_map(|(fiche, s)| {
                Some(Relance {
                    fiche: *fiche,
                    rythme: s.cadence.rythme?,
                    dernier: s.cadence.dernier,
                    dans_jours: s.cadence.dans_jours(jour)?,
                })
            })
            .collect();
        relances.sort_by_key(|r| r.dans_jours);
        relances
    }
}

#[cfg(test)]
mod tests {
    // [utest->req~qui-recontacter~1]
    use super::*;
    use crate::fiche::Fiche;

    type Essai = Result<(), Box<dyn std::error::Error>>;

    const JOUR: i64 = 20_000;

    fn suivie(rythme: u32) -> Result<(Referentiel, FicheId), FicheInconnue> {
        let mut referentiel = Referentiel::new();
        let alix = referentiel.ajouter(Fiche::nouvelle());
        referentiel.regler_rythme(alix, Some(rythme))?;
        Ok((referentiel, alix))
    }

    fn echeance(referentiel: &Referentiel) -> Vec<i64> {
        let relances = referentiel.relances(JOUR);
        relances.iter().map(|r| r.dans_jours).collect()
    }

    #[test]
    fn l_echeance_suit_le_dernier_echange() -> Essai {
        let (mut referentiel, alix) = suivie(30)?;
        let sans_echange = echeance(&referentiel);
        referentiel.noter_echange(alix, Some(JOUR - 40))?;
        let en_retard = echeance(&referentiel);
        referentiel.noter_echange(alix, Some(JOUR))?;

        assert_eq!(
            [sans_echange, en_retard, echeance(&referentiel)],
            [[0], [-10], [30]]
        );
        Ok(())
    }

    #[test]
    fn un_report_retarde_et_tombe_au_prochain_echange() -> Essai {
        let (mut referentiel, alix) = suivie(7)?;
        referentiel.noter_echange(alix, Some(JOUR - 10))?;
        referentiel.differer(alix, JOUR + 14)?;
        let reportee = echeance(&referentiel);
        referentiel.noter_echange(alix, Some(JOUR))?;

        assert_eq!([reportee, echeance(&referentiel)], [[14], [7]]);
        Ok(())
    }

    #[test]
    fn un_report_ne_rapproche_jamais_l_echeance() -> Essai {
        let (mut referentiel, alix) = suivie(90)?;
        referentiel.noter_echange(alix, Some(JOUR))?;
        referentiel.differer(alix, JOUR + 7)?;

        assert_eq!(echeance(&referentiel), [90]);
        Ok(())
    }

    #[test]
    fn ne_plus_suivre_ne_laisse_aucune_trace() -> Essai {
        let (mut referentiel, alix) = suivie(30)?;
        referentiel.noter_echange(alix, Some(JOUR))?;
        referentiel.regler_rythme(alix, None)?;
        referentiel.noter_echange(alix, Some(JOUR))?;

        assert_eq!(referentiel.suivi(alix).cadence, Cadence::default());
        Ok(())
    }

    #[test]
    fn la_cadence_survit_a_la_base_et_a_la_corbeille() -> Essai {
        let (mut referentiel, alix) = suivie(30)?;
        referentiel.noter_echange(alix, Some(JOUR - 1))?;
        referentiel.differer(alix, JOUR + 40)?;
        let avant = referentiel.suivi(alix).cadence;
        referentiel.supprimer_fiche(alix, &[], crate::temps::Horodatage::depuis_millis(1))?;
        let pendant = referentiel.relances(JOUR).len();
        let mut stockage = crate::stockage::Stockage::en_memoire()?;
        stockage.enregistrer(&referentiel)?;
        let mut relu = stockage.charger()?;
        relu.sortir_de_la_corbeille(alix)?;

        assert_eq!((pendant, relu.suivi(alix).cadence), (0, avant));
        Ok(())
    }

    #[test]
    fn un_echange_recent_efface_le_report_de_l_autre_fiche() -> Essai {
        let (mut referentiel, absorbee) = suivie(7)?;
        let reunie = referentiel.ajouter(Fiche::nouvelle());
        referentiel.regler_rythme(reunie, Some(7))?;
        referentiel.noter_echange(reunie, Some(JOUR))?;
        referentiel.differer(absorbee, JOUR + 30)?;

        referentiel.rediriger_fiche(absorbee, reunie);

        assert_eq!(referentiel.suivi(reunie).cadence.reporte_au, None);
        Ok(())
    }

    #[test]
    fn on_ne_se_recontacte_pas_soi_meme() -> Essai {
        let (mut referentiel, alix) = suivie(7)?;
        referentiel.designer_moi(Some(alix))?;

        assert!(referentiel.relances(JOUR).is_empty());
        Ok(())
    }

    #[test]
    fn deux_fiches_reunies_gardent_l_echange_le_plus_recent() -> Essai {
        let (mut referentiel, absorbee) = suivie(30)?;
        let reunie = referentiel.ajouter(Fiche::nouvelle());
        referentiel.regler_rythme(reunie, Some(7))?;
        referentiel.noter_echange(reunie, Some(JOUR - 5))?;
        referentiel.noter_echange(absorbee, Some(JOUR - 2))?;

        referentiel.rediriger_fiche(absorbee, reunie);

        let cadence = referentiel.suivi(reunie).cadence;
        assert_eq!((cadence.rythme, cadence.dernier), (Some(7), Some(JOUR - 2)));
        Ok(())
    }
}
