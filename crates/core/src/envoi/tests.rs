// [utest->req~ecriture-vers-les-comptes~1]
// [utest->req~partage-par-contact~1]
use super::*;
use crate::import::RelationLue;

type Essai = Result<(), Box<dyn std::error::Error>>;

fn date(millis: i64) -> Horodatage {
    Horodatage::depuis_millis(millis)
}

fn valeur(champ: Champ, texte: &str, types: &[&str]) -> ValeurLue {
    ValeurLue {
        champ,
        texte: texte.to_owned(),
        types: types.iter().map(|t| (*t).to_owned()).collect(),
    }
}

/// Alice, telle que la porte le compte.
fn alice() -> ContactLu {
    ContactLu {
        uid: "local-1".to_owned(),
        valeurs: vec![
            valeur(Champ::NomAffiche, "Alice Martin", &[]),
            valeur(Champ::Telephone, "06 39 98 00 00", &["cell"]),
            valeur(Champ::Email, "alice@example.org", &["home"]),
        ],
        dates: Vec::new(),
        relations: vec![RelationLue {
            libelle: "Ami".to_owned(),
            nom: "Bob".to_owned(),
        }],
    }
}

struct Banc {
    referentiel: Referentiel,
    source: SourceId,
    fiche: FicheId,
}

/// Compte importé, dont l'écriture est allumée sans partage.
fn banc() -> Result<Banc, Box<dyn std::error::Error>> {
    let mut referentiel = Referentiel::new();
    let source = referentiel.ajouter_source_import("Google")?;
    referentiel.importer_contacts(source, &[alice()], date(1))?;
    referentiel.ecrire_vers_le_compte(source, true)?;
    let fiche = referentiel.fiches().next().ok_or("aucune fiche")?.id();
    Ok(Banc {
        referentiel,
        source,
        fiche,
    })
}

impl Banc {
    fn modifier(&mut self, champ: Champ, textes: &[&str]) -> Essai {
        self.referentiel
            .fiche_mut(self.fiche)
            .ok_or("fiche disparue")?
            .modifier(champ, textes, date(2))?;
        Ok(())
    }

    fn partager(&mut self, partage: Partage) -> Essai {
        Ok(self
            .referentiel
            .partager_fiche(self.fiche, self.source, Some(partage))?)
    }

    /// Prépare l'envoi et le dit réussi.
    fn envoyer(
        &mut self,
        contacts: &[ContactLu],
    ) -> Result<Vec<EcritureContact>, Box<dyn std::error::Error>> {
        let (rapport, ecritures) =
            self.referentiel
                .preparer_envoi(self.source, contacts, date(3))?;
        for ecriture in &ecritures {
            self.referentiel
                .reporter_envoi(self.source, &rapport, ecriture, Some("local-9"));
        }
        Ok(ecritures)
    }
}

const NOUVEAU: &str = "+33 6 39 98 11 11";

#[test]
fn un_compte_dont_l_ecriture_est_eteinte_ne_recoit_rien() -> Essai {
    let mut banc = banc()?;
    banc.referentiel.ecrire_vers_le_compte(banc.source, false)?;
    banc.partager(Partage::des_comptes())?;
    banc.modifier(Champ::Email, &["neuf@example.org"])?;

    assert_eq!(banc.envoyer(&[alice()])?, []);
    Ok(())
}

#[test]
fn un_compte_allume_n_ecrit_aucun_contact_non_designe() -> Essai {
    let mut banc = banc()?;
    banc.modifier(Champ::Email, &["neuf@example.org"])?;

    assert_eq!(banc.envoyer(&[alice()])?, []);
    Ok(())
}

#[test]
fn un_contact_designe_ne_recoit_que_la_valeur_changee() -> Essai {
    let mut banc = banc()?;
    banc.partager(Partage::des_comptes())?;
    banc.modifier(Champ::Telephone, &["06 39 98 00 00", NOUVEAU])?;

    let ecritures = banc.envoyer(&[alice()])?;

    assert_eq!(
        ecritures,
        [EcritureContact {
            uid: "local-1".to_owned(),
            geste: Geste::Modifier(vec![Changement::Ajouter(valeur(
                Champ::Telephone,
                NOUVEAU,
                &[]
            ))]),
        }]
    );
    Ok(())
}

#[test]
fn une_valeur_unique_se_remplace() -> Essai {
    let mut banc = banc()?;
    banc.partager(Partage::des_comptes())?;
    banc.modifier(Champ::NomAffiche, &["Alice Durand"])?;

    let ecritures = banc.envoyer(&[alice()])?;

    let Some(Geste::Modifier(changements)) = ecritures.first().map(|e| &e.geste) else {
        return Err("aucune modification".into());
    };
    assert!(changements.contains(&Changement::Remplacer {
        avant: valeur(Champ::NomAffiche, "Alice Martin", &[]),
        apres: valeur(Champ::NomAffiche, "Alice Durand", &[]),
    }));
    Ok(())
}

#[test]
fn une_valeur_retiree_l_est_aussi_du_compte() -> Essai {
    let mut banc = banc()?;
    banc.partager(Partage::des_comptes())?;
    banc.modifier(Champ::Email, &[])?;

    let ecritures = banc.envoyer(&[alice()])?;

    assert_eq!(
        ecritures.first().map(|e| &e.geste),
        Some(&Geste::Modifier(vec![Changement::Retirer(valeur(
            Champ::Email,
            "alice@example.org",
            &["home"]
        ))]))
    );
    Ok(())
}

#[test]
fn un_champ_non_partage_reste_dans_l_application() -> Essai {
    let mut banc = banc()?;
    banc.partager(Partage::Champs(BTreeSet::from([Champ::Telephone])))?;
    banc.modifier(Champ::Telephone, &["06 39 98 00 00", NOUVEAU])?;
    banc.modifier(Champ::Email, &["secret@example.org"])?;
    banc.modifier(Champ::Note, &["privé"])?;

    let ecritures = banc.envoyer(&[alice()])?;

    let texte = format!("{ecritures:?}");
    assert!(texte.contains(NOUVEAU));
    assert!(!texte.contains("secret") && !texte.contains("privé"));
    let fiche = banc.referentiel.fiche(banc.fiche).ok_or("fiche disparue")?;
    assert_eq!(fiche.textes(Champ::Email), ["secret@example.org"]);
    Ok(())
}

#[test]
fn un_envoi_reussi_ne_se_repete_pas() -> Essai {
    let mut banc = banc()?;
    banc.partager(Partage::des_comptes())?;
    banc.modifier(Champ::Telephone, &["06 39 98 00 00", NOUVEAU])?;
    banc.envoyer(&[alice()])?;
    let mut ecrite = alice();
    ecrite.valeurs.push(valeur(Champ::Telephone, NOUVEAU, &[]));

    assert_eq!(banc.envoyer(&[ecrite])?, []);
    let fiche = banc.referentiel.fiche(banc.fiche).ok_or("fiche disparue")?;
    assert_eq!(fiche.textes(Champ::Telephone).len(), 2);
    Ok(())
}

#[test]
fn un_envoi_refuse_repart_sans_perdre_la_saisie() -> Essai {
    let mut banc = banc()?;
    banc.partager(Partage::des_comptes())?;
    banc.modifier(Champ::Telephone, &["06 39 98 00 00", NOUVEAU])?;
    let (rapport, ecritures) = banc
        .referentiel
        .preparer_envoi(banc.source, &[alice()], date(3))?;
    let ecriture = ecritures.first().ok_or("aucune écriture")?;
    banc.referentiel
        .reporter_envoi(banc.source, &rapport, ecriture, None);

    let (_, reparties) = banc
        .referentiel
        .preparer_envoi(banc.source, &[alice()], date(4))?;

    assert_eq!(reparties, ecritures);
    Ok(())
}

#[test]
fn ce_qui_change_dans_le_compte_est_repris_avant_l_envoi() -> Essai {
    let mut banc = banc()?;
    banc.partager(Partage::des_comptes())?;
    banc.modifier(Champ::Telephone, &["06 39 98 00 00", NOUVEAU])?;
    let mut lue = alice();
    lue.valeurs.retain(|v| v.champ != Champ::Email);
    lue.valeurs
        .push(valeur(Champ::Email, "alice@example.com", &["home"]));

    let ecritures = banc.envoyer(&[lue])?;

    let fiche = banc.referentiel.fiche(banc.fiche).ok_or("fiche disparue")?;
    assert_eq!(fiche.textes(Champ::Email), ["alice@example.com"]);
    assert!(!format!("{ecritures:?}").contains("alice@"));
    Ok(())
}

#[test]
fn un_contact_neuf_dans_le_compte_ne_defait_pas_un_envoi() -> Essai {
    let mut banc = banc()?;
    banc.partager(Partage::des_comptes())?;
    banc.modifier(Champ::Telephone, &["06 39 98 00 00", NOUVEAU])?;
    let bob = ContactLu {
        uid: "local-2".to_owned(),
        valeurs: vec![valeur(Champ::NomAffiche, "Bob", &[])],
        ..ContactLu::default()
    };

    banc.envoyer(&[alice(), bob])?;

    let fiche = banc.referentiel.fiche(banc.fiche).ok_or("fiche disparue")?;
    assert_eq!(fiche.textes(Champ::Telephone).len(), 2);
    Ok(())
}

#[test]
fn deux_ecritures_d_un_meme_numero_restent_au_compte() -> Essai {
    let mut banc = banc()?;
    banc.partager(Partage::des_comptes())?;
    let mut lue = alice();
    lue.valeurs
        .push(valeur(Champ::Telephone, "+33639980000", &["cell"]));
    banc.modifier(Champ::Note, &["Une note"])?;

    let ecritures = banc.envoyer(&[lue])?;

    assert_eq!(
        ecritures.first().map(|e| &e.geste),
        Some(&Geste::Modifier(vec![Changement::Ajouter(valeur(
            Champ::Note,
            "Une note",
            &[]
        ))]))
    );
    Ok(())
}

#[test]
fn une_fiche_ajoutee_a_un_compte_y_est_creee_puis_suivie() -> Essai {
    let mut banc = banc()?;
    let id = banc.referentiel.ajouter(crate::fiche::Fiche::nouvelle());
    banc.referentiel
        .fiche_mut(id)
        .ok_or("fiche disparue")?
        .modifier(Champ::NomAffiche, &["Chloé Petit"], date(2))?;
    banc.referentiel.ajouter_a_la_source(id, banc.source)?;

    let ecritures = banc.envoyer(&[alice()])?;

    assert!(
        matches!(&ecritures[..], [e] if matches!(&e.geste, Geste::Creer(v)
        if v.iter().any(|v| v.texte == "Chloé Petit")))
    );
    let lien = banc
        .referentiel
        .fiche(id)
        .and_then(|f| f.lien(banc.source))
        .ok_or("lien disparu")?;
    assert_eq!(lien.uid, "local-9");
    Ok(())
}

// [utest->req~copie-en-masse~1]
#[test]
fn une_copie_en_masse_ne_double_pas_les_fiches_deja_presentes() -> Essai {
    let mut banc = banc()?;
    let neuves = [(); 2].map(|()| banc.referentiel.ajouter(crate::fiche::Fiche::nouvelle()));
    // La troisième y est déjà, la dernière a disparu entre-temps.
    let voulues = BTreeSet::from([neuves[0], neuves[1], banc.fiche, FicheId::nouveau()]);

    let comptes = [(); 2].map(|()| {
        banc.referentiel
            .copier_vers_la_source(&voulues, banc.source)
            .ok()
    });

    assert_eq!(comptes, [Some(2), Some(0)]);
    Ok(())
}

// [utest->req~copie-en-masse~1]
#[test]
fn une_fiche_presente_ailleurs_n_est_pas_dans_ce_seul_compte() -> Essai {
    let mut banc = banc()?;
    let seules = |banc: &Banc| banc.referentiel.seulement_dans(banc.source).count();
    let avant = seules(&banc);

    let autre = banc
        .referentiel
        .sources_mut()
        .ajouter("Autre", crate::vcard::Version::V4);
    banc.referentiel
        .fiche_mut(banc.fiche)
        .ok_or("fiche disparue")?
        .lier(crate::fiche::Lien::new(autre, "ailleurs".to_owned()));

    assert_eq!((avant, seules(&banc)), (1, 0));
    Ok(())
}

// [utest->req~copie-en-masse~1]
#[test]
fn une_copie_en_masse_vers_un_compte_en_lecture_est_refusee() -> Essai {
    let mut banc = banc()?;
    banc.referentiel.ecrire_vers_le_compte(banc.source, false)?;

    let refus = banc
        .referentiel
        .copier_vers_la_source(&BTreeSet::from([banc.fiche]), banc.source);

    assert_eq!(refus, Err(ErreurPartage::LectureSeule(banc.source)));
    Ok(())
}

#[test]
fn une_fiche_retiree_d_un_compte_y_est_supprimee_et_reste_dans_l_application() -> Essai {
    let mut banc = banc()?;
    banc.referentiel
        .retirer_de_la_source(banc.fiche, banc.source)?;

    let ecritures = banc.envoyer(&[alice()])?;

    assert_eq!(ecritures.first().map(|e| &e.geste), Some(&Geste::Supprimer));
    assert!(banc.referentiel.fiche(banc.fiche).is_some());
    Ok(())
}

#[test]
fn une_fiche_ne_se_retire_pas_d_un_compte_en_lecture() -> Essai {
    let mut banc = banc()?;
    banc.referentiel.ecrire_vers_le_compte(banc.source, false)?;

    let refus = banc
        .referentiel
        .retirer_de_la_source(banc.fiche, banc.source);

    assert_eq!(refus, Err(ErreurPartage::LectureSeule(banc.source)));
    Ok(())
}

#[test]
fn une_fiche_supprimee_ne_l_est_pas_d_un_compte_ou_rien_n_est_partage() -> Essai {
    let banc = banc()?;

    assert_eq!(banc.referentiel.sources_de_suppression(banc.fiche)?, []);
    Ok(())
}

#[test]
fn l_apercu_compte_sans_rien_changer() -> Essai {
    let mut banc = banc()?;
    banc.modifier(Champ::Telephone, &["06 39 98 00 00", NOUVEAU])?;
    let avant = banc.referentiel.clone();

    let apercu =
        banc.referentiel
            .apercu_envoi(banc.source, &[alice()], Partage::des_comptes(), date(3))?;

    assert_eq!(apercu.modifies, [banc.fiche]);
    assert_eq!(apercu.champs, BTreeMap::from([(Champ::Telephone, 1)]));
    assert_eq!(banc.referentiel, avant);
    Ok(())
}

#[test]
fn une_relation_ne_part_jamais() -> Essai {
    let mut banc = banc()?;
    banc.partager(Partage::Tout)?;
    banc.modifier(Champ::Note, &["Une note"])?;

    let ecritures = banc.envoyer(&[alice()])?;

    assert!(!format!("{ecritures:?}").contains("Relation"));
    let lien = banc
        .referentiel
        .fiche(banc.fiche)
        .and_then(|f| f.lien(banc.source))
        .ok_or("lien")?;
    assert_eq!(lien.partage, Some(Partage::des_comptes()));
    Ok(())
}

#[test]
fn le_partage_survit_a_l_enregistrement() -> Essai {
    let mut banc = banc()?;
    let partage = Partage::Champs(BTreeSet::from([Champ::Telephone, Champ::Email]));
    banc.partager(partage.clone())?;
    let mut stockage = crate::stockage::Stockage::en_memoire()?;
    stockage.enregistrer(&banc.referentiel)?;

    let relu = stockage.charger()?;

    let source = relu.sources().source(banc.source).ok_or("source")?;
    let lien = relu
        .fiche(banc.fiche)
        .and_then(|f| f.lien(banc.source))
        .ok_or("lien")?;
    assert_eq!(
        (&source.partage, &lien.partage),
        (&Partage::rien(), &Some(partage))
    );
    Ok(())
}
