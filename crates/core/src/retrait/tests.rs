use super::*;
use crate::champ::Champ;
use crate::decisions::{IssueDoublon, Resolution};
use crate::reglages::{Autorite, Direction, Reglages};
use crate::stockage::Stockage;
use crate::synchronisation::{CopieDistante, Ecriture, Rapport};
use crate::temps::Horodatage;
use crate::vcard::Version;

type Resultat = Result<(), Box<dyn std::error::Error>>;

fn date(millis: i64) -> Horodatage {
    Horodatage::depuis_millis(millis)
}

/// Copie d'une vCard portant les lignes données.
fn copie(version: &str, uid: &str, lignes: &[&str]) -> CopieDistante {
    CopieDistante {
        uid: uid.to_owned(),
        etag: Some(format!("etag-{uid}")),
        contenu: format!(
            "BEGIN:VCARD\r\nVERSION:{version}\r\nUID:{uid}\r\n{}\r\nEND:VCARD\r\n",
            lignes.join("\r\n")
        ),
    }
}

const CAMILLE: [&str; 5] = [
    "FN:Camille Exemple",
    "N:Exemple;Camille;;;",
    "TEL:0639980001",
    "PHOTO;ENCODING=b;TYPE=PNG:aW1hZ2U=",
    "X-PROPRIETAIRE:garde",
];
const DOMINIQUE: [&str; 3] = [
    "FN:Dominique Fictif",
    "N:Fictif;Dominique;;;",
    "TEL:0639980002",
];

/// Deux sources : Camille et Dominique dans la première, la seconde vide.
struct Monde {
    referentiel: Referentiel,
    depart: SourceId,
    arrivee: SourceId,
}

impl Monde {
    fn nouveau(version_arrivee: Version) -> Result<Self, Box<dyn std::error::Error>> {
        let mut referentiel = Referentiel::new();
        let depart = referentiel.sources_mut().ajouter("Nextcloud", Version::V3);
        let arrivee = referentiel.sources_mut().ajouter("Murena", version_arrivee);
        referentiel.synchroniser(
            depart,
            &[copie("3.0", "a", &CAMILLE), copie("3.0", "b", &DOMINIQUE)],
            date(1),
        )?;
        Ok(Self {
            referentiel,
            depart,
            arrivee,
        })
    }

    fn fiche(&self, nom: &str) -> Result<FicheId, String> {
        self.referentiel
            .fiches()
            .find(|f| f.textes(Champ::NomAffiche) == [nom])
            .map(Fiche::id)
            .ok_or_else(|| format!("aucune fiche {nom}"))
    }

    /// Retire la source de départ, avec un sort commun et des exceptions.
    fn retirer(&mut self, commun: Sort, exceptions: &[(FicheId, Sort)]) -> Resultat {
        let mut sorts: BTreeMap<FicheId, Sort> = self
            .referentiel
            .apercu_retrait(self.depart)?
            .seules
            .into_iter()
            .map(|id| (id, commun))
            .collect();
        sorts.extend(exceptions.iter().copied());
        self.referentiel
            .retirer_source(self.depart, &sorts, Horodatage::depuis_millis(9))?;
        Ok(())
    }

    fn synchroniser_arrivee(
        &mut self,
        copies: &[CopieDistante],
    ) -> Result<Rapport, Box<dyn std::error::Error>> {
        Ok(self
            .referentiel
            .synchroniser(self.arrivee, copies, date(5))?)
    }
}

fn cartes(rapport: &Rapport) -> Vec<&str> {
    rapport
        .ecritures
        .iter()
        .filter_map(|e| match e {
            Ecriture::Carte { contenu, .. } => Some(contenu.as_str()),
            Ecriture::Suppression { .. } => None,
        })
        .collect()
}

mod apercu {
    use super::*;

    // [utest->req~retrait-d-une-source~1]
    #[test]
    fn une_fiche_liee_a_une_autre_source_n_est_pas_a_trancher() -> Resultat {
        let mut monde = Monde::nouveau(Version::V3)?;
        monde.synchroniser_arrivee(&[copie("3.0", "z", &CAMILLE)])?;

        let apercu = monde.referentiel.apercu_retrait(monde.depart)?;

        assert_eq!(
            (apercu.seules, apercu.partagees),
            (vec![monde.fiche("Dominique Fictif")?], 1)
        );
        Ok(())
    }

    #[test]
    fn une_source_en_lecture_seule_n_est_pas_offerte_a_l_arrivee() -> Resultat {
        let mut monde = Monde::nouveau(Version::V3)?;
        monde.referentiel.ajouter_source_import("Carte SIM")?;

        let apercu = monde.referentiel.apercu_retrait(monde.depart)?;

        assert_eq!(apercu.arrivees, [monde.arrivee]);
        Ok(())
    }
}

mod garder {
    use super::*;

    // [utest->req~retrait-d-une-source~1]
    #[test]
    fn les_fiches_gardees_subsistent_sans_lien() -> Resultat {
        let mut monde = Monde::nouveau(Version::V3)?;

        monde.retirer(Sort::Garder, &[])?;

        let liens: Vec<usize> = monde
            .referentiel
            .fiches()
            .map(|f| f.liens().count())
            .collect();
        assert_eq!(liens, [0, 0]);
        Ok(())
    }

    #[test]
    fn une_fiche_gardee_n_est_ecrite_dans_aucune_autre_source() -> Resultat {
        let mut monde = Monde::nouveau(Version::V3)?;
        monde.retirer(Sort::Garder, &[])?;

        let rapport = monde.synchroniser_arrivee(&[])?;

        assert!(rapport.ecritures.is_empty(), "{:?}", rapport.ecritures);
        Ok(())
    }
}

mod retirer {
    use super::*;

    // [utest->req~retrait-d-une-source~1]
    #[test]
    fn les_fiches_retirees_quittent_le_referentiel_sans_suppression_programmee() -> Resultat {
        let mut monde = Monde::nouveau(Version::V3)?;

        monde.retirer(Sort::Retirer, &[])?;

        assert_eq!(
            (
                monde.referentiel.fiches().count(),
                monde.referentiel.a_supprimer.len()
            ),
            (0, 0)
        );
        Ok(())
    }

    // [utest->req~retrait-d-une-source~1]
    #[test]
    fn une_fiche_partagee_reste_liee_a_l_autre_source() -> Resultat {
        let mut monde = Monde::nouveau(Version::V3)?;
        monde.synchroniser_arrivee(&[copie("3.0", "z", &CAMILLE)])?;
        let camille = monde.fiche("Camille Exemple")?;

        // Même un sort donné par erreur ne l'atteint pas.
        monde.retirer(Sort::Retirer, &[(camille, Sort::Retirer)])?;

        let liens: Vec<SourceId> = monde
            .referentiel
            .fiches()
            .flat_map(|f| f.liens().map(|l| l.source).collect::<Vec<_>>())
            .collect();
        assert_eq!(liens, [monde.arrivee]);
        Ok(())
    }

    #[test]
    fn un_doublon_soumis_contre_une_fiche_retiree_est_clos() -> Resultat {
        let mut monde = Monde::nouveau(Version::V3)?;
        monde.synchroniser_arrivee(&[copie("3.0", "z", &["FN:Autre Nom", "TEL:0639980001"])])?;
        let ouvertes_avant = monde.referentiel.ouvertes().count();

        monde.retirer(Sort::Retirer, &[])?;

        assert_eq!(
            (ouvertes_avant, monde.referentiel.ouvertes().count()),
            (1, 0)
        );
        Ok(())
    }
}

mod affecter {
    use super::*;

    // [utest->req~retrait-d-une-source~1]
    #[test]
    fn une_fiche_affectee_est_creee_a_l_arrivee_avec_ses_proprietes_inconnues() -> Resultat {
        let mut monde = Monde::nouveau(Version::V3)?;
        let (camille, arrivee) = (monde.fiche("Camille Exemple")?, monde.arrivee);
        monde.retirer(Sort::Garder, &[(camille, Sort::Affecter(arrivee))])?;

        let rapport = monde.synchroniser_arrivee(&[])?;

        assert_eq!(
            cartes(&rapport),
            [format!(
                "BEGIN:VCARD\r\nVERSION:3.0\r\nUID:{camille}\r\n\
                 PHOTO;ENCODING=b;TYPE=PNG:aW1hZ2U=\r\nX-PROPRIETAIRE:garde\r\n\
                 FN:Camille Exemple\r\nN:Exemple;Camille;;;\r\nTEL:0639980001\r\n\
                 END:VCARD\r\n"
            )]
        );
        Ok(())
    }

    // [utest->req~type-personnalise~1]
    #[test]
    fn un_libelle_personnalise_suit_la_fiche_affectee() -> Resultat {
        let mut monde = Monde::nouveau(Version::V3)?;
        let (camille, arrivee) = (monde.fiche("Camille Exemple")?, monde.arrivee);
        let mut lignes = CAMILLE.to_vec();
        lignes.push("item1.URL:https://exemple.org");
        lignes.push("item1.X-ABLabel:Blog");
        monde.referentiel.synchroniser(
            monde.depart,
            &[copie("3.0", "a", &lignes), copie("3.0", "b", &DOMINIQUE)],
            date(2),
        )?;
        monde.retirer(Sort::Retirer, &[(camille, Sort::Affecter(arrivee))])?;

        let ecrites = cartes(&monde.synchroniser_arrivee(&[])?).join("");

        assert_eq!(
            (
                ecrites.matches("X-ABLabel:Blog").count()
                    + ecrites.matches("X-ABLABEL:Blog").count(),
                ecrites.contains(".URL:https://exemple.org")
            ),
            (1, true),
            "{ecrites}"
        );
        Ok(())
    }

    #[test]
    fn la_photo_change_d_ecriture_vers_une_source_en_vcard_4() -> Resultat {
        let mut monde = Monde::nouveau(Version::V4)?;
        let arrivee = monde.arrivee;
        monde.retirer(Sort::Affecter(arrivee), &[])?;

        let rapport = monde.synchroniser_arrivee(&[])?;

        assert!(
            cartes(&rapport)
                .iter()
                .any(|c| c.contains("PHOTO:data:image/png;base64,aW1hZ2U=\r\n")),
            "{rapport:?}"
        );
        Ok(())
    }

    #[test]
    fn une_fiche_affectee_puis_creee_n_est_pas_reecrite() -> Resultat {
        let mut monde = Monde::nouveau(Version::V3)?;
        let arrivee = monde.arrivee;
        monde.retirer(Sort::Affecter(arrivee), &[])?;
        let creees: Vec<CopieDistante> = monde
            .synchroniser_arrivee(&[])?
            .ecritures
            .into_iter()
            .filter_map(|e| match e {
                Ecriture::Carte { uid, contenu } => Some(CopieDistante {
                    uid,
                    etag: None,
                    contenu,
                }),
                Ecriture::Suppression { .. } => None,
            })
            .collect();

        let rapport = monde.synchroniser_arrivee(&creees)?;

        assert_eq!(
            (
                creees.len(),
                rapport.ecritures.len(),
                rapport.decisions.len()
            ),
            (2, 0, 0)
        );
        Ok(())
    }

    // [utest->req~retrait-d-une-source~1]
    #[test]
    fn une_fiche_deja_presente_a_l_arrivee_s_y_rattache_sans_doublon() -> Resultat {
        let mut monde = Monde::nouveau(Version::V3)?;
        let (camille, arrivee) = (monde.fiche("Camille Exemple")?, monde.arrivee);
        monde.retirer(Sort::Retirer, &[(camille, Sort::Affecter(arrivee))])?;

        let rapport = monde.synchroniser_arrivee(&[copie(
            "3.0",
            "deja-la",
            &[
                "FN:Camille Exemple",
                "N:Exemple;Camille;;;",
                "TEL:0639980001",
            ],
        )])?;

        let uids: Vec<String> = monde
            .referentiel
            .fiches()
            .filter_map(|f| f.lien(arrivee).map(|l| l.uid.clone()))
            .collect();
        assert_eq!(
            (uids, rapport.decisions.len(), rapport.ecritures.len()),
            (vec!["deja-la".to_owned()], 0, 0)
        );
        Ok(())
    }

    #[test]
    fn un_doublon_probable_se_tranche_avant_toute_creation() -> Resultat {
        let mut monde = Monde::nouveau(Version::V3)?;
        let dominique = monde.fiche("Dominique Fictif")?;
        let arrivee = monde.arrivee;
        monde.retirer(Sort::Retirer, &[(dominique, Sort::Affecter(arrivee))])?;
        let presente = copie("3.0", "z", &["FN:Dominique Fictif", "TEL:+33639980009"]);

        let rapport = monde.synchroniser_arrivee(&[presente])?;
        assert_eq!((cartes(&rapport).len(), rapport.decisions.len()), (0, 1));

        let decision = *rapport.decisions.first().ok_or("décision attendue")?;
        monde.referentiel.resoudre(
            decision,
            Resolution::Doublon(IssueDoublon::Fusionner),
            date(4),
        )?;
        let uid = monde
            .referentiel
            .fiche(dominique)
            .and_then(|f| f.lien(arrivee))
            .map(|l| l.uid.clone());
        assert_eq!(uid.as_deref(), Some("z"));
        Ok(())
    }

    #[test]
    fn une_creation_refusee_repart_au_tour_suivant() -> Resultat {
        let mut monde = Monde::nouveau(Version::V3)?;
        let (camille, arrivee) = (monde.fiche("Camille Exemple")?, monde.arrivee);
        monde.retirer(Sort::Retirer, &[(camille, Sort::Affecter(arrivee))])?;
        let rapport = monde.synchroniser_arrivee(&[])?;
        monde
            .referentiel
            .annuler_ecriture(&rapport, &camille.to_string());

        let suivant = monde.synchroniser_arrivee(&[])?;

        assert_eq!(cartes(&suivant).len(), 1);
        Ok(())
    }

    #[test]
    fn une_affectation_en_attente_survit_au_stockage() -> Resultat {
        let mut monde = Monde::nouveau(Version::V3)?;
        let arrivee = monde.arrivee;
        monde.retirer(Sort::Affecter(arrivee), &[])?;
        let mut stockage = Stockage::en_memoire()?;

        stockage.enregistrer(&monde.referentiel)?;
        monde.referentiel = stockage.charger()?;

        assert_eq!(cartes(&monde.synchroniser_arrivee(&[])?).len(), 2);
        Ok(())
    }
}

mod ensemble {
    use super::*;

    // [utest->req~retrait-d-une-source~1]
    #[test]
    fn une_exception_recoit_son_propre_sort() -> Resultat {
        let mut monde = Monde::nouveau(Version::V3)?;
        let dominique = monde.fiche("Dominique Fictif")?;
        let arrivee = monde.arrivee;

        monde.retirer(Sort::Affecter(arrivee), &[(dominique, Sort::Retirer)])?;

        let restantes: Vec<(Vec<String>, bool)> = monde
            .referentiel
            .fiches()
            .map(|f| (f.textes(Champ::NomAffiche), f.lien(arrivee).is_some()))
            .collect();
        assert_eq!(restantes, [(vec!["Camille Exemple".to_owned()], true)]);
        Ok(())
    }

    #[test]
    fn le_retrait_libere_la_place_de_source_de_reference() -> Resultat {
        let mut monde = Monde::nouveau(Version::V3)?;
        let reference = Reglages {
            autorite: Autorite::CetteSource,
            ..Reglages::default()
        };
        monde.referentiel.sources_mut().regler_avec_champs(
            monde.depart,
            reference,
            &[Champ::Telephone],
        )?;

        monde.retirer(Sort::Garder, &[])?;

        let reglage = monde.referentiel.sources_mut().regler_avec_champs(
            monde.arrivee,
            reference,
            &[Champ::Telephone],
        );
        assert_eq!(reglage, Ok(()));
        Ok(())
    }

    #[test]
    fn les_decisions_de_la_source_retiree_sont_closes() -> Resultat {
        let mut monde = Monde::nouveau(Version::V3)?;
        // Carnet vidé : chaque fiche donne une décision de suppression.
        monde.referentiel.synchroniser(monde.depart, &[], date(2))?;
        let annoncees = monde.referentiel.apercu_retrait(monde.depart)?.decisions;

        monde.retirer(Sort::Garder, &[])?;

        assert_eq!((annoncees, monde.referentiel.ouvertes().count()), (2, 0));
        Ok(())
    }

    #[test]
    fn un_retrait_pendant_une_synchronisation_ne_laisse_aucun_lien() -> Resultat {
        let mut monde = Monde::nouveau(Version::V3)?;
        let camille = monde.fiche("Camille Exemple")?;
        if let Some(f) = monde.referentiel.fiche_mut(camille) {
            f.modifier(Champ::Fonction, &["Responsable"], date(2))?;
        }
        let en_cours = monde.referentiel.synchroniser(
            monde.depart,
            &[copie("3.0", "a", &CAMILLE), copie("3.0", "b", &DOMINIQUE)],
            date(3),
        )?;
        monde.retirer(Sort::Garder, &[])?;

        monde.referentiel.annuler_ecriture(&en_cours, "a");
        monde
            .referentiel
            .reprogrammer_suppression(monde.depart, "b");

        let mut stockage = Stockage::en_memoire()?;
        stockage.enregistrer(&monde.referentiel)?;
        assert_eq!(
            (cartes(&en_cours).len(), monde.referentiel.a_supprimer.len()),
            (1, 0)
        );
        Ok(())
    }
}

mod refus {
    use super::*;

    #[test]
    fn une_source_inconnue_est_refusee() {
        let inconnue = SourceId::nouveau();

        let refus = Referentiel::new().retirer_source(
            inconnue,
            &BTreeMap::new(),
            Horodatage::depuis_millis(9),
        );

        assert_eq!(refus, Err(ErreurRetrait::SourceInconnue(inconnue)));
    }

    #[test]
    fn un_contact_sans_sort_refuse_le_retrait_et_ne_change_rien() -> Resultat {
        let mut monde = Monde::nouveau(Version::V3)?;
        let avant = monde.referentiel.clone();
        let sorts = BTreeMap::from([(monde.fiche("Camille Exemple")?, Sort::Retirer)]);

        let refus =
            monde
                .referentiel
                .retirer_source(monde.depart, &sorts, Horodatage::depuis_millis(9));

        assert_eq!(
            (refus, monde.referentiel == avant),
            (Err(ErreurRetrait::ListeChangee), true)
        );
        Ok(())
    }

    #[test]
    fn une_arrivee_en_lecture_seule_est_refusee_et_ne_change_rien() -> Resultat {
        let mut monde = Monde::nouveau(Version::V3)?;
        let arrivee = monde.arrivee;
        monde.referentiel.sources_mut().regler(
            arrivee,
            Reglages {
                direction: Direction::LectureSeule,
                ..Reglages::default()
            },
        )?;
        let avant = monde.referentiel.clone();
        let sorts = avant.fiches().map(|f| (f.id(), Sort::Affecter(arrivee)));

        let refus = monde.referentiel.retirer_source(
            monde.depart,
            &sorts.collect(),
            Horodatage::depuis_millis(9),
        );

        assert_eq!(
            (refus, monde.referentiel == avant),
            (Err(ErreurRetrait::ArriveeInadmise(arrivee)), true)
        );
        Ok(())
    }
}
