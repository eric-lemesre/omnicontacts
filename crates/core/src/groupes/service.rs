//! Groupes qu'un service tient à jour : ce qu'il ajoute ou retire se reporte
//! ici, sans défaire ce que l'utilisateur a changé dans l'application.
// [impl->req~groupes-suivis~1]

use std::collections::BTreeSet;

use crate::champ::Champ;
use crate::groupes::ErreurGroupe;
use crate::groupes::reprise::ContactRange;
use crate::identifiants::FicheId;
use crate::referentiel::Referentiel;
use crate::temps::Horodatage;

/// Ce qu'a changé une relecture.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Default)]
pub struct BilanGroupes {
    /// Contacts rangés dans un groupe.
    pub ajoutes: usize,
    /// Contacts sortis d'un groupe.
    pub retires: usize,
}

impl Referentiel {
    /// Reporte les groupes que porte aujourd'hui un service, d'après ceux
    /// qu'il portait à la relecture précédente : seul ce qui a changé chez
    /// lui change ici.
    ///
    /// Un contact que la relecture ne reconnaît pas garde ses groupes, comme
    /// ceux des groupes `ecartes`. Un groupe supprimé ou renommé dans
    /// l'application n'y est pas recréé.
    ///
    /// # Errors
    ///
    /// [`ErreurGroupe`] si une fiche disparaît en chemin ; aucune ne le peut
    /// pendant l'appel.
    pub fn suivre_groupes(
        &mut self,
        service: &str,
        contacts: &[ContactRange],
        ecartes: &BTreeSet<String>,
        date: Horodatage,
    ) -> Result<BilanGroupes, ErreurGroupe> {
        let avant = self.groupes_recus.remove(service).unwrap_or_default();
        let presents: BTreeSet<String> = self.groupes().into_iter().collect();
        let deja_recus = avant.iter().map(|(groupe, _)| groupe.clone());
        let lus = self.reconnaitre(contacts, deja_recus.chain(presents.iter().cloned()));
        let mut bilan = BilanGroupes::default();
        let mut maintenant = BTreeSet::new();
        for (groupe, lu) in &lus.groupes {
            if ecartes.contains(groupe) {
                continue;
            }
            let ote_ici = !presents.contains(groupe)
                && avant
                    .iter()
                    .any(|(g, fiche)| g == groupe && self.fiche(*fiche).is_some());
            if !ote_ici {
                let nouvelles: BTreeSet<FicheId> = lu
                    .fiches
                    .iter()
                    .copied()
                    .filter(|fiche| !avant.contains(&(groupe.clone(), *fiche)))
                    .collect();
                bilan.ajoutes += self.joindre_au_groupe(groupe, &nouvelles, date)?;
            }
            maintenant.extend(lu.fiches.iter().map(|fiche| (groupe.clone(), *fiche)));
        }
        for (groupe, fiche) in avant {
            if ecartes.contains(&groupe) || maintenant.contains(&(groupe.clone(), fiche)) {
                continue;
            }
            if !lus.reconnues.contains(&fiche) {
                maintenant.insert((groupe, fiche));
                continue;
            }
            let ailleurs = self
                .groupes_recus
                .values()
                .any(|recus| recus.contains(&(groupe.clone(), fiche)));
            if !ailleurs && self.quitter_groupe(fiche, &groupe) {
                bilan.retires += 1;
            }
        }
        self.groupes_recus.insert(service.to_owned(), maintenant);
        Ok(bilan)
    }

    /// Cesse de suivre un service : les contacts gardent leurs groupes.
    pub fn oublier_groupes(&mut self, service: &str) {
        self.groupes_recus.remove(service);
    }

    /// Sort une fiche d'un groupe ; vrai si elle y était.
    fn quitter_groupe(&mut self, fiche: FicheId, groupe: &str) -> bool {
        let Some(fiche) = self.fiches.get_mut(&fiche) else {
            return false;
        };
        let siens = fiche.valeurs(Champ::Groupes);
        let restants: Vec<_> = siens
            .iter()
            .filter(|v| v.texte != groupe)
            .cloned()
            .collect();
        let y_etait = restants.len() < siens.len();
        if y_etait {
            fiche.definir_multivalue(Champ::Groupes, restants);
        }
        y_etait
    }
}

#[cfg(test)]
mod tests {
    // [utest->req~groupes-suivis~1]
    use super::*;
    use crate::fiche::Fiche;

    type Essai = Result<(), Box<dyn std::error::Error>>;

    fn date() -> Horodatage {
        Horodatage::depuis_millis(1)
    }

    fn contact(nom: &str, groupes: &[&str]) -> ContactRange {
        ContactRange {
            nom: Some(nom.to_owned()),
            moyens: Vec::new(),
            groupes: groupes.iter().map(|g| (*g).to_owned()).collect(),
        }
    }

    struct Banc {
        referentiel: Referentiel,
        alice: FicheId,
    }

    impl Banc {
        /// Alice et Bruno, que le service range tous deux dans « Chorale ».
        fn nouveau() -> Result<Self, Box<dyn std::error::Error>> {
            let mut referentiel = Referentiel::new();
            let mut ids = Vec::new();
            for nom in ["Alice Martin", "Bruno Petit"] {
                let mut fiche = Fiche::nouvelle();
                fiche.modifier(Champ::NomAffiche, &[nom], date())?;
                ids.push(fiche.id());
                referentiel.ajouter(fiche);
            }
            let mut banc = Self {
                referentiel,
                alice: *ids.first().ok_or("aucune fiche")?,
            };
            banc.relire(&[
                contact("Alice Martin", &["Chorale"]),
                contact("Petit Bruno", &["Chorale"]),
            ])?;
            Ok(banc)
        }

        fn relire(&mut self, contacts: &[ContactRange]) -> Result<BilanGroupes, ErreurGroupe> {
            self.referentiel
                .suivre_groupes("google", contacts, &BTreeSet::new(), date())
        }

        fn d_alice(&self) -> Vec<String> {
            self.referentiel.groupes_de(self.alice)
        }
    }

    #[test]
    fn un_contact_ajoute_puis_retire_chez_le_service_suit_ici() -> Essai {
        let mut banc = Banc::nouveau()?;
        let ajout = banc.relire(&[
            contact("Alice Martin", &["Chorale", "Voisins"]),
            contact("Bruno Petit", &["Chorale"]),
        ])?;
        let ranges = banc.d_alice();
        let retrait = banc.relire(&[
            contact("Alice Martin", &["Voisins"]),
            contact("Bruno Petit", &["Chorale"]),
        ])?;
        assert_eq!((ajout.ajoutes, ajout.retires), (1, 0));
        assert_eq!(ranges, ["Chorale", "Voisins"]);
        assert_eq!((retrait.ajoutes, retrait.retires), (0, 1));
        assert_eq!(banc.d_alice(), ["Voisins"]);
        Ok(())
    }

    #[test]
    fn un_retrait_fait_ici_n_est_pas_defait_par_la_relecture() -> Essai {
        let mut banc = Banc::nouveau()?;
        banc.referentiel.ranger(banc.alice, &["Famille"], date())?;
        let bilan = banc.relire(&[
            contact("Alice Martin", &["Chorale"]),
            contact("Bruno Petit", &["Chorale"]),
        ])?;
        assert_eq!(bilan, BilanGroupes::default());
        assert_eq!(banc.d_alice(), ["Famille"]);
        Ok(())
    }

    #[test]
    fn un_contact_absent_de_la_relecture_garde_ses_groupes() -> Essai {
        let mut banc = Banc::nouveau()?;
        assert_eq!(banc.relire(&[])?, BilanGroupes::default());
        assert_eq!(banc.d_alice(), ["Chorale"]);
        Ok(())
    }

    #[test]
    fn un_groupe_supprime_ou_renomme_ici_n_est_pas_recree() -> Essai {
        for renommer in [false, true] {
            let mut banc = Banc::nouveau()?;
            if renommer {
                banc.referentiel
                    .renommer_groupe("Chorale", "Chœur", date())?;
            } else {
                banc.referentiel.supprimer_groupe("Chorale");
            }
            banc.relire(&[
                contact("Alice Martin", &["chorale"]),
                contact("Bruno Petit", &["chorale"]),
            ])?;
            let plies: Vec<String> = banc.referentiel.groupes();
            assert!(
                !plies.iter().any(|g| g.to_lowercase() == "chorale"),
                "{plies:?}"
            );
        }
        Ok(())
    }

    #[test]
    fn un_groupe_tenu_par_deux_services_ne_se_quitte_qu_au_second_retrait() -> Essai {
        let mut banc = Banc::nouveau()?;
        let range = [contact("Alice Martin", &["Chorale"])];
        let sorti = [contact("Alice Martin", &[])];
        banc.referentiel
            .suivre_groupes("murena", &range, &BTreeSet::new(), date())?;
        assert_eq!(banc.relire(&sorti)?.retires, 0);
        let second = banc
            .referentiel
            .suivre_groupes("murena", &sorti, &BTreeSet::new(), date())?;
        assert_eq!((second.retires, banc.d_alice()), (1, Vec::new()));
        Ok(())
    }

    #[test]
    fn un_groupe_ecarte_ou_un_service_oublie_laisse_les_fiches_rangees() -> Essai {
        let mut banc = Banc::nouveau()?;
        let ecartes = BTreeSet::from(["Chorale".to_owned()]);
        let sorti = [contact("Alice Martin", &["Voisins"])];
        banc.referentiel
            .suivre_groupes("google", &sorti, &ecartes, date())?;
        banc.referentiel.oublier_groupes("google");
        assert_eq!(banc.d_alice(), ["Chorale", "Voisins"]);
        Ok(())
    }
}
