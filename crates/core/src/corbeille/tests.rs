use super::*;
use crate::fiche::Lien;
use crate::identifiants::SourceId;
use crate::reglages::{Direction, Reglages, Suppressions};
use crate::relations::TypeRelation;
use crate::stockage::Stockage;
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

        let nom = |r: &Referentiel| r.fiche(id).map(|f| f.valeurs(Champ::NomAffiche).to_vec());
        assert_eq!(nom(&referentiel), nom(&avant));
        assert_eq!(referentiel.suppressions_en_attente(source).count(), 0);
        Ok(())
    }

    // [utest->req~restauration-d-une-fiche~1]
    #[test]
    fn une_copie_laissee_sur_la_source_se_relie_sans_doublon() -> Resultat {
        let (mut referentiel, source, id) = importe()?;
        referentiel.supprimer_fiche(id, &[], date(5))?;

        referentiel.sortir_de_la_corbeille(id)?;
        referentiel.synchroniser(source, &[copie("a", "Alix")], date(6))?;

        assert_eq!(referentiel.fiches().count(), 1);
        assert_eq!(referentiel.ouvertes().count(), 0);
        Ok(())
    }

    fn regler(referentiel: &mut Referentiel, source: SourceId, reglages: Reglages) -> Resultat {
        Ok(referentiel.sources_mut().regler(source, reglages)?)
    }

    // [utest->req~restauration-d-une-fiche~1]
    #[test]
    fn une_copie_laissee_puis_disparue_ne_resupprime_pas_la_fiche() -> Resultat {
        let (mut referentiel, source, id) = importe()?;
        let reglages = Reglages {
            suppressions: Suppressions::Propager,
            ..Reglages::default()
        };
        regler(&mut referentiel, source, reglages)?;
        referentiel.supprimer_fiche(id, &[], date(5))?;

        referentiel.sortir_de_la_corbeille(id)?;
        referentiel.synchroniser(source, &[], date(6))?;

        assert!(referentiel.fiche(id).is_some());
        Ok(())
    }

    // [utest->req~restauration-d-une-fiche~1]
    #[test]
    fn une_source_en_lecture_seule_ne_reimporte_pas_la_fiche_en_double() -> Resultat {
        let (mut referentiel, source, id) = importe()?;
        let reglages = Reglages {
            direction: Direction::LectureSeule,
            ..Reglages::default()
        };
        regler(&mut referentiel, source, reglages)?;
        referentiel.propager_suppression(id, SourceId::nouveau(), date(5));

        referentiel.sortir_de_la_corbeille(id)?;
        referentiel.synchroniser(source, &[copie("a", "Alix Martin")], date(6))?;

        assert_eq!(referentiel.fiches().count(), 1);
        Ok(())
    }

    // [utest->req~restauration-d-une-fiche~1]
    #[test]
    fn une_suppression_refusee_apres_la_restauration_n_est_pas_reprogrammee() -> Resultat {
        let (mut referentiel, source, id) = importe()?;
        referentiel.supprimer_fiche(id, &[source], date(5))?;
        referentiel.synchroniser(source, &[copie("a", "Alix")], date(6))?;
        referentiel.sortir_de_la_corbeille(id)?;

        referentiel.reprogrammer_suppression(source, "a");

        assert_eq!(referentiel.suppressions_en_attente(source).count(), 0);
        Ok(())
    }

    // [utest->req~restauration-d-une-fiche~1]
    #[test]
    fn une_relation_reliee_a_la_main_revient_apres_reouverture() -> Resultat {
        let mut referentiel = Referentiel::new();
        let source = referentiel.sources_mut().ajouter("Carnet", Version::V4);
        let contenu = [
            "BEGIN:VCARD",
            "VERSION:4.0",
            "UID:a",
            "FN:Alix",
            "RELATED;TYPE=friend;VALUE=text:Dominique",
            "END:VCARD",
            "",
        ];
        let lue = CopieDistante {
            contenu: contenu.join("\r\n"),
            ..copie("a", "Alix")
        };
        referentiel.synchroniser(source, &[lue], date(1))?;
        let alix = referentiel.fiches().next().ok_or("fiche attendue")?.id();
        let camille = nommee(&mut referentiel, "Camille Exemple")?;
        let vues = referentiel.relations_sans_fiche(alix);
        let relation = vues.first().ok_or("relation attendue")?;
        referentiel.relier(alix, relation, camille, date(2))?;
        let avant = referentiel.clone();
        referentiel.supprimer_fiche(camille, &[], date(3))?;
        let mut stockage = Stockage::en_memoire()?;
        stockage.enregistrer(&referentiel)?;
        let mut relu = stockage.charger()?;

        relu.sortir_de_la_corbeille(camille)?;

        assert_eq!(relu, avant);
        Ok(())
    }

    // [utest->req~restauration-d-une-fiche~1]
    #[test]
    fn un_groupe_renomme_entre_temps_garde_son_nouveau_nom() -> Resultat {
        let mut referentiel = Referentiel::new();
        let alix = nommee(&mut referentiel, "Alix")?;
        referentiel.creer_groupe("Amis")?;
        referentiel.ranger(alix, &["Amis"], date(1))?;
        referentiel.supprimer_fiche(alix, &[], date(2))?;
        referentiel.renommer_groupe("Amis", "Copains", date(3))?;

        referentiel.sortir_de_la_corbeille(alix)?;

        assert_eq!(referentiel.groupes().len(), 1);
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
