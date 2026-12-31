// [utest->req~export-vcard-complet~1]
// [utest->req~import-d-un-fichier-vcard~1]
use super::*;
use crate::champ::{Provenance, Valeur};
use crate::cles::ClePublique;
use crate::dates::{Date, DateDeFiche, TypeDate};
use crate::fiche::Fiche;
use crate::relations::TypeRelation;

type Essai = Result<(), Box<dyn std::error::Error>>;

const JPEG: &[u8] = &[0xFF, 0xD8, 0xFF, 0xE0, 1, 2, 3];

fn date() -> Horodatage {
    Horodatage::depuis_millis(1)
}

/// Alice, qui use de tout, et Bruno, son frère.
fn carnet() -> Result<(Referentiel, FicheId, FicheId), Box<dyn std::error::Error>> {
    let mut referentiel = Referentiel::new();
    let mut alice = Fiche::nouvelle();
    alice.modifier(Champ::NomAffiche, &["Alice Martin"], date())?;
    alice.modifier(Champ::NomStructure, &["Martin;Alice;;;"], date())?;
    alice.modifier(Champ::Note, &["Allergie : noix, œufs ;\nà revoir"], date())?;
    alice.modifier(Champ::Groupes, &["Chorale/Altos", "Voisins"], date())?;
    alice.modifier(Champ::Anniversaire, &["--04-12"], date())?;
    let fete = DateDeFiche {
        type_date: TypeDate::Fete,
        date: Date::lire("2020-05-03").ok_or("date")?,
    };
    alice.modifier(Champ::Dates, &[&fete.texte()], date())?;
    alice.definir_multivalue(
        Champ::Telephone,
        vec![
            Valeur::new("+33639980001", Provenance::referentiel(date())).avec_types(["cell"]),
            Valeur::new("+33639980002", Provenance::referentiel(date()))
                .avec_types(["libelle:Atelier"]),
        ],
    );
    let alice = referentiel.ajouter(alice);
    let mut bruno = Fiche::nouvelle();
    bruno.modifier(Champ::NomAffiche, &["Bruno Martin"], date())?;
    let bruno = referentiel.ajouter(bruno);
    referentiel.lier(alice, TypeRelation::FrereSoeur, bruno, date())?;
    referentiel.declarer_canal(alice, TypeCanal::Signal, "+33639980001")?;
    referentiel.declarer_canal(alice, TypeCanal::Autre("Discord".to_owned()), "alice;m")?;
    referentiel.classer_canaux(alice, Contexte::Pro, vec!["discord:alice;m".to_owned()])?;
    referentiel.annoter_canal(alice, "discord:alice;m", "le soir, pas avant 18 h")?;
    referentiel.marquer_favori(alice, true)?;
    referentiel.archiver(alice, true)?;
    referentiel.regler_rythme(alice, Some(30))?;
    let photo = referentiel.proposer_photo(alice, JPEG.to_vec(), "Galerie", date())?;
    referentiel.retenir_photo(alice, Some(photo))?;
    referentiel.ajouter_cle_publique(
        alice,
        ClePublique {
            empreinte: "AB".to_owned(),
            octets: vec![0x99, 1, 2].into(),
            provenance: "Collage".to_owned(),
            date: date(),
            verifiee: false,
        },
    )?;
    Ok((referentiel, alice, bruno))
}

fn tout(referentiel: &Referentiel, version: Version) -> String {
    let ids: Vec<FicheId> = referentiel.fiches().map(Fiche::id).collect();
    referentiel.exporter(&ids, version, &BTreeMap::new())
}

fn nommee<'a>(referentiel: &'a Referentiel, nom: &str) -> Result<&'a Fiche, String> {
    referentiel
        .fiches()
        .find(|f| f.textes(Champ::NomAffiche) == [nom])
        .ok_or_else(|| format!("{nom} absent"))
}

#[test]
fn un_carnet_exporte_puis_importe_ailleurs_est_entier() -> Essai {
    let (origine, alice, _) = carnet()?;
    let mut ailleurs = Referentiel::new();

    let import = ailleurs.importer_fichier("contacts.vcf", &tout(&origine, Version::V4), date())?;

    assert_eq!(
        (import.creees, import.decisions, import.illisibles),
        (2, 0, 0)
    );
    let (avant, apres) = (
        origine.fiche(alice).ok_or("alice")?,
        nommee(&ailleurs, "Alice Martin")?,
    );
    for champ in Champ::TOUS {
        if champ != Champ::Relation {
            let valeurs = |f: &Fiche| -> Vec<(String, Vec<String>)> {
                let siennes = f.valeurs(champ).iter();
                siennes
                    .map(|v| (v.texte.clone(), v.types.clone()))
                    .collect()
            };
            assert_eq!(valeurs(avant), valeurs(apres), "{champ:?}");
        }
    }
    let id = apres.id();
    let bruno = nommee(&ailleurs, "Bruno Martin")?.id();
    let liees: Vec<FicheId> = ailleurs.relations(id).iter().map(|r| r.fiche).collect();
    assert_eq!(liees, [bruno]);
    assert_eq!(ailleurs.canaux_de(id), origine.canaux_de(alice));
    assert_eq!(ailleurs.suivi(id), origine.suivi(alice));
    let photo = ailleurs.album(id).and_then(|a| a.retenue());
    assert_eq!(photo.map(|p| &*p.octets), Some(JPEG));
    assert_eq!(import.cles, [(id, vec![0x99, 1, 2])]);
    Ok(())
}

// [utest->req~contact-sans-nom~1]
#[test]
fn un_contact_sans_nom_le_reste_apres_l_export_et_l_import() -> Essai {
    let mut referentiel = Referentiel::new();
    for (champ, texte) in [
        (Champ::Telephone, "+33639980000"),
        (Champ::Email, "sans@example.org"),
        (Champ::Note, "ni nom, ni adresse"),
    ] {
        let mut fiche = Fiche::nouvelle();
        fiche.modifier(champ, &[texte], date())?;
        referentiel.ajouter(fiche);
    }

    for version in [Version::V3, Version::V4] {
        let fichier = tout(&referentiel, version);
        assert!(fichier.contains("FN:+33639980000"), "{fichier}");
        let mut ailleurs = Referentiel::new();
        ailleurs.importer_fichier("carnet.vcf", &fichier, date())?;

        assert_eq!(ailleurs.fiches().count(), 3);
        for fiche in ailleurs.fiches() {
            assert!(fiche.valeurs(Champ::NomAffiche).is_empty());
            assert!(fiche.valeurs(Champ::NomStructure).is_empty());
        }
    }
    Ok(())
}

#[test]
fn son_propre_export_relu_ne_change_ni_ne_double_rien() -> Essai {
    let (mut referentiel, ..) = carnet()?;
    let texte = tout(&referentiel, Version::V4);

    let import = referentiel.importer_fichier("contacts.vcf", &texte, date())?;

    assert_eq!(
        (import.creees, import.rattachees, import.decisions),
        (0, 2, 0)
    );
    // La photo et la clé peuvent changer de place dans la carte.
    let lignes = |texte: &str| -> BTreeSet<String> { texte.lines().map(str::to_owned).collect() };
    let relu = tout(&referentiel, Version::V4);
    assert_eq!(lignes(&relu), lignes(&texte));
    assert_eq!(relu.lines().count(), texte.lines().count());
    Ok(())
}

#[test]
fn ce_que_le_coeur_n_interprete_pas_traverse_l_import_et_l_export() -> Essai {
    let texte = "BEGIN:VCARD\r\nVERSION:3.0\r\nUID:a\r\nFN:Alix\r\nN:;Alix;;;\r\n\
        item1.TEL:0639980003\r\nitem1.X-ABLabel:Chalet\r\nitem2.X-RADIO:F4ABC\r\n\
        item2.X-ABLabel:Relais\r\nTITLE:Luthière\r\nTITLE:Formatrice\r\nNICKNAME:Lix\r\nEND:VCARD\r\n";
    let mut referentiel = Referentiel::new();
    referentiel.importer_fichier("un.vcf", texte, date())?;
    referentiel.importer_fichier("deux.vcf", &texte.replace("UID:a", "UID:b"), date())?;

    let ecrit = tout(&referentiel, Version::V3);

    for ligne in [
        "X-RADIO:F4ABC",
        "LABEL:Relais",
        "LABEL:Chalet",
        "TITLE:Formatrice",
        "NICKNAME:Lix",
    ] {
        assert_eq!(ecrit.matches(ligne).count(), 1, "{ligne} dans {ecrit}");
    }
    Ok(())
}

#[test]
fn une_carte_illisible_ne_fait_pas_perdre_les_autres() -> Essai {
    let texte = "\u{feff}BEGIN:VCARD\nVERSION:4.0\nFN:Alix\nEND:VCARD\n\
        BEGIN:VCARD\nVERSION:4.0\nsans deux points\nEND:VCARD\n\
        BEGIN:VCARD\nVERSION:4.0\nFN:Basile\nEND:VCARD\nBEGIN:VCARD\nVERSION:4.0\nFN:Coup";
    let mut referentiel = Referentiel::new();
    let import = referentiel.importer_fichier("contacts.vcf", texte, date())?;
    assert_eq!((import.creees, import.illisibles), (2, 2));
    let vide = referentiel.importer_fichier("note.txt", "bonjour", date());
    assert_eq!(vide, Err(ErreurFichier::Vide));
    Ok(())
}

#[test]
fn une_carte_2_1_se_lit_accents_et_photo_compris() -> Essai {
    let texte = "BEGIN:VCARD\r\nVERSION:2.1\r\n\
        N;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:L=C3=A9ger;Zo=C3=A9;;;\r\n\
        FN;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:Zo=C3=A9 L=C3=\r\n=A9ger\r\n\
        TEL;CELL;PREF:0639980004\r\nADR;HOME:;;1 rue des Lilas, bât. B;Ville;;72000;\r\n\
        NOTE;ENCODING=QUOTED-PRINTABLE:une=0D=0Adeux\r\n\
        PHOTO;ENCODING=BASE64;JPEG:/9j/\r\n 4AECAw==\r\n\r\nEND:VCARD\r\n";
    let mut referentiel = Referentiel::new();
    referentiel.importer_fichier("ancien.vcf", texte, date())?;
    let zoe = nommee(&referentiel, "Zoé Léger")?;
    assert_eq!(zoe.textes(Champ::NomStructure), ["Léger;Zoé;;;"]);
    assert_eq!(zoe.textes(Champ::Note), ["une\ndeux"]);
    assert_eq!(
        zoe.textes(Champ::Adresse),
        [";;1 rue des Lilas\\, bât. B;Ville;;72000;"]
    );
    let tel = zoe.valeurs(Champ::Telephone).first().ok_or("numéro")?;
    assert_eq!(tel.types, ["cell", "pref"]);
    let photo = referentiel.album(zoe.id()).and_then(|a| a.retenue());
    assert_eq!(photo.map(|p| &*p.octets), Some(JPEG));
    Ok(())
}

#[test]
fn un_contact_present_garde_son_choix_et_un_fichier_relu_sa_source() -> Essai {
    let (mut referentiel, alice, _) = carnet()?;
    let autre = [JPEG, &[9]].concat();
    let texte = format!(
        "BEGIN:VCARD\r\nVERSION:4.0\r\nFN:Alice Martin\r\nTEL:+33639980001\r\n\
         PHOTO:data:image/jpeg;base64,{}\r\nX-OMNICONTACTS-NOTE:discord:alice\\;m;autre\r\nEND:VCARD\r\n",
        base64::Engine::encode(&base64::prelude::BASE64_STANDARD, autre)
    );
    for _ in 0..2 {
        let import = referentiel.importer_fichier("contacts.vcf", &texte, date())?;
        assert_eq!((import.creees, import.rattachees), (0, 1));
    }
    let retenue = referentiel.album(alice).and_then(|a| a.retenue());
    assert_eq!(retenue.map(|p| &*p.octets), Some(JPEG));
    let notes = &referentiel.canaux_de(alice).ok_or("canaux")?.notes;
    assert_eq!(
        notes.values().collect::<Vec<_>>(),
        ["le soir, pas avant 18 h"]
    );
    assert_eq!(referentiel.sources().toutes().count(), 1);
    Ok(())
}

#[test]
fn le_portrait_du_telephone_ne_sert_qu_a_defaut() -> Essai {
    let (referentiel, alice, bruno) = carnet()?;
    let portraits = BTreeMap::from([(alice, vec![7_u8; 3]), (bruno, vec![7_u8; 3])]);
    let photo = |id: FicheId| -> Result<Option<Vec<u8>>, Box<dyn std::error::Error>> {
        let texte = referentiel.exporter(&[id], Version::V3, &portraits);
        Ok(lire(&texte)?.first().ok_or("carte")?.photo())
    };
    assert_eq!(photo(alice)?.as_deref(), Some(JPEG));
    assert_eq!(photo(bruno)?, Some(vec![7; 3]));
    Ok(())
}
