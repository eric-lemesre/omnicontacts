use super::*;
use crate::fiche::Lien;
use crate::identifiants::SourceId;
use crate::relations::TypeRelation;
use crate::synchronisation::{CopieDistante, Ecriture};
use crate::vcard::Version;

type Resultat = Result<(), Box<dyn std::error::Error>>;

fn date(millis: i64) -> Horodatage {
    Horodatage::depuis_millis(millis)
}

fn copie(uid: &str, nom: &str) -> CopieDistante {
    CopieDistante {
        uid: uid.to_owned(),
        etag: Some("1".to_owned()),
        contenu: format!("BEGIN:VCARD\r\nVERSION:3.0\r\nUID:{uid}\r\nFN:{nom}\r\nEND:VCARD\r\n"),
    }
}

/// Référentiel d'une source bidirectionnelle et d'une fiche qui en vient.
fn importe() -> Result<(Referentiel, SourceId, FicheId), Box<dyn std::error::Error>> {
    let mut referentiel = Referentiel::new();
    let source = referentiel.sources_mut().ajouter("Carnet", Version::V3);
    referentiel.synchroniser(source, &[copie("a", "Alix")], date(1))?;
    let id = referentiel.fiches().next().ok_or("fiche attendue")?.id();
    Ok((referentiel, source, id))
}

fn nommee(referentiel: &mut Referentiel, nom: &str) -> Result<FicheId, Box<dyn std::error::Error>> {
    let mut fiche = Fiche::nouvelle();
    fiche.modifier(Champ::NomAffiche, &[nom], date(1))?;
    Ok(referentiel.ajouter(fiche))
}

mod garde {
    use super::*;

    // [utest->req~corbeille-de-trente-jours~1]
    #[test]
    fn une_fiche_s_efface_a_trente_jours_revolus_et_pas_avant() -> Resultat {
        let (mut referentiel, _, id) = importe()?;
        referentiel.supprimer_fiche(id, &[], date(10))?;

        let effacees = [
            referentiel.purger_corbeille(date(9 + DUREE)),
            referentiel.purger_corbeille(date(10 + DUREE)),
        ];

        assert_eq!(effacees, [0, 1]);
        Ok(())
    }

    // [utest->req~corbeille-de-trente-jours~1]
    #[test]
    fn une_suppression_propagee_depuis_une_source_passe_par_la_corbeille() -> Resultat {
        let (mut referentiel, source, id) = importe()?;

        referentiel.propager_suppression(id, source, date(5));

        assert_eq!(referentiel.corbeille().len(), 1);
        Ok(())
    }

    // [utest->req~corbeille-de-trente-jours~1]
    #[test]
    fn vider_la_corbeille_n_annule_pas_la_suppression_sur_la_source() -> Resultat {
        let (mut referentiel, source, id) = importe()?;
        referentiel.supprimer_fiche(id, &[source], date(5))?;

        referentiel.vider_corbeille();

        assert!(referentiel.corbeille().is_empty());
        assert_eq!(referentiel.suppressions_en_attente(source).count(), 1);
        Ok(())
    }
}

mod retour {
    use super::*;

    // [utest->req~restauration-d-une-fiche~1]
    #[test]
    fn avant_la_synchronisation_la_suppression_est_annulee() -> Resultat {
        let (mut referentiel, source, id) = importe()?;
        let avant = referentiel.clone();
        referentiel.supprimer_fiche(id, &[source], date(5))?;

        referentiel.sortir_de_la_corbeille(id)?;

        assert_eq!(referentiel, avant);
        Ok(())
    }

    // [utest->req~restauration-d-une-fiche~1]
    #[test]
    fn une_copie_laissee_sur_la_source_se_relie_sans_doublon() -> Resultat {
        let (mut referentiel, source, id) = importe()?;
        referentiel.supprimer_fiche(id, &[], date(5))?;

        referentiel.sortir_de_la_corbeille(id)?;
        let rapport = referentiel.synchroniser(source, &[copie("a", "Alix")], date(6))?;

        assert!(rapport.ecritures.is_empty());
        assert_eq!(referentiel.fiches().count(), 1);
        Ok(())
    }

    // [utest->req~restauration-d-une-fiche~1]
    #[test]
    fn une_copie_deja_supprimee_est_recreee_sur_sa_source() -> Resultat {
        let (mut referentiel, source, id) = importe()?;
        referentiel.supprimer_fiche(id, &[source], date(5))?;
        referentiel.synchroniser(source, &[copie("a", "Alix")], date(6))?;

        referentiel.sortir_de_la_corbeille(id)?;
        let rapport = referentiel.synchroniser(source, &[], date(7))?;

        assert!(
            matches!(&rapport.ecritures[..], [Ecriture::Carte { uid, contenu }] if uid == "a" && contenu.contains("FN:Alix")),
            "{:?}",
            rapport.ecritures
        );
        Ok(())
    }

    // [utest->req~restauration-d-une-fiche~1]
    #[test]
    fn une_copie_reprise_par_une_autre_fiche_lui_reste() -> Resultat {
        let (mut referentiel, source, id) = importe()?;
        referentiel.supprimer_fiche(id, &[source], date(5))?;
        let mut autre = Fiche::nouvelle();
        autre.lier(Lien::new(source, "a"));
        referentiel.ajouter(autre);

        referentiel.sortir_de_la_corbeille(id)?;

        assert!(
            referentiel
                .fiche(id)
                .is_some_and(|f| f.lien(source).is_none())
        );
        Ok(())
    }

    // [utest->req~restauration-d-une-fiche~1]
    #[test]
    fn deux_fiches_liees_retrouvent_leurs_relations_dans_les_deux_ordres() -> Resultat {
        for inverse in [false, true] {
            let mut referentiel = Referentiel::new();
            let alix = nommee(&mut referentiel, "Alix")?;
            let camille = nommee(&mut referentiel, "Camille")?;
            referentiel.lier(alix, TypeRelation::Conjoint, camille, date(2))?;
            referentiel.designer_moi(Some(alix))?;
            let avant = referentiel.clone();
            referentiel.supprimer_fiche(alix, &[], date(3))?;
            referentiel.supprimer_fiche(camille, &[], date(4))?;

            let ordre = if inverse {
                [camille, alix]
            } else {
                [alix, camille]
            };
            for id in ordre {
                referentiel.sortir_de_la_corbeille(id)?;
            }

            assert_eq!(referentiel, avant, "ordre inverse : {inverse}");
        }
        Ok(())
    }

    #[test]
    fn une_fiche_absente_est_refusee() {
        let id = Fiche::nouvelle().id();

        let refus = Referentiel::new().sortir_de_la_corbeille(id);

        assert_eq!(refus, Err(AbsenteDeLaCorbeille(id)));
    }
}
