use super::*;
use crate::fiche::Fiche;

type Resultat = Result<(), Box<dyn std::error::Error>>;

fn date(millis: i64) -> Horodatage {
    Horodatage::depuis_millis(millis)
}

/// Référentiel de fiches nommées, et leurs identifiants dans l'ordre.
fn referentiel(noms: &[&str]) -> Result<(Referentiel, Vec<FicheId>), Box<dyn std::error::Error>> {
    let mut referentiel = Referentiel::new();
    let mut ids = Vec::new();
    for nom in noms {
        let mut fiche = Fiche::nouvelle();
        fiche.modifier(Champ::NomAffiche, &[nom], date(1))?;
        ids.push(referentiel.ajouter(fiche));
    }
    Ok((referentiel, ids))
}

fn ids(noms: usize, ids: &[FicheId]) -> Result<Vec<FicheId>, String> {
    (ids.len() == noms)
        .then(|| ids.to_vec())
        .ok_or_else(|| "fiches manquantes".to_owned())
}

mod fiche_moi {
    use super::*;

    // [utest->req~fiche-moi~1]
    #[test]
    fn la_premiere_fiche_moi_perd_cette_qualite_quand_une_autre_est_designee() -> Resultat {
        let (mut referentiel, fiches) = referentiel(&["Eric", "Camille"])?;
        let [eric, camille] = ids(2, &fiches)?[..] else {
            return Err("deux fiches attendues".into());
        };
        referentiel.designer_moi(Some(eric))?;

        referentiel.designer_moi(Some(camille))?;

        assert_eq!(referentiel.moi(), Some(camille));
        Ok(())
    }

    // [utest->req~fiche-moi~1]
    #[test]
    fn une_fiche_inconnue_n_est_pas_designee() -> Resultat {
        let (mut referentiel, _) = referentiel(&["Eric"])?;
        let inconnue = Fiche::nouvelle().id();

        let resultat = referentiel.designer_moi(Some(inconnue));

        assert_eq!(resultat, Err(ErreurRelation::FicheInconnue(inconnue)));
        Ok(())
    }

    #[test]
    fn la_fiche_moi_supprimee_n_est_plus_designee() -> Resultat {
        let (mut referentiel, fiches) = referentiel(&["Eric"])?;
        referentiel.designer_moi(fiches.first().copied())?;
        let eric = fiches.first().copied().ok_or("fiche attendue")?;

        referentiel.supprimer_fiche(eric, &[], Horodatage::depuis_millis(9))?;

        assert_eq!(referentiel.moi(), None);
        Ok(())
    }
}

mod liens {
    use super::*;

    // [utest->req~liens-types~1]
    #[test]
    fn deux_fiches_quelconques_se_lient_par_un_type_predefini() -> Resultat {
        let (mut referentiel, fiches) = referentiel(&["Camille", "Dominique"])?;
        let [camille, dominique] = ids(2, &fiches)?[..] else {
            return Err("deux fiches attendues".into());
        };

        referentiel.lier(camille, TypeRelation::Collegue, dominique, date(2))?;

        assert_eq!(
            referentiel.relations(camille),
            [Relation {
                type_relation: TypeRelation::Collegue,
                fiche: dominique
            }]
        );
        Ok(())
    }

    // [utest->req~liens-types~1]
    #[test]
    fn un_type_personnalise_garde_son_libelle() -> Resultat {
        let (mut referentiel, fiches) = referentiel(&["Camille", "Dominique"])?;
        let [camille, dominique] = ids(2, &fiches)?[..] else {
            return Err("deux fiches attendues".into());
        };

        referentiel.lier(
            camille,
            TypeRelation::depuis_texte("Parrain ; marraine"),
            dominique,
            date(2),
        )?;

        let types: Vec<String> = referentiel
            .relations(camille)
            .iter()
            .map(|r| r.type_relation.libelle().to_owned())
            .collect();
        assert_eq!(types, ["Parrain ; marraine"]);
        Ok(())
    }

    #[test]
    fn un_libelle_de_type_predefini_designe_ce_type() {
        assert_eq!(
            TypeRelation::depuis_texte("frère/SŒUR"),
            TypeRelation::FrereSoeur
        );
    }

    #[test]
    fn une_fiche_ne_se_lie_pas_a_elle_meme() -> Resultat {
        let (mut referentiel, fiches) = referentiel(&["Camille"])?;
        let camille = fiches.first().copied().ok_or("fiche attendue")?;

        let resultat = referentiel.lier(camille, TypeRelation::Ami, camille, date(2));

        assert_eq!(resultat, Err(ErreurRelation::LienSurSoi(camille)));
        Ok(())
    }

    #[test]
    fn un_lien_deja_present_n_est_pas_duplique() -> Resultat {
        let (mut referentiel, fiches) = referentiel(&["Camille", "Dominique"])?;
        let [camille, dominique] = ids(2, &fiches)?[..] else {
            return Err("deux fiches attendues".into());
        };
        referentiel.lier(camille, TypeRelation::Medecin, dominique, date(2))?;

        referentiel.lier(camille, TypeRelation::Medecin, dominique, date(3))?;

        assert_eq!(referentiel.relations(camille).len(), 1);
        Ok(())
    }

    #[test]
    fn le_texte_d_une_relation_se_relit_a_l_identique() {
        let relation = Relation {
            type_relation: TypeRelation::Personnalise(r"a;b\c".to_owned()),
            fiche: Fiche::nouvelle().id(),
        };

        assert_eq!(Relation::depuis_texte(&relation.texte()), Some(relation));
    }

    #[test]
    fn les_liens_vers_une_fiche_supprimee_disparaissent() -> Resultat {
        let (mut referentiel, fiches) = referentiel(&["Camille", "Dominique"])?;
        let [camille, dominique] = ids(2, &fiches)?[..] else {
            return Err("deux fiches attendues".into());
        };
        referentiel.lier(camille, TypeRelation::Ami, dominique, date(2))?;

        referentiel.supprimer_fiche(dominique, &[], Horodatage::depuis_millis(9))?;

        assert!(referentiel.relations(camille).is_empty());
        Ok(())
    }
}

mod reciproques {
    use super::*;

    fn montrees(referentiel: &Referentiel, fiche: FicheId) -> Vec<Relation> {
        referentiel.relations_montrees(fiche, &referentiel.liens_recus())
    }

    // [utest->req~reciproques-automatiques~2]
    #[test]
    fn le_parent_d_une_fiche_a_cette_fiche_pour_enfant() -> Resultat {
        let (mut referentiel, fiches) = referentiel(&["Alix", "Basile"])?;
        let [a, b] = ids(2, &fiches)?[..] else {
            return Err("deux fiches attendues".into());
        };

        referentiel.lier(a, TypeRelation::Parent, b, date(2))?;

        assert_eq!(
            montrees(&referentiel, b),
            [Relation {
                type_relation: TypeRelation::Enfant,
                fiche: a
            }]
        );
        Ok(())
    }

    // [utest->req~reciproques-automatiques~2]
    #[test]
    fn un_conjoint_est_conjoint_en_retour() -> Resultat {
        let (mut referentiel, fiches) = referentiel(&["Alix", "Basile"])?;
        let [a, b] = ids(2, &fiches)?[..] else {
            return Err("deux fiches attendues".into());
        };

        referentiel.lier(a, TypeRelation::Conjoint, b, date(2))?;

        assert_eq!(
            montrees(&referentiel, b),
            [Relation {
                type_relation: TypeRelation::Conjoint,
                fiche: a
            }]
        );
        Ok(())
    }

    // [utest->req~reciproques-automatiques~2]
    #[test]
    fn un_lien_ne_s_enregistre_que_sur_la_fiche_d_ou_on_le_pose() -> Resultat {
        let (mut referentiel, fiches) = referentiel(&["Alix", "Basile"])?;
        let [a, b] = ids(2, &fiches)?[..] else {
            return Err("deux fiches attendues".into());
        };

        referentiel.lier(a, TypeRelation::Parent, b, date(2))?;

        assert_eq!(referentiel.relations(a).len(), 1);
        assert!(referentiel.relations(b).is_empty());
        Ok(())
    }

    // [utest->req~reciproques-automatiques~2]
    #[test]
    fn un_type_personnalise_prend_l_inverse_declare() -> Resultat {
        let (mut referentiel, fiches) = referentiel(&["Alix", "Basile"])?;
        let [a, b] = ids(2, &fiches)?[..] else {
            return Err("deux fiches attendues".into());
        };
        let parrain = TypeRelation::depuis_texte("Parrain");
        let filleul = TypeRelation::depuis_texte("Filleul");
        referentiel.inverses_mut().declarer(&parrain, &filleul)?;

        referentiel.lier(a, parrain, b, date(2))?;

        assert_eq!(
            montrees(&referentiel, b),
            [Relation {
                type_relation: filleul,
                fiche: a
            }]
        );
        Ok(())
    }

    #[test]
    fn un_patient_declare_inverse_de_medecin_donne_sa_reciproque() -> Resultat {
        let (mut referentiel, fiches) = referentiel(&["Alix", "Basile"])?;
        let [a, b] = ids(2, &fiches)?[..] else {
            return Err("deux fiches attendues".into());
        };
        let patient = TypeRelation::depuis_texte("Patient");
        referentiel
            .inverses_mut()
            .declarer(&TypeRelation::Medecin, &patient)?;

        referentiel.lier(a, TypeRelation::Medecin, b, date(2))?;

        assert_eq!(
            montrees(&referentiel, b),
            [Relation {
                type_relation: patient,
                fiche: a
            }]
        );
        Ok(())
    }

    #[test]
    fn un_type_a_inverse_fixe_refuse_un_inverse_declare() {
        let mut inverses = Inverses::default();

        let resultat =
            inverses.declarer(&TypeRelation::Parent, &TypeRelation::depuis_texte("Tuteur"));

        assert_eq!(
            resultat,
            Err(ErreurRelation::InverseFixe("Parent".to_owned()))
        );
    }

    #[test]
    fn retirer_un_lien_retire_sa_reciproque() -> Resultat {
        let (mut referentiel, fiches) = referentiel(&["Alix", "Basile"])?;
        let [a, b] = ids(2, &fiches)?[..] else {
            return Err("deux fiches attendues".into());
        };
        referentiel.lier(a, TypeRelation::Parent, b, date(2))?;

        referentiel.delier(a, &TypeRelation::Parent, b)?;

        assert!(montrees(&referentiel, b).is_empty());
        Ok(())
    }

    // [utest->req~reciproques-automatiques~2]
    #[test]
    fn poser_le_lien_depuis_l_autre_fiche_n_en_ajoute_pas_un_second() -> Resultat {
        let (mut referentiel, fiches) = referentiel(&["Alix", "Basile"])?;
        let [a, b] = ids(2, &fiches)?[..] else {
            return Err("deux fiches attendues".into());
        };
        referentiel.lier(a, TypeRelation::Parent, b, date(2))?;

        referentiel.lier(b, TypeRelation::Enfant, a, date(3))?;

        assert!(referentiel.relations(b).is_empty());
        assert_eq!(montrees(&referentiel, a).len(), 1);
        Ok(())
    }

    // [utest->req~reciproques-automatiques~2]
    #[test]
    fn deux_personnes_peuvent_avoir_plusieurs_liens_differents() -> Resultat {
        let (mut referentiel, fiches) = referentiel(&["Alix", "Basile"])?;
        let [a, b] = ids(2, &fiches)?[..] else {
            return Err("deux fiches attendues".into());
        };
        referentiel.lier(a, TypeRelation::Conjoint, b, date(2))?;
        referentiel.lier(b, TypeRelation::Collegue, a, date(3))?;

        referentiel.delier(a, &TypeRelation::Collegue, b)?;

        let types: Vec<TypeRelation> = montrees(&referentiel, b)
            .into_iter()
            .map(|r| r.type_relation)
            .collect();
        assert_eq!(types, [TypeRelation::Conjoint]);
        Ok(())
    }

    // [utest->req~reciproques-automatiques~2]
    #[test]
    fn deux_ecritures_du_meme_lien_n_en_font_qu_un_et_partent_ensemble() -> Resultat {
        let (mut referentiel, fiches) = referentiel(&["Alix", "Basile"])?;
        let [a, b] = ids(2, &fiches)?[..] else {
            return Err("deux fiches attendues".into());
        };
        for ecriture in ["Domestic Partner", "Domestic_partner"] {
            referentiel.ajouter_relation(a, TypeRelation::depuis_texte(ecriture), b, date(2));
        }
        assert_eq!(montrees(&referentiel, a).len(), 1);

        referentiel.delier(b, &TypeRelation::Conjoint, a)?;

        assert!(referentiel.relations(a).is_empty());
        Ok(())
    }
}

mod identifiant_maitre {
    use super::*;

    // [utest->req~lien-par-identifiant-maitre~1]
    #[test]
    fn le_lien_designe_toujours_la_fiche_renommee() -> Resultat {
        let (mut referentiel, fiches) = referentiel(&["Alix", "Basile"])?;
        let [a, b] = ids(2, &fiches)?[..] else {
            return Err("deux fiches attendues".into());
        };
        referentiel.lier(a, TypeRelation::Ami, b, date(2))?;

        referentiel.fiche_mut(b).ok_or("fiche attendue")?.modifier(
            Champ::NomAffiche,
            &["Basile Renommé"],
            date(3),
        )?;

        let liees: Vec<FicheId> = referentiel.relations(a).iter().map(|r| r.fiche).collect();
        assert_eq!(liees, [b]);
        Ok(())
    }

    // [utest->req~lien-par-identifiant-maitre~1]
    #[test]
    fn la_valeur_enregistree_porte_l_identifiant_et_non_le_nom() -> Resultat {
        let (mut referentiel, fiches) = referentiel(&["Alix", "Basile"])?;
        let [a, b] = ids(2, &fiches)?[..] else {
            return Err("deux fiches attendues".into());
        };

        referentiel.lier(a, TypeRelation::Ami, b, date(2))?;

        let textes = referentiel
            .fiche(a)
            .ok_or("fiche attendue")?
            .textes(Champ::Relation);
        assert_eq!(textes, [format!("ami;{b}")]);
        Ok(())
    }
}

mod reciproques_deduites {
    use super::*;

    fn montrees(referentiel: &Referentiel, fiche: FicheId) -> Vec<Relation> {
        referentiel.relations_montrees(fiche, &referentiel.liens_recus())
    }

    /// Deux fiches, A et B, où seule A déclare un lien vers B, comme le fait
    /// un carnet qui ne l'écrit que d'un côté.
    fn a_sens_unique(
        type_relation: TypeRelation,
    ) -> Result<(Referentiel, FicheId, FicheId), Box<dyn std::error::Error>> {
        let (mut referentiel, fiches) = referentiel(&["A", "B"])?;
        let [a, b] = ids(2, &fiches)?[..] else {
            return Err("deux fiches attendues".into());
        };
        referentiel.ajouter_relation(a, type_relation, b, date(2));
        Ok((referentiel, a, b))
    }

    // [utest->req~reciproques-deduites~1]
    #[test]
    fn un_lien_a_sens_unique_se_montre_des_deux_cotes_sans_s_enregistrer() -> Resultat {
        for (declare, deduit) in [
            (TypeRelation::Parent, TypeRelation::Enfant),
            (
                TypeRelation::depuis_texte("DOMESTIC_PARTNER"),
                TypeRelation::depuis_texte("DOMESTIC_PARTNER"),
            ),
        ] {
            let (referentiel, a, b) = a_sens_unique(declare)?;

            assert_eq!(
                montrees(&referentiel, b),
                [Relation {
                    type_relation: deduit,
                    fiche: a
                }]
            );
            assert!(referentiel.relations(b).is_empty());
        }
        Ok(())
    }

    // [utest->req~reciproques-deduites~1]
    #[test]
    fn tout_type_a_son_inverse_et_l_inverse_d_un_type_inconnu_se_lit() -> Resultat {
        for (declare, deduit) in [
            ("Médecin", "Patient"),
            ("Dentiste", "Patient"),
            ("Manager", "Collaborateur"),
            ("Assistant", "Manager"),
            ("Relative", "Relative"),
            ("Filleul", "Parrain"),
            ("Nièce", "Oncle ou tante"),
            ("Oncle ou tante", "Neveu ou nièce"),
            ("Beau-frère", "Beau-frère ou belle-sœur"),
            ("Témoin", "Témoin de"),
            ("Témoin de", "Témoin"),
        ] {
            let (referentiel, _, b) = a_sens_unique(TypeRelation::depuis_texte(declare))?;

            let types: Vec<String> = montrees(&referentiel, b)
                .iter()
                .map(|r| r.type_relation.libelle().to_owned())
                .collect();
            assert_eq!(types, [deduit], "{declare}");
        }
        Ok(())
    }

    // [utest->req~categories-de-liens~1]
    #[test]
    fn un_lien_et_son_inverse_ont_la_meme_categorie() {
        let types = TypeRelation::PREDEFINIS
            .into_iter()
            .chain(TypeRelation::USUELS.map(TypeRelation::depuis_texte))
            .chain(SOIGNANTS.map(TypeRelation::depuis_texte));

        for type_relation in types {
            let categorie = type_relation.categorie();
            assert_ne!(categorie, Categorie::Autres, "{type_relation:?}");
            assert_eq!(
                type_relation.inverse_naturel().categorie(),
                categorie,
                "{type_relation:?}"
            );
        }
    }

    // [utest->req~reciproques-deduites~1]
    #[test]
    fn un_inverse_declare_l_emporte_sur_l_inverse_naturel() -> Resultat {
        let (mut referentiel, _, b) = a_sens_unique(TypeRelation::Medecin)?;
        let client = TypeRelation::depuis_texte("Client suivi");
        referentiel
            .inverses_mut()
            .declarer(&TypeRelation::Medecin, &client)?;

        let vues = montrees(&referentiel, b);

        assert_eq!(vues.first().map(|r| &r.type_relation), Some(&client));
        Ok(())
    }

    // [utest->req~reciproques-deduites~1]
    #[test]
    fn un_lien_equivalent_deja_porte_n_est_pas_double() -> Resultat {
        let (mut referentiel, a, b) = a_sens_unique(TypeRelation::Conjoint)?;
        let partenaire = TypeRelation::depuis_texte("DOMESTIC_PARTNER");
        referentiel.ajouter_relation(b, partenaire, a, date(3));

        assert_eq!(montrees(&referentiel, b), referentiel.relations(b));
        assert_eq!(montrees(&referentiel, a), referentiel.relations(a));
        Ok(())
    }

    // [utest->req~reciproques-deduites~1]
    #[test]
    fn un_autre_lien_vers_la_meme_personne_n_empeche_pas_la_reciproque() -> Resultat {
        let (mut referentiel, a, b) = a_sens_unique(TypeRelation::Parent)?;
        referentiel.ajouter_relation(b, TypeRelation::Collegue, a, date(3));

        let types: Vec<TypeRelation> = montrees(&referentiel, b)
            .into_iter()
            .map(|r| r.type_relation)
            .collect();

        assert_eq!(types, [TypeRelation::Collegue, TypeRelation::Enfant]);
        Ok(())
    }

    // [utest->req~reciproques-deduites~1]
    #[test]
    fn deux_types_de_meme_inverse_ne_montrent_pas_le_lien_deux_fois() -> Resultat {
        for (aller, retour) in [
            ("Marraine", "Filleul"),
            ("Tante", "Neveu ou nièce"),
            ("Responsable", "Collaborateur"),
            ("Assistant", "Manager"),
        ] {
            let (mut referentiel, a, b) = a_sens_unique(TypeRelation::depuis_texte(aller))?;
            referentiel.ajouter_relation(b, TypeRelation::depuis_texte(retour), a, date(3));

            assert_eq!(
                montrees(&referentiel, a),
                referentiel.relations(a),
                "{aller}"
            );
            assert_eq!(
                montrees(&referentiel, b),
                referentiel.relations(b),
                "{aller}"
            );
        }
        Ok(())
    }

    // [utest->req~reciproques-deduites~1]
    #[test]
    fn retirer_un_lien_garde_la_reciproque_qu_un_autre_justifie() -> Resultat {
        let marraine = TypeRelation::depuis_texte("Marraine");
        let parrain = TypeRelation::depuis_texte("Parrain");
        let (mut referentiel, a, b) = a_sens_unique(marraine.clone())?;
        referentiel.ajouter_relation(a, parrain.clone(), b, date(3));
        referentiel.ajouter_relation(b, TypeRelation::depuis_texte("Filleul"), a, date(3));

        referentiel.delier(a, &parrain, b)?;

        assert_eq!(referentiel.relations(b).len(), 1);
        referentiel.delier(a, &marraine, b)?;
        assert!(referentiel.relations(b).is_empty());
        Ok(())
    }

    // [utest->req~reciproques-deduites~1]
    #[test]
    fn retirer_une_reciproque_deduite_retire_le_lien_qui_la_porte() -> Resultat {
        for declare in [
            "Parent",
            "Assistant",
            "Marraine",
            "DOMESTIC_PARTNER",
            "Témoin",
        ] {
            let (mut referentiel, a, b) = a_sens_unique(TypeRelation::depuis_texte(declare))?;
            let vues = montrees(&referentiel, b);
            let deduite = vues.first().ok_or("réciproque attendue")?;

            referentiel.delier(b, &deduite.type_relation, a)?;

            assert!(referentiel.relations(a).is_empty(), "{declare}");
            assert!(montrees(&referentiel, b).is_empty(), "{declare}");
        }
        Ok(())
    }

    // [utest->req~reciproques-deduites~1]
    #[test]
    fn qui_se_dit_lie_a_moi_compte_parmi_les_proches() -> Resultat {
        let (mut referentiel, a, b) = a_sens_unique(TypeRelation::Parent)?;
        referentiel.designer_moi(Some(b))?;

        assert_eq!(referentiel.proches(), [a]);
        Ok(())
    }
}

mod proches {
    use super::*;

    #[test]
    fn les_proches_sont_les_fiches_liees_a_la_fiche_moi() -> Resultat {
        let (mut referentiel, fiches) = referentiel(&["Eric", "Camille", "Dominique"])?;
        let [eric, camille, dominique] = ids(3, &fiches)?[..] else {
            return Err("trois fiches attendues".into());
        };
        referentiel.designer_moi(Some(eric))?;
        referentiel.lier(eric, TypeRelation::Conjoint, camille, date(2))?;
        referentiel.lier(dominique, TypeRelation::Ami, camille, date(2))?;

        assert_eq!(referentiel.proches(), [camille]);
        Ok(())
    }

    #[test]
    fn sans_fiche_moi_il_n_y_a_pas_de_proches() -> Resultat {
        let (mut referentiel, fiches) = referentiel(&["Camille", "Dominique"])?;
        let [camille, dominique] = ids(2, &fiches)?[..] else {
            return Err("deux fiches attendues".into());
        };
        referentiel.lier(camille, TypeRelation::Ami, dominique, date(2))?;

        assert!(referentiel.proches().is_empty());
        Ok(())
    }
}

mod ressemblance {
    use super::*;

    /// Noms proposés pour une relation portée par la première fiche.
    fn proposes(nom: &str, noms: &[&str]) -> Result<Vec<String>, Box<dyn std::error::Error>> {
        let (referentiel, fiches) = referentiel(noms)?;
        let porteuse = *fiches.first().ok_or("une fiche attendue")?;
        Ok(referentiel
            .fiches_ressemblantes(porteuse, nom)
            .into_iter()
            .filter_map(|id| referentiel.fiche(id))
            .flat_map(|f| f.textes(Champ::NomAffiche))
            .collect())
    }

    // [utest->req~relier-une-relation~1]
    #[test]
    fn un_nom_se_propose_malgre_l_ordre_la_casse_les_accents_et_une_faute() -> Resultat {
        let noms = ["Alix", "Zoé Fictive", "Élodie FICTIFE", "Basile Autre"];

        assert_eq!(
            proposes("fictive elodie", &noms)?,
            ["Élodie FICTIFE", "Zoé Fictive"]
        );
        Ok(())
    }

    // [utest->req~relier-une-relation~1]
    #[test]
    fn un_prenom_seul_propose_les_noms_qui_le_contiennent_sauf_la_porteuse() -> Resultat {
        let noms = [
            "Marine Porteuse",
            "Marine De La Fictive",
            "Marin Fictif",
            "Paul",
        ];

        assert_eq!(
            proposes("Marine", &noms)?,
            ["Marin Fictif", "Marine De La Fictive"]
        );
        Ok(())
    }

    // [utest->req~relier-une-relation~1]
    #[test]
    fn deux_mots_courts_ne_se_rejoignent_pas_a_une_lettre_pres() -> Resultat {
        assert!(proposes("Léa", &["Alix", "Léo"])?.is_empty());
        Ok(())
    }
}
