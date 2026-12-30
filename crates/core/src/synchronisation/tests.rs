use super::*;
use crate::decisions::{Action, IssueSuppression, Resolution, Statut};
use crate::reglages::{Autorite, Conflits, Direction, Reglages};
use crate::vcard::Version;

type Resultat = Result<(), Box<dyn std::error::Error>>;

fn date(millis: i64) -> Horodatage {
    Horodatage::depuis_millis(millis)
}

/// Copie d'une vCard 3.0 portant les lignes données.
fn copie(uid: &str, lignes: &[&str]) -> CopieDistante {
    let mut contenu = format!("BEGIN:VCARD\r\nVERSION:3.0\r\nUID:{uid}\r\n");
    for ligne in lignes {
        contenu.push_str(ligne);
        contenu.push_str("\r\n");
    }
    contenu.push_str("END:VCARD\r\n");
    CopieDistante {
        uid: uid.to_owned(),
        etag: Some(format!("etag-{uid}-{}", lignes.len())),
        contenu,
    }
}

/// Référentiel d'une source, réglée comme demandé, et premier import de
/// ses copies.
fn importe(
    reglages: Reglages,
    copies: &[CopieDistante],
) -> Result<(Referentiel, SourceId), Box<dyn std::error::Error>> {
    let mut referentiel = Referentiel::new();
    let source = referentiel.sources_mut().ajouter("Nextcloud", Version::V3);
    referentiel.sources_mut().regler(source, reglages)?;
    referentiel.synchroniser(source, copies, date(1))?;
    Ok((referentiel, source))
}

fn fiche_de(referentiel: &Referentiel, source: SourceId, uid: &str) -> Result<FicheId, String> {
    referentiel
        .fiches()
        .find(|f| f.lien(source).is_some_and(|l| l.uid == uid))
        .map(Fiche::id)
        .ok_or_else(|| format!("aucune fiche liée à {uid}"))
}

fn textes(referentiel: &Referentiel, fiche: FicheId, champ: Champ) -> Vec<String> {
    referentiel
        .fiche(fiche)
        .map(|f| f.textes(champ))
        .unwrap_or_default()
}

fn ecrit(rapport: &Rapport, uid: &str) -> Option<String> {
    rapport.ecritures.iter().find_map(|e| match e {
        Ecriture::Carte { uid: u, contenu } if u == uid => Some(contenu.clone()),
        _ => None,
    })
}

mod import {
    use super::*;

    #[test]
    fn chaque_copie_inconnue_donne_une_fiche_liee() -> Resultat {
        let (referentiel, source) = importe(
            Reglages::default(),
            &[
                copie("a", &["FN:Camille Exemple"]),
                copie("b", &["FN:Dominique Fictif"]),
            ],
        )?;

        let liees = referentiel
            .fiches()
            .filter(|f| f.lien(source).is_some())
            .count();
        assert_eq!(liees, 2);
        Ok(())
    }

    #[test]
    fn une_copie_illisible_est_signalee_et_ne_vaut_pas_suppression() -> Resultat {
        let (mut referentiel, source) =
            importe(Reglages::default(), &[copie("a", &["FN:Camille"])])?;
        let illisible = CopieDistante {
            uid: "a".to_owned(),
            etag: None,
            contenu: "pas une vCard".to_owned(),
        };

        let rapport = referentiel.synchroniser(source, &[illisible], date(2))?;

        assert_eq!((rapport.illisibles.len(), rapport.decisions.len()), (1, 0));
        Ok(())
    }
}

mod divergence {
    use super::*;

    // [utest->req~divergence-soumise-a-decision~1]
    #[test]
    fn un_nom_modifie_differemment_cree_une_decision_et_le_referentiel_garde_son_nom() -> Resultat {
        let (mut referentiel, source) =
            importe(Reglages::default(), &[copie("a", &["FN:Camille Exemple"])])?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        if let Some(f) = referentiel.fiche_mut(fiche) {
            f.modifier(Champ::NomAffiche, &["Camille Ex."], date(2))?;
        }

        let rapport =
            referentiel.synchroniser(source, &[copie("a", &["FN:C. Exemple"])], date(3))?;

        let nature = rapport
            .decisions
            .first()
            .and_then(|d| referentiel.decision(*d))
            .map(|d| d.nature);
        assert_eq!(
            (nature, textes(&referentiel, fiche, Champ::NomAffiche)),
            (
                Some(Nature::Divergence {
                    champ: Champ::NomAffiche
                }),
                vec!["Camille Ex.".to_owned()]
            )
        );
        Ok(())
    }

    /// Nom et téléphone changés dans l'application, nom changé autrement sur
    /// la source : le nom attend une décision, le téléphone part.
    fn nom_en_attente_et_telephone_a_ecrire()
    -> Result<(Referentiel, SourceId, FicheId, Rapport), Box<dyn std::error::Error>> {
        let (mut referentiel, source) = importe(
            Reglages::default(),
            &[copie("a", &["FN:Camille Exemple", "TEL:0639980000"])],
        )?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        if let Some(f) = referentiel.fiche_mut(fiche) {
            f.modifier(Champ::NomAffiche, &["Camille Ex."], date(2))?;
            f.modifier(Champ::Telephone, &["0639980009"], date(2))?;
        }
        let rapport = referentiel.synchroniser(
            source,
            &[copie("a", &["FN:C. Exemple", "TEL:0639980000"])],
            date(3),
        )?;
        Ok((referentiel, source, fiche, rapport))
    }

    // [utest->req~divergence-soumise-a-decision~1]
    #[test]
    fn un_champ_en_attente_garde_la_valeur_de_la_source_quand_un_autre_s_ecrit() -> Resultat {
        let (_, _, _, rapport) = nom_en_attente_et_telephone_a_ecrire()?;

        let carte = ecrit(&rapport, "a").ok_or("le téléphone n'est pas écrit")?;

        assert_eq!(
            (
                carte.contains("FN:C. Exemple"),
                carte.contains("0639980009")
            ),
            (true, true),
            "{carte}"
        );
        Ok(())
    }

    #[test]
    fn garder_la_source_reste_possible_apres_l_ecriture_d_un_autre_champ() -> Resultat {
        let (mut referentiel, source, fiche, rapport) = nom_en_attente_et_telephone_a_ecrire()?;
        let mut relue = copie("a", &[]);
        relue.contenu = ecrit(&rapport, "a").ok_or("rien n'est écrit")?;
        referentiel.synchroniser(source, &[relue], date(4))?;
        let decision = referentiel
            .ouvertes()
            .next()
            .map(|d| d.id)
            .ok_or("la décision a disparu")?;

        referentiel.resoudre(
            decision,
            Resolution::Divergence(Action::GarderSource),
            date(5),
        )?;

        assert_eq!(
            textes(&referentiel, fiche, Champ::NomAffiche),
            ["C. Exemple"]
        );
        Ok(())
    }

    #[test]
    fn une_divergence_qui_persiste_ne_cree_pas_de_seconde_decision() -> Resultat {
        let (mut referentiel, source) =
            importe(Reglages::default(), &[copie("a", &["FN:Camille Exemple"])])?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        if let Some(f) = referentiel.fiche_mut(fiche) {
            f.modifier(Champ::NomAffiche, &["Camille Ex."], date(2))?;
        }
        referentiel.synchroniser(source, &[copie("a", &["FN:C. Exemple"])], date(3))?;

        referentiel.synchroniser(source, &[copie("a", &["FN:C. Exemple"])], date(4))?;

        assert_eq!(referentiel.ouvertes().count(), 1);
        Ok(())
    }

    #[test]
    fn une_divergence_devenue_accord_est_close() -> Resultat {
        let (mut referentiel, source) =
            importe(Reglages::default(), &[copie("a", &["FN:Camille Exemple"])])?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        if let Some(f) = referentiel.fiche_mut(fiche) {
            f.modifier(Champ::NomAffiche, &["Camille Ex."], date(2))?;
        }
        referentiel.synchroniser(source, &[copie("a", &["FN:C. Exemple"])], date(3))?;

        referentiel.synchroniser(source, &[copie("a", &["FN:Camille Ex."])], date(4))?;

        assert_eq!(referentiel.ouvertes().count(), 0);
        Ok(())
    }
}

mod non_bloquante {
    use super::*;

    // [utest->req~synchronisation-non-bloquante~1]
    #[test]
    fn une_decision_en_attente_n_empeche_ni_le_telephone_de_la_fiche_ni_l_autre_fiche() -> Resultat
    {
        let (mut referentiel, source) = importe(
            Reglages::default(),
            &[
                copie("a", &["FN:Camille Exemple", "TEL:0639980000"]),
                copie("b", &["FN:Dominique Fictif", "TITLE:Ancienne"]),
            ],
        )?;
        let (a, b) = (
            fiche_de(&referentiel, source, "a")?,
            fiche_de(&referentiel, source, "b")?,
        );
        if let Some(f) = referentiel.fiche_mut(a) {
            f.modifier(Champ::NomAffiche, &["Camille Ex."], date(2))?;
        }
        referentiel.synchroniser(
            source,
            &[
                copie("a", &["FN:C. Exemple", "TEL:0639980000"]),
                copie("b", &["FN:Dominique Fictif", "TITLE:Ancienne"]),
            ],
            date(3),
        )?;

        referentiel.synchroniser(
            source,
            &[
                copie("a", &["FN:C. Exemple", "TEL:0639980009"]),
                copie("b", &["FN:Dominique Fictif", "TITLE:Nouvelle"]),
            ],
            date(4),
        )?;

        assert_eq!(
            (
                referentiel.ouvertes().count(),
                textes(&referentiel, a, Champ::Telephone),
                textes(&referentiel, b, Champ::Fonction)
            ),
            (
                1,
                vec!["0639980009".to_owned()],
                vec!["Nouvelle".to_owned()]
            )
        );
        Ok(())
    }
}

mod ecriture {
    use super::*;

    #[test]
    fn une_modification_du_referentiel_est_ecrite_vers_la_source_dans_sa_version() -> Resultat {
        let (mut referentiel, source) =
            importe(Reglages::default(), &[copie("a", &["FN:Camille Exemple"])])?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        if let Some(f) = referentiel.fiche_mut(fiche) {
            f.modifier(Champ::Fonction, &["Responsable"], date(2))?;
        }

        let rapport =
            referentiel.synchroniser(source, &[copie("a", &["FN:Camille Exemple"])], date(3))?;

        let ecrite = ecrit(&rapport, "a").unwrap_or_default();
        assert!(
            ecrite.contains("VERSION:3.0\r\n") && ecrite.contains("TITLE:Responsable\r\n"),
            "{ecrite}"
        );
        Ok(())
    }

    // [utest->req~reglages-par-source~1]
    #[test]
    fn rien_n_est_ecrit_vers_une_source_en_lecture_seule() -> Resultat {
        let lecture_seule = Reglages {
            direction: Direction::LectureSeule,
            ..Reglages::default()
        };
        let (mut referentiel, source) =
            importe(lecture_seule, &[copie("a", &["FN:Camille Exemple"])])?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        if let Some(f) = referentiel.fiche_mut(fiche) {
            f.modifier(Champ::Fonction, &["Responsable"], date(2))?;
        }

        let rapport =
            referentiel.synchroniser(source, &[copie("a", &["FN:Camille Exemple"])], date(3))?;

        assert_eq!(rapport.ecritures, []);
        Ok(())
    }

    #[test]
    fn une_source_en_lecture_seule_ne_voit_pas_sa_valeur_ecrasee_au_tour_suivant() -> Resultat {
        let lecture_seule = Reglages {
            direction: Direction::LectureSeule,
            ..Reglages::default()
        };
        let (mut referentiel, source) =
            importe(lecture_seule, &[copie("a", &["FN:Camille Exemple"])])?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        if let Some(f) = referentiel.fiche_mut(fiche) {
            f.modifier(Champ::Fonction, &["Responsable"], date(2))?;
        }
        referentiel.synchroniser(source, &[copie("a", &["FN:Camille Exemple"])], date(3))?;

        referentiel.synchroniser(source, &[copie("a", &["FN:Camille Exemple"])], date(4))?;

        assert_eq!(
            textes(&referentiel, fiche, Champ::Fonction),
            ["Responsable"]
        );
        Ok(())
    }

    #[test]
    fn une_source_en_ecriture_seule_est_recouverte_par_le_referentiel() -> Resultat {
        let ecriture_seule = Reglages {
            direction: Direction::EcritureSeule,
            ..Reglages::default()
        };
        let mut referentiel = Referentiel::new();
        let source = referentiel.sources_mut().ajouter("Miroir", Version::V3);
        referentiel.sources_mut().regler(source, ecriture_seule)?;
        let mut fiche = Fiche::nouvelle();
        fiche.modifier(Champ::NomAffiche, &["Camille Exemple"], date(1))?;
        fiche.lier(Lien::new(source, "a"));
        referentiel.ajouter(fiche);

        let rapport =
            referentiel.synchroniser(source, &[copie("a", &["FN:Autre nom"])], date(2))?;

        let ecrite = ecrit(&rapport, "a").unwrap_or_default();
        assert!(ecrite.contains("FN:Camille Exemple\r\n"), "{ecrite}");
        Ok(())
    }
}

mod autorite {
    use super::*;

    // [utest->req~autorite-de-la-reference~2]
    #[test]
    fn la_reference_generale_impose_sa_valeur_sans_toucher_la_file() -> Resultat {
        let reference = Reglages {
            autorite: Autorite::CetteSource,
            conflits: Conflits::AutoriteGagne,
            ..Reglages::default()
        };
        let (mut referentiel, source) = importe(reference, &[copie("a", &["FN:Camille Exemple"])])?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        if let Some(f) = referentiel.fiche_mut(fiche) {
            f.modifier(Champ::NomAffiche, &["Camille Ex."], date(2))?;
        }

        referentiel.synchroniser(source, &[copie("a", &["FN:C. Exemple"])], date(3))?;

        assert_eq!(
            (
                textes(&referentiel, fiche, Champ::NomAffiche),
                referentiel.decisions().len()
            ),
            (vec!["C. Exemple".to_owned()], 0)
        );
        Ok(())
    }
}

mod resolution {
    use super::*;

    // [utest->req~actions-de-resolution~1]
    #[test]
    fn une_valeur_saisie_est_ecrite_vers_la_source_a_la_synchronisation_suivante() -> Resultat {
        let (mut referentiel, source) =
            importe(Reglages::default(), &[copie("a", &["FN:Camille Exemple"])])?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        if let Some(f) = referentiel.fiche_mut(fiche) {
            f.modifier(Champ::NomAffiche, &["Camille Ex."], date(2))?;
        }
        let rapport =
            referentiel.synchroniser(source, &[copie("a", &["FN:C. Exemple"])], date(3))?;
        let decision = rapport
            .decisions
            .first()
            .copied()
            .ok_or("aucune décision")?;
        let saisie = Action::Saisir(vec!["Camille E.".to_owned()]);
        referentiel.resoudre(decision, Resolution::Divergence(saisie), date(4))?;

        let rapport =
            referentiel.synchroniser(source, &[copie("a", &["FN:C. Exemple"])], date(5))?;

        let ecrite = ecrit(&rapport, "a").unwrap_or_default();
        assert_eq!(
            (
                ecrite.contains("FN:Camille E.\r\n"),
                referentiel.decision(decision).map(|d| d.statut)
            ),
            (true, Some(Statut::Resolue))
        );
        Ok(())
    }
}

mod suppression {
    use super::*;

    // [utest->req~suppression-sans-destruction~1]
    #[test]
    fn une_fiche_disparue_de_la_source_reste_intacte_et_une_decision_est_creee() -> Resultat {
        let (mut referentiel, source) =
            importe(Reglages::default(), &[copie("a", &["FN:Camille Exemple"])])?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        let avant = referentiel.fiche(fiche).cloned();

        let rapport = referentiel.synchroniser(source, &[], date(2))?;

        let nature = rapport
            .decisions
            .first()
            .and_then(|d| referentiel.decision(*d))
            .map(|d| d.nature);
        assert_eq!(
            (referentiel.fiche(fiche).cloned(), nature),
            (avant, Some(Nature::Suppression))
        );
        Ok(())
    }

    // [utest->req~issues-suppression-detectee~1]
    #[test]
    fn une_suppression_resolue_par_restaurer_reecrit_la_fiche_sur_la_source() -> Resultat {
        let (mut referentiel, source) = importe(
            Reglages::default(),
            &[copie("a", &["FN:Camille Exemple", "X-PROPRIETAIRE:garde"])],
        )?;
        let rapport = referentiel.synchroniser(source, &[], date(2))?;
        let decision = rapport
            .decisions
            .first()
            .copied()
            .ok_or("aucune décision")?;
        referentiel.resoudre(
            decision,
            Resolution::Suppression(IssueSuppression::Restaurer),
            date(3),
        )?;

        let rapport = referentiel.synchroniser(source, &[], date(4))?;

        let ecrite = ecrit(&rapport, "a").unwrap_or_default();
        assert!(
            ecrite.contains("FN:Camille Exemple\r\n")
                && ecrite.contains("X-PROPRIETAIRE:garde\r\n"),
            "{ecrite}"
        );
        Ok(())
    }

    #[test]
    fn une_suppression_reglee_sur_ignorer_detache_la_fiche() -> Resultat {
        let ignorer = Reglages {
            suppressions: Suppressions::Ignorer,
            ..Reglages::default()
        };
        let (mut referentiel, source) = importe(ignorer, &[copie("a", &["FN:Camille Exemple"])])?;
        let fiche = fiche_de(&referentiel, source, "a")?;

        referentiel.synchroniser(source, &[], date(2))?;

        assert_eq!(
            referentiel.fiche(fiche).map(|f| f.lien(source).is_some()),
            Some(false)
        );
        Ok(())
    }

    #[test]
    fn une_suppression_programmee_dans_l_application_est_envoyee_a_la_source() -> Resultat {
        let (mut referentiel, source) =
            importe(Reglages::default(), &[copie("a", &["FN:Camille Exemple"])])?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        referentiel.supprimer_fiche(fiche, &[source], Horodatage::depuis_millis(9))?;

        let rapport =
            referentiel.synchroniser(source, &[copie("a", &["FN:Camille Exemple"])], date(2))?;

        assert_eq!(
            (rapport.ecritures, referentiel.fiches().count()),
            (
                vec![Ecriture::Suppression {
                    uid: "a".to_owned()
                }],
                0
            )
        );
        Ok(())
    }
}

mod doublons {
    use super::*;

    /// Référentiel où une première source a importé Camille.
    fn camille_importee() -> Result<(Referentiel, SourceId), Box<dyn std::error::Error>> {
        importe(
            Reglages::default(),
            &[copie(
                "nc-1",
                &["FN:Camille Exemple", "EMAIL:camille@example.org"],
            )],
        )
    }

    // [utest->req~traitement-des-doublons~1]
    #[test]
    fn un_doublon_certain_laisse_une_seule_fiche_liee_aux_deux_origines() -> Resultat {
        let (mut referentiel, nextcloud) = camille_importee()?;
        let google = referentiel.sources_mut().ajouter("Google", Version::V3);

        referentiel.synchroniser(
            google,
            &[copie(
                "g-1",
                &[
                    "FN:Camille EXEMPLE",
                    "EMAIL:Camille@example.org",
                    "TEL:0639980000",
                ],
            )],
            date(2),
        )?;

        let liens: Vec<_> = referentiel
            .fiches()
            .map(|f| (f.lien(nextcloud).is_some(), f.lien(google).is_some()))
            .collect();
        assert_eq!(liens, [(true, true)]);
        Ok(())
    }

    #[test]
    fn un_doublon_certain_apporte_ses_valeurs_a_la_fiche_existante() -> Resultat {
        let (mut referentiel, nextcloud) = camille_importee()?;
        let google = referentiel.sources_mut().ajouter("Google", Version::V3);
        let fiche = fiche_de(&referentiel, nextcloud, "nc-1")?;

        referentiel.synchroniser(
            google,
            &[copie(
                "g-1",
                &[
                    "FN:Camille Exemple",
                    "EMAIL:camille@example.org",
                    "TEL:0639980000",
                ],
            )],
            date(2),
        )?;

        assert_eq!(
            textes(&referentiel, fiche, Champ::Telephone),
            ["0639980000"]
        );
        Ok(())
    }

    // [utest->req~traitement-des-doublons~1]
    #[test]
    fn un_doublon_probable_laisse_deux_fiches_et_cree_une_decision() -> Resultat {
        let (mut referentiel, _) = camille_importee()?;
        let google = referentiel.sources_mut().ajouter("Google", Version::V3);

        let rapport =
            referentiel.synchroniser(google, &[copie("g-1", &["FN:Camille Exemplé"])], date(2))?;

        let natures: Vec<_> = rapport
            .decisions
            .iter()
            .filter_map(|d| referentiel.decision(*d))
            .map(|d| matches!(d.nature, Nature::DoublonProbable { .. }))
            .collect();
        assert_eq!((referentiel.fiches().count(), natures), (2, vec![true]));
        Ok(())
    }

    // [utest->req~detection-doublons~1]
    #[test]
    fn l_import_detecte_le_doublon_de_meme_email() -> Resultat {
        let (mut referentiel, _) = camille_importee()?;
        let google = referentiel.sources_mut().ajouter("Google", Version::V3);

        let rapport = referentiel.synchroniser(
            google,
            &[copie("g-1", &["EMAIL:camille@example.org"])],
            date(2),
        )?;

        assert_eq!(rapport.decisions.len(), 1);
        Ok(())
    }

    #[test]
    fn une_carte_sans_nom_ne_recoit_rien_de_la_fiche_dont_elle_reprend_l_email() -> Resultat {
        let (mut referentiel, nextcloud) = camille_importee()?;
        let fiche = fiche_de(&referentiel, nextcloud, "nc-1")?;
        if let Some(f) = referentiel.fiche_mut(fiche) {
            f.modifier(Champ::Note, &["note privée"], date(2))?;
        }
        let google = referentiel.sources_mut().ajouter("Google", Version::V3);

        let rapport = referentiel.synchroniser(
            google,
            &[copie("g-1", &["EMAIL:camille@example.org"])],
            date(3),
        )?;

        assert_eq!(rapport.ecritures, []);
        Ok(())
    }
}

mod echec_d_ecriture {
    use super::*;

    #[test]
    fn une_ecriture_annulee_rend_au_lien_son_etat_d_avant() -> Resultat {
        let (mut referentiel, source) =
            importe(Reglages::default(), &[copie("a", &["FN:Camille Exemple"])])?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        if let Some(f) = referentiel.fiche_mut(fiche) {
            f.modifier(Champ::Fonction, &["Responsable"], date(2))?;
        }
        let avant = referentiel
            .fiche(fiche)
            .and_then(|f| f.lien(source))
            .cloned();
        let rapport =
            referentiel.synchroniser(source, &[copie("a", &["FN:Camille Exemple"])], date(3))?;

        referentiel.annuler_ecriture(&rapport, "a");

        assert_eq!(
            referentiel
                .fiche(fiche)
                .and_then(|f| f.lien(source))
                .cloned(),
            avant
        );
        Ok(())
    }

    #[test]
    fn apres_une_ecriture_annulee_la_modification_repart_au_tour_suivant() -> Resultat {
        let (mut referentiel, source) =
            importe(Reglages::default(), &[copie("a", &["FN:Camille Exemple"])])?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        if let Some(f) = referentiel.fiche_mut(fiche) {
            f.modifier(Champ::Fonction, &["Responsable"], date(2))?;
        }
        let rapport =
            referentiel.synchroniser(source, &[copie("a", &["FN:Camille Exemple"])], date(3))?;
        referentiel.annuler_ecriture(&rapport, "a");

        let rapport =
            referentiel.synchroniser(source, &[copie("a", &["FN:Camille Exemple"])], date(4))?;

        let ecrite = ecrit(&rapport, "a").unwrap_or_default();
        assert!(ecrite.contains("TITLE:Responsable\r\n"), "{ecrite}");
        Ok(())
    }

    #[test]
    fn sans_annulation_la_modification_serait_perdue() -> Resultat {
        // Témoin de la nécessité de l'annulation : si l'écriture échoue sans
        // être annulée, la base croit la source à jour, et le tour suivant
        // prend l'ancienne valeur de la source pour une modification.
        let (mut referentiel, source) =
            importe(Reglages::default(), &[copie("a", &["FN:Camille Exemple"])])?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        if let Some(f) = referentiel.fiche_mut(fiche) {
            f.modifier(Champ::Fonction, &["Responsable"], date(2))?;
        }
        referentiel.synchroniser(source, &[copie("a", &["FN:Camille Exemple"])], date(3))?;

        referentiel.synchroniser(source, &[copie("a", &["FN:Camille Exemple"])], date(4))?;

        assert_eq!(
            textes(&referentiel, fiche, Champ::Fonction),
            Vec::<String>::new()
        );
        Ok(())
    }

    #[test]
    fn une_suppression_reprogrammee_repart_au_tour_suivant() -> Resultat {
        let (mut referentiel, source) =
            importe(Reglages::default(), &[copie("a", &["FN:Camille Exemple"])])?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        referentiel.supprimer_fiche(fiche, &[source], date(2))?;
        referentiel.synchroniser(source, &[copie("a", &["FN:Camille Exemple"])], date(3))?;

        referentiel.reprogrammer_suppression(source, "a");

        assert_eq!(
            referentiel
                .suppressions_en_attente(source)
                .collect::<Vec<_>>(),
            ["a"]
        );
        Ok(())
    }
}

mod relations {
    use super::*;
    use crate::relations::{Relation, RelationSansFiche, TypeRelation};

    /// Copie d'une vCard de la version donnée portant les lignes données.
    fn copie_en(version: Version, uid: &str, lignes: &[&str]) -> CopieDistante {
        let mut copie = copie(uid, lignes);
        copie.contenu = copie
            .contenu
            .replace("VERSION:3.0", &format!("VERSION:{}", version.texte()));
        copie
    }

    /// Source de la version donnée, et premier import de ses copies.
    fn source_en(
        version: Version,
        copies: &[CopieDistante],
    ) -> Result<(Referentiel, SourceId), Box<dyn std::error::Error>> {
        let mut referentiel = Referentiel::new();
        let source = referentiel.sources_mut().ajouter("Nextcloud", version);
        referentiel.synchroniser(source, copies, date(1))?;
        Ok((referentiel, source))
    }

    fn relations(referentiel: &Referentiel, fiche: FicheId) -> Vec<Relation> {
        referentiel.relations(fiche)
    }

    /// Copie telle que la source la sert après une écriture rendue.
    fn apres_ecriture(rapport: &Rapport, uid: &str) -> Result<CopieDistante, String> {
        let contenu = ecrit(rapport, uid).ok_or_else(|| format!("aucune écriture de {uid}"))?;
        Ok(CopieDistante {
            uid: uid.to_owned(),
            etag: Some(format!("etag-{uid}-ecrit")),
            contenu,
        })
    }

    // [utest->req~synchronisation-relations~1]
    #[test]
    fn en_4_0_une_relation_designe_la_copie_liee_par_son_uid() -> Resultat {
        let copies = [
            copie_en(Version::V4, "a", &["FN:Alix"]),
            copie_en(Version::V4, "b", &["FN:Basile"]),
        ];
        let (mut referentiel, source) = source_en(Version::V4, &copies)?;
        let (a, b) = (
            fiche_de(&referentiel, source, "a")?,
            fiche_de(&referentiel, source, "b")?,
        );
        referentiel.lier(a, TypeRelation::Parent, b, date(2))?;

        let rapport = referentiel.synchroniser(source, &copies, date(3))?;

        let carte = ecrit(&rapport, "a").ok_or("écriture de a attendue")?;
        assert!(
            carte.contains("RELATED;TYPE=parent:urn:uuid:b\r\n"),
            "{carte}"
        );
        Ok(())
    }

    // [utest->req~synchronisation-relations~1]
    #[test]
    fn en_4_0_une_relation_vers_une_fiche_hors_source_s_ecrit_par_son_nom() -> Resultat {
        let copies = [copie_en(Version::V4, "a", &["FN:Alix"])];
        let (mut referentiel, source) = source_en(Version::V4, &copies)?;
        let a = fiche_de(&referentiel, source, "a")?;
        let mut hors = Fiche::nouvelle();
        hors.modifier(Champ::NomAffiche, &["Docteur Martin"], date(1))?;
        let martin = referentiel.ajouter(hors);
        referentiel.lier(a, TypeRelation::Medecin, martin, date(2))?;

        let rapport = referentiel.synchroniser(source, &copies, date(3))?;

        let carte = ecrit(&rapport, "a").ok_or("écriture de a attendue")?;
        assert!(
            carte.contains("RELATED;TYPE=contact;X-ABLABEL=Médecin;VALUE=text:Docteur Martin\r\n"),
            "{carte}"
        );
        Ok(())
    }

    // [utest->req~synchronisation-relations~1]
    #[test]
    fn en_4_0_une_relation_recue_se_resout_par_l_uid_de_la_copie() -> Resultat {
        let copies = [
            copie_en(
                Version::V4,
                "a",
                &["FN:Alix", "RELATED;TYPE=sibling:urn:uuid:b"],
            ),
            copie_en(Version::V4, "b", &["FN:Basile"]),
        ];
        let (mut referentiel, source) = source_en(Version::V4, &copies)?;

        // La copie liée n'était pas encore connue au premier passage : la
        // relation se résout au suivant.
        referentiel.synchroniser(source, &copies, date(2))?;

        let (a, b) = (
            fiche_de(&referentiel, source, "a")?,
            fiche_de(&referentiel, source, "b")?,
        );
        assert_eq!(
            relations(&referentiel, a),
            [Relation {
                type_relation: TypeRelation::FrereSoeur,
                fiche: b
            }]
        );
        Ok(())
    }

    // [utest->req~synchronisation-relations~1]
    #[test]
    fn en_3_0_une_relation_suit_la_convention_apple() -> Resultat {
        let copies = [copie("a", &["FN:Alix"]), copie("b", &["FN:Basile"])];
        let (mut referentiel, source) = source_en(Version::V3, &copies)?;
        let (a, b) = (
            fiche_de(&referentiel, source, "a")?,
            fiche_de(&referentiel, source, "b")?,
        );
        referentiel.lier(a, TypeRelation::Ami, b, date(2))?;

        let rapport = referentiel.synchroniser(source, &copies, date(3))?;

        let carte = ecrit(&rapport, "a").ok_or("écriture de a attendue")?;
        assert!(
            carte.contains("item1.X-ABRELATEDNAMES:Basile\r\nitem1.X-ABLABEL:_$!<Friend>!$_\r\n"),
            "{carte}"
        );
        Ok(())
    }

    // [utest->req~synchronisation-relations~1]
    #[test]
    fn en_3_0_une_relation_apple_recue_se_resout_par_le_nom() -> Resultat {
        let copies = [
            copie(
                "a",
                &[
                    "FN:Alix",
                    "item7.X-ABRELATEDNAMES:Basile",
                    "item7.X-ABLabel:_$!<Mother>!$_",
                ],
            ),
            copie("b", &["FN:Basile"]),
        ];
        let (mut referentiel, source) = source_en(Version::V3, &copies)?;

        referentiel.synchroniser(source, &copies, date(2))?;

        let (a, b) = (
            fiche_de(&referentiel, source, "a")?,
            fiche_de(&referentiel, source, "b")?,
        );
        assert_eq!(
            relations(&referentiel, a),
            [Relation {
                type_relation: TypeRelation::Parent,
                fiche: b
            }]
        );
        Ok(())
    }

    // [utest->req~synchronisation-relations~1]
    // [utest->req~lien-par-identifiant-maitre~1]
    #[test]
    fn en_3_0_renommer_la_fiche_liee_ne_perd_pas_la_relation() -> Resultat {
        let copies = [copie("a", &["FN:Alix"]), copie("b", &["FN:Basile"])];
        let (mut referentiel, source) = source_en(Version::V3, &copies)?;
        let (a, b) = (
            fiche_de(&referentiel, source, "a")?,
            fiche_de(&referentiel, source, "b")?,
        );
        referentiel.lier(a, TypeRelation::Ami, b, date(2))?;
        let rapport = referentiel.synchroniser(source, &copies, date(3))?;
        // Le lien est unique : seule la carte de la fiche qui le porte change.
        assert_eq!(rapport.ecritures.len(), 1);
        let [_, copie_b] = copies;
        let ecrites = [apres_ecriture(&rapport, "a")?, copie_b];
        referentiel.fiche_mut(b).ok_or("fiche attendue")?.modifier(
            Champ::NomAffiche,
            &["Basile Renommé"],
            date(4),
        )?;

        referentiel.synchroniser(source, &ecrites, date(5))?;

        assert_eq!(
            relations(&referentiel, a),
            [Relation {
                type_relation: TypeRelation::Ami,
                fiche: b
            }]
        );
        Ok(())
    }

    // [utest->req~synchronisation-relations~1]
    #[test]
    fn une_relation_que_la_source_ne_peut_porter_reste_au_referentiel() -> Resultat {
        let copies = [copie("a", &["FN:Alix"])];
        let (mut referentiel, source) = source_en(Version::V3, &copies)?;
        let a = fiche_de(&referentiel, source, "a")?;
        let mut homonymes = Vec::new();
        for _ in 0..2 {
            let mut fiche = Fiche::nouvelle();
            fiche.modifier(Champ::NomAffiche, &["Basile"], date(1))?;
            homonymes.push(referentiel.ajouter(fiche));
        }
        let b = homonymes.first().copied().ok_or("fiche attendue")?;
        referentiel.lier(a, TypeRelation::depuis_texte("Voisin"), b, date(2))?;

        let rapport = referentiel.synchroniser(source, &copies, date(3))?;
        referentiel.synchroniser(source, &copies, date(4))?;

        assert!(ecrit(&rapport, "a").is_none());
        assert_eq!(relations(&referentiel, a).len(), 1);
        Ok(())
    }

    /// Relations sans fiche d'Alix.
    fn sans_fiche(
        version: Version,
        lignes: &[&str],
        autres: &[&str],
    ) -> Result<Vec<RelationSansFiche>, Box<dyn std::error::Error>> {
        let mut copies = vec![copie_en(version, "a", &[&["FN:Alix"], lignes].concat())];
        copies.extend(
            autres
                .iter()
                .enumerate()
                .map(|(i, nom)| copie_en(version, &format!("autre-{i}"), &[&format!("FN:{nom}")])),
        );
        let (mut referentiel, source) = source_en(version, &copies)?;
        referentiel.synchroniser(source, &copies, date(2))?;
        let a = fiche_de(&referentiel, source, "a")?;
        Ok(referentiel.relations_sans_fiche(a))
    }

    fn vers(type_relation: Option<TypeRelation>, nom: &str) -> RelationSansFiche {
        RelationSansFiche {
            type_relation,
            nom: nom.to_owned(),
        }
    }

    // [utest->req~relations-sans-fiche~1]
    #[test]
    fn une_relation_dont_le_nom_n_a_pas_de_fiche_se_presente_par_ce_nom() -> Resultat {
        let lignes = [
            "item1.X-ABRELATEDNAMES:Basile",
            "item1.X-ABLabel:_$!<Mother>!$_",
            "item2.X-ABRELATEDNAMES:Chloé",
            "item2.X-ABLabel:_$!<Friend>!$_",
            "X-ABRELATEDNAMES:Denis",
        ];

        let vues = sans_fiche(Version::V3, &lignes, &["Chloé"])?;

        assert_eq!(
            vues,
            [
                vers(Some(TypeRelation::Parent), "Basile"),
                vers(None, "Denis")
            ]
        );
        Ok(())
    }

    // [utest->req~relations-sans-fiche~1]
    #[test]
    fn un_nom_porte_par_deux_fiches_ne_se_relie_a_aucune() -> Resultat {
        let lignes = [
            "item1.X-ABRELATEDNAMES:Basile",
            "item1.X-ABLabel:_$!<Friend>!$_",
        ];

        let vues = sans_fiche(Version::V3, &lignes, &["Basile", "Basile"])?;

        assert_eq!(vues, [vers(Some(TypeRelation::Ami), "Basile")]);
        Ok(())
    }

    // [utest->req~relations-sans-fiche~1]
    #[test]
    fn en_4_0_seul_un_nom_se_presente_jamais_un_identifiant() -> Resultat {
        let lignes = [
            "RELATED;TYPE=partner;VALUE=TEXT:Basile",
            "RELATED;TYPE=friend:urn:uuid:inconnue",
        ];

        let vues = sans_fiche(Version::V4, &lignes, &[])?;

        assert_eq!(vues, [vers(Some(TypeRelation::Conjoint), "Basile")]);
        Ok(())
    }

    // [utest->req~relier-une-relation~1]
    #[test]
    fn une_relation_reliee_le_reste_sans_rien_ecrire_de_la_carte_qui_la_porte() -> Resultat {
        for ligne in ["item1.X-ABLabel:_$!<Friend>!$_", "NOTE:sans type"] {
            let mut copies = vec![
                copie("a", &["FN:Alix", "item1.X-ABRELATEDNAMES:Basil", ligne]),
                copie("b", &["FN:Basile"]),
            ];
            let (mut referentiel, source) = source_en(Version::V3, &copies)?;
            let (a, b) = (
                fiche_de(&referentiel, source, "a")?,
                fiche_de(&referentiel, source, "b")?,
            );
            let vue = referentiel
                .relations_sans_fiche(a)
                .pop()
                .ok_or("une relation sans fiche attendue")?;

            referentiel.relier(a, &vue, b, date(2))?;
            let premier = referentiel.synchroniser(source, &copies, date(3))?;
            // La carte change ensuite sur le serveur : le choix tient.
            if let Some(carte) = copies.first_mut() {
                carte.etag = Some("etag-a-2".to_owned());
                carte.contenu = carte.contenu.replace("FN:Alix", "FN:Alix\r\nTITLE:Essai");
            }
            let second = referentiel.synchroniser(source, &copies, date(4))?;

            assert_eq!((ecrit(&premier, "a"), ecrit(&second, "a")), (None, None));
            assert!(premier.decisions.is_empty() && second.decisions.is_empty());
            assert_eq!(
                relations(&referentiel, a)
                    .iter()
                    .map(|r| r.fiche)
                    .collect::<Vec<_>>(),
                [b]
            );
            assert!(referentiel.relations_sans_fiche(a).is_empty());
        }
        Ok(())
    }

    // [utest->req~relier-une-relation~1]
    #[test]
    fn une_relation_que_nulle_source_ne_donne_ne_se_relie_pas() -> Resultat {
        let copies = [copie("a", &["FN:Alix"]), copie("b", &["FN:Basile"])];
        let (mut referentiel, source) = source_en(Version::V3, &copies)?;
        let (a, b) = (
            fiche_de(&referentiel, source, "a")?,
            fiche_de(&referentiel, source, "b")?,
        );

        let refus = referentiel.relier(a, &vers(Some(TypeRelation::Ami), "Basil"), b, date(2));

        assert!(refus.is_err() && relations(&referentiel, a).is_empty());
        Ok(())
    }

    // [utest->req~synchronisation-relations~1]
    #[test]
    fn une_relation_qu_on_ne_sait_resoudre_est_conservee_telle_quelle() -> Resultat {
        let inconnue = "RELATED;TYPE=friend:urn:uuid:inconnue";
        let copies = [copie_en(Version::V4, "a", &["FN:Alix", inconnue])];
        let (mut referentiel, source) = source_en(Version::V4, &copies)?;
        let a = fiche_de(&referentiel, source, "a")?;
        referentiel.fiche_mut(a).ok_or("fiche attendue")?.modifier(
            Champ::Note,
            &["note nouvelle"],
            date(2),
        )?;

        let rapport = referentiel.synchroniser(source, &copies, date(3))?;

        let carte = ecrit(&rapport, "a").ok_or("écriture de a attendue")?;
        assert!(carte.contains(&format!("{inconnue}\r\n")), "{carte}");
        Ok(())
    }
}

mod groupes {
    use super::*;

    // [utest->req~groupes-en-categories~1]
    #[test]
    fn une_fiche_ecrit_ses_groupes_par_leur_chemin_complet() -> Resultat {
        let copies = [copie("a", &["FN:Alix"])];
        let (mut referentiel, source) = importe(Reglages::default(), &copies)?;
        let a = fiche_de(&referentiel, source, "a")?;
        referentiel.ranger(a, &["Travail/Clients/Client X", "Famille, proche"], date(2))?;

        let rapport = referentiel.synchroniser(source, &copies, date(3))?;

        let carte = ecrit(&rapport, "a").ok_or("écriture de a attendue")?;
        assert!(
            carte.contains("CATEGORIES:Travail/Clients/Client X,Famille\\, proche\r\n"),
            "{carte}"
        );
        Ok(())
    }

    // [utest->req~groupes-en-categories~1]
    #[test]
    fn la_hierarchie_se_reconstruit_a_la_lecture() -> Resultat {
        let (referentiel, source) = importe(
            Reglages::default(),
            &[copie(
                "a",
                &["FN:Alix", "CATEGORIES:Travail/Clients,Famille"],
            )],
        )?;
        let a = fiche_de(&referentiel, source, "a")?;

        assert_eq!(
            (referentiel.groupes_de(a), referentiel.groupes()),
            (
                vec!["Travail/Clients".to_owned(), "Famille".to_owned()],
                vec![
                    "Famille".to_owned(),
                    "Travail".to_owned(),
                    "Travail/Clients".to_owned()
                ]
            )
        );
        Ok(())
    }

    #[test]
    fn des_categories_inchangees_sont_rendues_a_l_octet_pres() -> Resultat {
        let ligne = "CATEGORIES:famille , Voisins";
        let copies = [copie("a", &["FN:Alix", ligne])];
        let (mut referentiel, source) = importe(Reglages::default(), &copies)?;
        let a = fiche_de(&referentiel, source, "a")?;
        referentiel.fiche_mut(a).ok_or("fiche attendue")?.modifier(
            Champ::Note,
            &["note"],
            date(2),
        )?;

        let rapport = referentiel.synchroniser(source, &copies, date(3))?;

        let carte = ecrit(&rapport, "a").ok_or("écriture de a attendue")?;
        assert!(carte.contains(&format!("{ligne}\r\n")), "{carte}");
        Ok(())
    }

    // [utest->req~renommage-groupe-operation-unique~1]
    #[test]
    fn renommer_un_parent_ne_cree_aucune_decision_et_reecrit_ses_quarante_fiches() -> Resultat {
        let copies: Vec<CopieDistante> = (0..40)
            .map(|i| {
                let groupe = if i % 2 == 0 {
                    "Travail/Clients"
                } else {
                    "Travail/Fournisseurs"
                };
                copie(
                    &format!("f{i}"),
                    &[&format!("FN:Fiche {i}"), &format!("CATEGORIES:{groupe}")],
                )
            })
            .collect();
        let (mut referentiel, source) = importe(Reglages::default(), &copies)?;

        referentiel.renommer_groupe("Travail", "Boulot", date(2))?;
        let rapport = referentiel.synchroniser(source, &copies, date(3))?;

        let reecrites = rapport
            .ecritures
            .iter()
            .filter(|e| matches!(e, Ecriture::Carte { contenu, .. } if contenu.contains("CATEGORIES:Boulot/")))
            .count();
        assert_eq!((rapport.decisions.len(), reecrites), (0, 40));
        Ok(())
    }
}

mod dates {
    use super::*;
    use crate::dates::{Date, DateDeFiche, TypeDate};

    fn source_en(
        version: Version,
        copies: &[CopieDistante],
    ) -> Result<(Referentiel, SourceId), Box<dyn std::error::Error>> {
        let mut referentiel = Referentiel::new();
        let source = referentiel.sources_mut().ajouter("Nextcloud", version);
        referentiel.synchroniser(source, copies, date(1))?;
        Ok((referentiel, source))
    }

    fn copie_4(uid: &str, lignes: &[&str]) -> CopieDistante {
        let mut copie = copie(uid, lignes);
        copie.contenu = copie.contenu.replace("VERSION:3.0", "VERSION:4.0");
        copie
    }

    /// Carte écrite pour « a » après l'ajout des dates données.
    fn ecrite_avec(
        version: Version,
        dates: &[(TypeDate, &str)],
    ) -> Result<String, Box<dyn std::error::Error>> {
        let copies = [if version == Version::V4 {
            copie_4("a", &["FN:Alix"])
        } else {
            copie("a", &["FN:Alix"])
        }];
        let (mut referentiel, source) = source_en(version, &copies)?;
        let a = fiche_de(&referentiel, source, "a")?;
        for (type_date, texte) in dates {
            referentiel.ajouter_date(a, type_date.clone(), texte, date(2))?;
        }
        let rapport = referentiel.synchroniser(source, &copies, date(3))?;
        Ok(ecrit(&rapport, "a").ok_or("écriture de a attendue")?)
    }

    // [utest->req~synchronisation-dates~1]
    #[test]
    fn en_4_0_naissance_et_mariage_vont_dans_bday_et_anniversary() -> Resultat {
        let carte = ecrite_avec(
            Version::V4,
            &[
                (TypeDate::Naissance, "--05-17"),
                (TypeDate::Mariage, "2005-06-11"),
            ],
        )?;

        assert!(
            carte.contains("BDAY:--0517\r\n") && carte.contains("ANNIVERSARY:20050611\r\n"),
            "{carte}"
        );
        Ok(())
    }

    // [utest->req~synchronisation-dates~1]
    #[test]
    fn en_3_0_mariage_et_annee_omise_suivent_la_convention_apple() -> Resultat {
        let carte = ecrite_avec(
            Version::V3,
            &[
                (TypeDate::Naissance, "--05-17"),
                (TypeDate::Mariage, "2005-06-11"),
            ],
        )?;

        assert!(
            carte.contains("BDAY;X-APPLE-OMIT-YEAR=1604:1604-05-17\r\n")
                && carte.contains(
                    "item1.X-ABDATE:2005-06-11\r\nitem1.X-ABLABEL:_$!<Anniversary>!$_\r\n"
                ),
            "{carte}"
        );
        Ok(())
    }

    // [utest->req~synchronisation-dates~1]
    #[test]
    fn la_fete_et_les_dates_personnalisees_sont_des_x_abdate_etiquetees() -> Resultat {
        let carte = ecrite_avec(
            Version::V4,
            &[
                (TypeDate::Fete, "--05-18"),
                (TypeDate::depuis_texte("Arrivée"), "2010-09-01"),
            ],
        )?;

        assert!(
            carte.contains("item1.X-ABDATE:--0518\r\nitem1.X-ABLABEL:Fête du prénom\r\n")
                && carte.contains("item2.X-ABDATE:20100901\r\nitem2.X-ABLABEL:Arrivée\r\n"),
            "{carte}"
        );
        Ok(())
    }

    // [utest->req~synchronisation-dates~1]
    // [utest->req~types-de-dates~1]
    #[test]
    fn les_dates_recues_se_relisent_selon_leur_type_et_sans_annee_omise() -> Resultat {
        let (referentiel, source) = source_en(
            Version::V3,
            &[copie(
                "a",
                &[
                    "FN:Alix",
                    "BDAY;X-APPLE-OMIT-YEAR=1604:1604-05-17",
                    "item3.X-ABDATE:2005-06-11",
                    "item3.X-ABLabel:_$!<Anniversary>!$_",
                    "item4.X-ABDATE;X-APPLE-OMIT-YEAR=1604:1604-05-18",
                    "item4.X-ABLabel:Fête du prénom",
                ],
            )],
        )?;
        let a = fiche_de(&referentiel, source, "a")?;

        let dates: Vec<String> = referentiel
            .dates(a)
            .iter()
            .map(DateDeFiche::texte)
            .collect();

        assert_eq!(
            dates,
            ["naissance;--05-17", "mariage;2005-06-11", "fete;--05-18"]
        );
        Ok(())
    }

    #[test]
    fn une_x_abdate_sans_libelle_est_conservee_telle_quelle() -> Resultat {
        let ligne = "item9.X-ABDATE:2001-01-01";
        let copies = [copie("a", &["FN:Alix", ligne])];
        let (mut referentiel, source) = source_en(Version::V3, &copies)?;
        let a = fiche_de(&referentiel, source, "a")?;
        referentiel.ajouter_date(a, TypeDate::Mariage, "2005-06-11", date(2))?;

        let rapport = referentiel.synchroniser(source, &copies, date(3))?;

        let carte = ecrit(&rapport, "a").ok_or("écriture de a attendue")?;
        assert!(
            carte.contains(&format!("{ligne}\r\n")) && carte.contains("item10.X-ABDATE:2005-06-11"),
            "{carte}"
        );
        assert_eq!(
            referentiel.dates(a).first().map(|d| d.date),
            Date::lire("2005-06-11")
        );
        Ok(())
    }
}

// [utest->req~type-d-une-valeur-propage~1]
mod types {
    use super::*;

    const NUMERO: &str = "+33639980000";

    fn portee(types: &str) -> CopieDistante {
        copie("a", &["FN:Camille", &format!("TEL;TYPE={types}:{NUMERO}")])
    }

    fn types_de(referentiel: &Referentiel, fiche: FicheId) -> Vec<String> {
        referentiel
            .fiche(fiche)
            .and_then(|f| f.valeurs(Champ::Telephone).first())
            .map(|v| v.types.clone())
            .unwrap_or_default()
    }

    /// Fiche au numéro reçu « home », rangé « work » dans l'application.
    fn requalifiee(
        reglages: Reglages,
    ) -> Result<(Referentiel, SourceId, FicheId), Box<dyn std::error::Error>> {
        let (mut referentiel, source) = importe(reglages, &[portee("home")])?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        if let Some(f) = referentiel.fiche_mut(fiche) {
            f.modifier_avec_types(Champ::Telephone, &[(NUMERO, &["work".to_owned()])], date(2))?;
        }
        Ok((referentiel, source, fiche))
    }

    #[test]
    fn un_type_change_dans_l_application_part_vers_la_source() -> Resultat {
        let (mut referentiel, source, _) = requalifiee(Reglages::default())?;

        let rapport = referentiel.synchroniser(source, &[portee("home")], date(3))?;

        let ecrite = ecrit(&rapport, "a").ok_or("écriture attendue")?;
        assert!(
            ecrite.contains(&format!("TEL;TYPE=work:{NUMERO}")),
            "{ecrite}"
        );
        Ok(())
    }

    /// Carte au même numéro écrit de trois façons, le premier sans type.
    fn portee_en_triple() -> CopieDistante {
        copie(
            "a",
            &[
                "FN:Camille",
                "TEL:06 39 98 00 00",
                &format!("TEL;TYPE=cell:{NUMERO}"),
                "TEL;TYPE=cell:0639980000",
                "TEL:0143000000",
            ],
        )
    }

    const RANGEE: &str = ";;12 rue des Lilas;Lyon;;69001;France";
    const EN_VRAC: &str = ";;12 rue des lilas\\n69001 LYON\\, France;;;;";

    fn a_l_adresse(uid: &str, adresse: &str, fonction: &str) -> CopieDistante {
        copie(
            uid,
            &[
                "FN:Camille Exemple",
                "EMAIL:camille@example.org",
                &format!("ADR:{adresse}"),
                &format!("TITLE:{fonction}"),
            ],
        )
    }

    /// Une fiche, tenue de deux sources qui rangent autrement son adresse.
    fn adresse_de_deux_sources()
    -> Result<(Referentiel, SourceId, FicheId), Box<dyn std::error::Error>> {
        let (mut referentiel, _) =
            importe(Reglages::default(), &[a_l_adresse("a", RANGEE, "Juriste")])?;
        let seconde = referentiel.sources_mut().ajouter("Murena", Version::V3);
        referentiel
            .sources_mut()
            .regler(seconde, Reglages::default())?;
        referentiel.synchroniser(seconde, &[a_l_adresse("b", EN_VRAC, "Juriste")], date(2))?;
        let fiche = fiche_de(&referentiel, seconde, "b")?;
        Ok((referentiel, seconde, fiche))
    }

    // [utest->req~adresse-unique-par-fiche~1]
    #[test]
    fn une_adresse_rangee_autrement_est_unique_et_ne_reecrit_pas_la_source() -> Resultat {
        let (mut referentiel, seconde, fiche) = adresse_de_deux_sources()?;

        let rapport =
            referentiel.synchroniser(seconde, &[a_l_adresse("b", EN_VRAC, "Juriste")], date(3))?;

        assert_eq!(
            referentiel.fiche(fiche).map(|f| f.textes(Champ::Adresse)),
            Some(vec![RANGEE.to_owned()])
        );
        assert_eq!(rapport.ecritures, []);
        Ok(())
    }

    // [utest->req~adresse-unique-par-fiche~1]
    #[test]
    fn un_autre_champ_s_ecrit_sans_toucher_a_l_adresse_de_la_source() -> Resultat {
        let (mut referentiel, seconde, fiche) = adresse_de_deux_sources()?;
        if let Some(f) = referentiel.fiche_mut(fiche) {
            f.modifier(Champ::Fonction, &["Notaire"], date(3))?;
        }

        let rapport =
            referentiel.synchroniser(seconde, &[a_l_adresse("b", EN_VRAC, "Juriste")], date(4))?;

        let ecrite = ecrit(&rapport, "b").ok_or("écriture attendue")?;
        assert!(
            ecrite.contains("TITLE:Notaire") && ecrite.contains("12 rue des lilas\\n69001"),
            "{ecrite}"
        );
        Ok(())
    }

    // [utest->req~adresse-unique-par-fiche~1]
    #[test]
    fn une_repartition_corrigee_dans_l_application_part_vers_la_source() -> Resultat {
        let (mut referentiel, source) =
            importe(Reglages::default(), &[a_l_adresse("a", EN_VRAC, "Juriste")])?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        if let Some(f) = referentiel.fiche_mut(fiche) {
            f.modifier(Champ::Adresse, &[RANGEE], date(2))?;
        }

        let rapport =
            referentiel.synchroniser(source, &[a_l_adresse("a", EN_VRAC, "Juriste")], date(3))?;

        let ecrite = ecrit(&rapport, "a").ok_or("écriture attendue")?;
        assert!(ecrite.contains(RANGEE), "{ecrite}");
        Ok(())
    }

    // [utest->req~adresse-unique-par-fiche~1]
    #[test]
    fn une_adresse_changee_dans_la_source_revient_sur_la_fiche() -> Resultat {
        let (mut referentiel, seconde, fiche) = adresse_de_deux_sources()?;
        let nouvelle = ";;3 rue du Port;Lyon;;69002;France";

        referentiel.synchroniser(seconde, &[a_l_adresse("b", nouvelle, "Juriste")], date(3))?;

        assert_eq!(
            referentiel.fiche(fiche).map(|f| f.textes(Champ::Adresse)),
            Some(vec![nouvelle.to_owned()])
        );
        Ok(())
    }

    // [utest->req~numero-unique-par-fiche~1]
    #[test]
    fn un_numero_en_double_sur_la_source_est_unique_sur_la_fiche_sans_ecriture() -> Resultat {
        let (mut referentiel, source) = importe(Reglages::default(), &[portee_en_triple()])?;
        let fiche = fiche_de(&referentiel, source, "a")?;

        let rapport = referentiel.synchroniser(source, &[portee_en_triple()], date(2))?;

        assert_eq!(
            referentiel.fiche(fiche).map(|f| f.textes(Champ::Telephone)),
            Some(vec![NUMERO.to_owned(), "0143000000".to_owned()])
        );
        assert_eq!(rapport.ecritures, []);
        Ok(())
    }

    // [utest->req~numero-unique-par-fiche~1]
    #[test]
    fn une_carte_reecrite_perd_ses_numeros_en_double_et_garde_le_plus_complet() -> Resultat {
        let (mut referentiel, source) = importe(Reglages::default(), &[portee_en_triple()])?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        if let Some(f) = referentiel.fiche_mut(fiche) {
            f.modifier(Champ::Fonction, &["Responsable"], date(2))?;
        }

        let rapport = referentiel.synchroniser(source, &[portee_en_triple()], date(3))?;

        let ecrite = ecrit(&rapport, "a").ok_or("écriture attendue")?;
        let numeros: Vec<&str> = ecrite.lines().filter(|l| l.starts_with("TEL")).collect();
        assert_eq!(
            numeros,
            [format!("TEL;TYPE=cell:{NUMERO}").as_str(), "TEL:0143000000"]
        );
        Ok(())
    }

    // [utest->req~numero-unique-par-fiche~1]
    #[test]
    fn deux_postes_d_un_meme_numero_restent_et_les_types_se_reunissent() -> Resultat {
        let carte = || {
            copie(
                "a",
                &[
                    "FN:Camille",
                    "TEL:tel:+33143000000;ext=12",
                    "TEL:tel:+33143000000;ext=34",
                    "TEL;TYPE=home:0639980000",
                    &format!("TEL;TYPE=work:{NUMERO}"),
                ],
            )
        };
        let (mut referentiel, source) = importe(Reglages::default(), &[carte()])?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        let numeros: Vec<(String, Vec<String>)> = referentiel
            .fiche(fiche)
            .ok_or("fiche attendue")?
            .valeurs(Champ::Telephone)
            .iter()
            .map(|v| (v.texte.clone(), v.types.clone()))
            .collect();

        let rapport = referentiel.synchroniser(source, &[carte()], date(2))?;

        assert_eq!(
            numeros,
            [
                ("tel:+33143000000;ext=12".to_owned(), vec![]),
                ("tel:+33143000000;ext=34".to_owned(), vec![]),
                (
                    NUMERO.to_owned(),
                    vec!["home".to_owned(), "work".to_owned()]
                ),
            ]
        );
        assert_eq!(rapport.ecritures, []);
        Ok(())
    }

    #[test]
    fn un_type_change_sur_la_source_rejoint_la_fiche_sans_ecriture() -> Resultat {
        let (mut referentiel, source) = importe(Reglages::default(), &[portee("home")])?;
        let fiche = fiche_de(&referentiel, source, "a")?;

        let rapport = referentiel.synchroniser(source, &[portee("work")], date(2))?;

        assert_eq!(
            (types_de(&referentiel, fiche), rapport.ecritures.len()),
            (vec!["work".to_owned()], 0)
        );
        Ok(())
    }

    #[test]
    fn une_source_qui_refuse_le_type_ne_le_recoit_pas_sans_fin() -> Resultat {
        let (mut referentiel, source, _) = requalifiee(Reglages::default())?;
        let mut ecritures = Vec::new();

        for tour in 3..7 {
            let rapport = referentiel.synchroniser(source, &[portee("home")], date(tour))?;
            ecritures.push(rapport.ecritures.len());
        }

        assert_eq!(ecritures, [1, 0, 0, 0]);
        Ok(())
    }

    #[test]
    fn une_source_en_lecture_seule_ne_recoit_rien_et_la_fiche_garde_son_type() -> Resultat {
        let (mut referentiel, source, fiche) = requalifiee(Reglages {
            direction: Direction::LectureSeule,
            ..Reglages::default()
        })?;

        let rapport = referentiel.synchroniser(source, &[portee("home")], date(3))?;

        assert_eq!(
            (types_de(&referentiel, fiche), rapport.ecritures.len()),
            (vec!["work".to_owned()], 0)
        );
        Ok(())
    }

    const LIBELLE: &str = "libelle:Maison de Nice, été";
    const LIGNES_LIBELLE: [&str; 3] = [
        "FN:Camille",
        "item4.TEL:+33639980000",
        "item4.X-ABLabel:Maison de Nice\\, été",
    ];

    // [utest->req~type-personnalise~1]
    #[test]
    fn un_libelle_personnalise_se_lit_de_la_source() -> Resultat {
        let (referentiel, source) = importe(Reglages::default(), &[copie("a", &LIGNES_LIBELLE)])?;

        let fiche = fiche_de(&referentiel, source, "a")?;
        assert_eq!(types_de(&referentiel, fiche), [LIBELLE]);
        Ok(())
    }

    // [utest->req~type-personnalise~1]
    #[test]
    fn un_libelle_personnalise_s_ecrit_puis_se_remplace_sans_reste() -> Resultat {
        let (mut referentiel, source, fiche) = requalifiee(Reglages::default())?;
        let mut contenu = String::new();
        for (tour, type_choisi) in [(3, LIBELLE), (4, "cell")] {
            if let Some(f) = referentiel.fiche_mut(fiche) {
                f.modifier_avec_types(
                    Champ::Telephone,
                    &[(NUMERO, &[type_choisi.to_owned()])],
                    date(tour),
                )?;
            }
            let recue = if contenu.is_empty() {
                portee("home")
            } else {
                CopieDistante {
                    uid: "a".to_owned(),
                    etag: None,
                    contenu: contenu.clone(),
                }
            };
            let rapport = referentiel.synchroniser(source, &[recue], date(tour))?;
            contenu = ecrit(&rapport, "a").ok_or("écriture attendue")?;
            if tour == 3 {
                assert!(
                    contenu.contains(&format!(
                        "item1.TEL:{NUMERO}\r\nitem1.X-ABLABEL:Maison de Nice\\, été\r\n"
                    )),
                    "{contenu}"
                );
            }
        }

        assert!(
            contenu.contains(&format!("TEL;TYPE=cell:{NUMERO}")) && !contenu.contains("X-ABLABEL"),
            "{contenu}"
        );
        Ok(())
    }

    #[test]
    fn une_fiche_reecrite_n_impose_pas_a_une_source_les_types_d_une_autre() -> Resultat {
        let (mut referentiel, _) = importe(Reglages::default(), &[portee("home")])?;
        let seconde = referentiel.sources_mut().ajouter("Autre", Version::V3);
        referentiel.synchroniser(seconde, &[portee("work")], date(2))?;
        let fiche = fiche_de(&referentiel, seconde, "a")?;
        if let Some(f) = referentiel.fiche_mut(fiche) {
            f.modifier(Champ::Fonction, &["Responsable"], date(3))?;
        }

        let rapport = referentiel.synchroniser(seconde, &[portee("work")], date(4))?;

        let ecrite = ecrit(&rapport, "a").ok_or("écriture attendue")?;
        assert!(
            ecrite.contains(&format!("TEL;TYPE=work:{NUMERO}")),
            "{ecrite}"
        );
        Ok(())
    }

    #[test]
    fn un_premier_rattachement_garde_le_type_du_serveur() -> Resultat {
        for types in [Vec::new(), vec!["work".to_owned()]] {
            let mut referentiel = Referentiel::new();
            let source = referentiel.sources_mut().ajouter("Nextcloud", Version::V3);
            let mut fiche = Fiche::nouvelle();
            fiche.modifier(Champ::NomAffiche, &["Camille"], date(1))?;
            fiche.modifier_avec_types(Champ::Telephone, &[(NUMERO, &types)], date(1))?;
            let id = referentiel.ajouter(fiche);

            for tour in 2..4 {
                let rapport = referentiel.synchroniser(source, &[portee("cell")], date(tour))?;
                assert_eq!(rapport.ecritures, []);
            }

            assert_eq!(types_de(&referentiel, id), ["cell"]);
        }
        Ok(())
    }

    #[test]
    fn un_type_change_des_deux_cotes_n_ecrase_pas_le_serveur() -> Resultat {
        let (mut referentiel, source, fiche) = requalifiee(Reglages::default())?;

        for tour in 3..5 {
            let rapport = referentiel.synchroniser(source, &[portee("cell")], date(tour))?;
            assert_eq!(rapport.ecritures, []);
        }

        assert_eq!(types_de(&referentiel, fiche), ["cell"]);
        Ok(())
    }
}

// [utest->req~relier-une-relation~1]
mod reliure_defaite {
    use super::*;
    use crate::relations::{RelationSansFiche, TypeRelation};

    const ALIX: [&str; 3] = [
        "FN:Alix",
        "item1.X-ABRELATEDNAMES:Basil",
        "item1.X-ABLabel:_$!<Friend>!$_",
    ];

    /// Alix, dont la relation « Basil » est reliée à la main à Basile, après
    /// le geste donné et une synchronisation : relations écrites et vues.
    fn apres(
        geste: impl Fn(&mut Referentiel, FicheId, FicheId) -> Resultat,
    ) -> Result<(Option<String>, usize), Box<dyn std::error::Error>> {
        let copies = [copie("a", &ALIX), copie("b", &["FN:Basile Exemple"])];
        let (mut referentiel, source) = importe(Reglages::default(), &copies)?;
        let (a, b) = (
            fiche_de(&referentiel, source, "a")?,
            fiche_de(&referentiel, source, "b")?,
        );
        let vue = RelationSansFiche {
            type_relation: Some(TypeRelation::Ami),
            nom: "Basil".to_owned(),
        };
        referentiel.relier(a, &vue, b, date(2))?;
        referentiel.synchroniser(source, &copies, date(3))?;

        geste(&mut referentiel, a, b)?;
        let rapport = referentiel.synchroniser(source, &copies, date(4))?;

        let sans_fiche = referentiel
            .fiche(a)
            .and_then(|f| f.lien(source))
            .and_then(|l| {
                let carte = lire(l.carte.as_deref()?).ok()?.into_iter().next()?;
                Some(carte.relations_sans_fiche(&l.memoire).len())
            })
            .unwrap_or_default();
        Ok((ecrit(&rapport, "a"), sans_fiche))
    }

    #[test]
    fn delier_rend_la_relation_sans_fiche_et_la_source_la_garde() -> Resultat {
        let issue = apres(|r, a, b| Ok(r.delier(a, &TypeRelation::Ami, b)?))?;

        assert_eq!(issue, (None, 1));
        Ok(())
    }

    #[test]
    fn supprimer_la_fiche_liee_laisse_la_relation_sur_la_source() -> Resultat {
        let issue =
            apres(|r, _, b| Ok(r.supprimer_fiche(b, &[], Horodatage::depuis_millis(9))?))?;

        assert_eq!(issue, (None, 1));
        Ok(())
    }
}

mod cles {
    use super::*;
    use crate::cles::ClePublique;
    use crate::stockage::Stockage;
    use base64::Engine as _;
    use base64::prelude::BASE64_STANDARD;

    fn cle(octets: &[u8]) -> ClePublique {
        ClePublique {
            empreinte: format!("{octets:02X?}"),
            octets: octets.into(),
            provenance: "Collage".to_owned(),
            date: date(1),
            verifiee: false,
        }
    }

    fn ligne(octets: &[u8]) -> String {
        format!("KEY;ENCODING=b:{}", BASE64_STANDARD.encode(octets))
    }

    // [utest->req~cles-dans-les-comptes~1]
    #[test]
    fn une_cle_ajoutee_ici_part_une_fois_puis_se_retire_de_la_source() -> Resultat {
        let nue = copie("a", &["FN:Camille Exemple"]);
        let (mut referentiel, source) = importe(Reglages::default(), std::slice::from_ref(&nue))?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        referentiel.ajouter_cle_publique(fiche, cle(&[1, 2, 3]))?;

        let envoi = referentiel.synchroniser(source, &[nue], date(2))?;
        let contenu = ecrit(&envoi, "a").ok_or("clé non envoyée")?;
        assert!(contenu.contains("AQID"), "{contenu}");

        let recue = CopieDistante {
            uid: "a".to_owned(),
            etag: None,
            contenu,
        };
        let calme = referentiel.synchroniser(source, std::slice::from_ref(&recue), date(3))?;
        assert!(calme.ecritures.is_empty() && calme.cles.is_empty());

        referentiel.retirer_cle_publique(fiche, &cle(&[1, 2, 3]).empreinte)?;
        let retrait = referentiel.synchroniser(source, &[recue], date(4))?;
        let contenu = ecrit(&retrait, "a").ok_or("retrait non envoyé")?;
        assert!(!contenu.contains("KEY"), "{contenu}");
        Ok(())
    }

    // [utest->req~cles-dans-les-comptes~1]
    #[test]
    fn une_cle_retiree_de_la_source_reste_ici_et_n_y_repart_pas() -> Resultat {
        let nue = copie("a", &["FN:Camille Exemple"]);
        let (mut referentiel, source) = importe(Reglages::default(), std::slice::from_ref(&nue))?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        referentiel.ajouter_cle_publique(fiche, cle(&[1, 2, 3]))?;
        referentiel.synchroniser(source, std::slice::from_ref(&nue), date(2))?;

        let suite = referentiel.synchroniser(source, &[nue], date(3))?;

        assert!(suite.ecritures.is_empty());
        assert_eq!(referentiel.cles_publiques(fiche).len(), 1);
        Ok(())
    }

    // [utest->req~cles-dans-les-comptes~1]
    #[test]
    fn une_cle_de_la_source_se_signale_sans_jamais_s_y_effacer() -> Resultat {
        let portee = copie("a", &["FN:Camille Exemple", &ligne(&[7, 8, 9])]);
        let mut referentiel = Referentiel::new();
        let source = referentiel.sources_mut().ajouter("Nextcloud", Version::V3);
        referentiel
            .sources_mut()
            .regler(source, Reglages::default())?;

        for jour in 1..4 {
            let rapport =
                referentiel.synchroniser(source, std::slice::from_ref(&portee), date(jour))?;
            let fiche = fiche_de(&referentiel, source, "a")?;
            assert_eq!(rapport.cles, [(fiche, vec![7, 8, 9])], "passage {jour}");
            assert!(rapport.ecritures.is_empty(), "passage {jour}");
        }
        Ok(())
    }

    // [utest->req~cles-dans-les-comptes~1]
    #[test]
    fn une_source_en_lecture_seule_ou_au_partage_reduit_ne_recoit_pas_la_cle() -> Resultat {
        for (reglages, partage) in [
            (
                Reglages {
                    direction: Direction::LectureSeule,
                    ..Reglages::default()
                },
                Partage::Tout,
            ),
            (
                Reglages::default(),
                Partage::Champs([Champ::NomAffiche].into_iter().collect()),
            ),
        ] {
            let nue = copie("a", &["FN:Camille Exemple"]);
            let (mut referentiel, source) = importe(reglages, std::slice::from_ref(&nue))?;
            referentiel.sources_mut().partager(source, partage)?;
            let fiche = fiche_de(&referentiel, source, "a")?;
            referentiel.ajouter_cle_publique(fiche, cle(&[1, 2, 3]))?;

            let rapport = referentiel.synchroniser(source, &[nue], date(2))?;

            assert!(rapport.ecritures.is_empty());
        }
        Ok(())
    }

    #[test]
    fn l_accord_des_cles_survit_a_la_base() -> Resultat {
        let nue = copie("a", &["FN:Camille Exemple"]);
        let (mut referentiel, source) = importe(Reglages::default(), std::slice::from_ref(&nue))?;
        let fiche = fiche_de(&referentiel, source, "a")?;
        referentiel.ajouter_cle_publique(fiche, cle(&[1, 2, 3]))?;
        referentiel.synchroniser(source, &[nue], date(2))?;

        let mut base = Stockage::en_memoire()?;
        base.enregistrer(&referentiel)?;

        assert_eq!(base.charger()?, referentiel);
        Ok(())
    }
}
