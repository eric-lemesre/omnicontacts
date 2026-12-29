use super::*;
use crate::fiche::Fiche;
use crate::reglages::{Direction, Reglages};
use crate::stockage::Stockage;
use crate::synchronisation::{CopieDistante, Ecriture};
use crate::vcard::Version;

type Essai = Result<(), Box<dyn std::error::Error>>;

const DATE: Horodatage = Horodatage::depuis_millis(1);

fn jpeg(fin: u8) -> Vec<u8> {
    vec![0xFF, 0xD8, 0xFF, fin]
}

fn avec_fiche() -> (Referentiel, FicheId) {
    let mut referentiel = Referentiel::new();
    let alix = referentiel.ajouter(Fiche::nouvelle());
    (referentiel, alix)
}

fn retenue(referentiel: &Referentiel, fiche: FicheId) -> Option<PhotoId> {
    referentiel.album(fiche)?.retenue().map(|p| p.id)
}

// [utest->req~photos-candidates~1]
#[test]
fn retenir_la_seconde_garde_la_premiere_candidate() -> Essai {
    let (mut referentiel, alix) = avec_fiche();
    let premiere = referentiel.proposer_photo(alix, jpeg(1), "Galerie", DATE)?;
    referentiel.retenir_photo(alix, Some(premiere))?;
    let seconde = referentiel.proposer_photo(alix, jpeg(2), "Partage", DATE)?;

    referentiel.retenir_photo(alix, Some(seconde))?;

    let nombre = referentiel.album(alix).map(|a| a.candidates().len());
    assert_eq!(
        (retenue(&referentiel, alix), nombre),
        (Some(seconde), Some(2))
    );
    Ok(())
}

// [utest->req~photos-candidates~1]
#[test]
fn la_meme_image_n_entre_qu_une_fois() -> Essai {
    let (mut referentiel, alix) = avec_fiche();
    let premiere = referentiel.proposer_photo(alix, jpeg(1), "Galerie", DATE)?;

    assert_eq!(
        referentiel.proposer_photo(alix, jpeg(1), "Partage", DATE)?,
        premiere
    );
    Ok(())
}

#[test]
fn une_image_etrangere_ou_trop_lourde_est_refusee() {
    let (mut referentiel, alix) = avec_fiche();
    let mut lourde = jpeg(1);
    lourde.resize(TAILLE_MAX + 1, 0);

    let refus = [b"GIF89a".to_vec(), lourde]
        .map(|octets| referentiel.proposer_photo(alix, octets, "Galerie", DATE));

    assert_eq!(
        refus,
        [
            Err(ErreurPhoto::FormatRefuse),
            Err(ErreurPhoto::TropLourde(TAILLE_MAX + 1))
        ]
    );
}

#[test]
fn retirer_la_derniere_ne_laisse_aucune_trace() -> Essai {
    let (mut referentiel, alix) = avec_fiche();
    let avant = referentiel.clone();
    let photo = referentiel.proposer_photo(alix, jpeg(1), "Galerie", DATE)?;
    referentiel.retenir_photo(alix, Some(photo))?;

    referentiel.retirer_photo(alix, photo)?;

    assert_eq!(referentiel, avant);
    Ok(())
}

// [utest->req~photos-candidates~1]
#[test]
fn les_photos_survivent_a_la_base_et_a_la_corbeille() -> Essai {
    let (mut referentiel, alix) = avec_fiche();
    let photo = referentiel.proposer_photo(alix, jpeg(1), "Galerie", DATE)?;
    referentiel.proposer_photo(alix, jpeg(2), "Galerie", DATE)?;
    referentiel.retenir_photo(alix, Some(photo))?;
    let avant = referentiel.album(alix).cloned();
    referentiel.supprimer_fiche(alix, &[], DATE)?;
    let mut stockage = Stockage::en_memoire()?;
    // Deux fois : la seconde trouve les images déjà là.
    stockage.enregistrer(&referentiel)?;
    stockage.enregistrer(&referentiel)?;

    let mut relu = stockage.charger()?;
    relu.sortir_de_la_corbeille(alix)?;

    assert_eq!(relu.album(alix).cloned(), avant);
    Ok(())
}

#[test]
fn deux_fiches_reunies_gardent_le_choix_de_celle_qui_reste() -> Essai {
    let (mut referentiel, absorbee) = avec_fiche();
    let reunie = referentiel.ajouter(Fiche::nouvelle());
    let propre = referentiel.proposer_photo(reunie, jpeg(1), "Galerie", DATE)?;
    referentiel.retenir_photo(reunie, Some(propre))?;
    let autre = referentiel.proposer_photo(absorbee, jpeg(2), "Galerie", DATE)?;
    referentiel.retenir_photo(absorbee, Some(autre))?;

    referentiel.rediriger_fiche(absorbee, reunie);

    let nombre = referentiel.album(reunie).map(|a| a.candidates().len());
    assert_eq!(
        (retenue(&referentiel, reunie), nombre),
        (Some(propre), Some(2))
    );
    Ok(())
}

/// Synchronise une copie déjà photographiée ; rend les cartes écrites avant
/// tout choix, au choix d'une photo, puis une fois la carte revenue.
fn cartes_ecrites(version: Version) -> Result<[Vec<String>; 3], Box<dyn std::error::Error>> {
    let mut referentiel = Referentiel::new();
    let source = referentiel.sources_mut().ajouter("Carnet", version);
    let reglages = Reglages {
        direction: Direction::Bidirectionnelle,
        ..Reglages::default()
    };
    referentiel.sources_mut().regler(source, reglages)?;
    let contenu = format!(
        "BEGIN:VCARD\r\nVERSION:{}\r\nUID:a\r\nFN:Alix\r\nN:;Alix;;;\r\nPHOTO:https://exemple.org/a\r\nEND:VCARD\r\n",
        version.texte()
    );
    let mut copie = CopieDistante {
        uid: "a".to_owned(),
        etag: None,
        contenu,
    };
    referentiel.synchroniser(source, &[copie.clone()], DATE)?;
    let passe = |referentiel: &mut Referentiel, copie: &CopieDistante| {
        referentiel
            .synchroniser(source, std::slice::from_ref(copie), DATE)
            .map(|rapport| {
                rapport
                    .ecritures
                    .into_iter()
                    .filter_map(|e| match e {
                        Ecriture::Carte { contenu, .. } => Some(contenu),
                        Ecriture::Suppression { .. } => None,
                    })
                    .collect::<Vec<_>>()
            })
    };
    let avant = passe(&mut referentiel, &copie)?;
    let alix = referentiel
        .fiches()
        .next()
        .map(Fiche::id)
        .ok_or("aucune fiche")?;
    let photo = referentiel.proposer_photo(alix, jpeg(1), "Galerie", DATE)?;
    referentiel.retenir_photo(alix, Some(photo))?;
    let au_choix = passe(&mut referentiel, &copie)?;
    if let Some(carte) = au_choix.first() {
        copie.contenu.clone_from(carte);
    }
    let ensuite = passe(&mut referentiel, &copie)?;
    Ok([avant, au_choix, ensuite])
}

fn lignes_photo(cartes: &[String]) -> Vec<&str> {
    cartes
        .iter()
        .flat_map(|c| c.lines())
        .filter(|l| l.starts_with("PHOTO"))
        .collect()
}

// [utest->req~photo-poussee-redimensionnee~1]
#[test]
fn la_photo_retenue_remplace_celle_de_la_source_une_seule_fois() -> Essai {
    let [avant, au_choix, ensuite] = cartes_ecrites(Version::V3)?;

    assert_eq!(
        (avant.len(), lignes_photo(&au_choix), ensuite.len()),
        (0, vec!["PHOTO;ENCODING=b;TYPE=JPEG:/9j/AQ=="], 0)
    );
    Ok(())
}

// [utest->req~photo-poussee-redimensionnee~1]
#[test]
fn une_carte_4_0_porte_la_photo_en_adresse_data() -> Essai {
    let [_, au_choix, _] = cartes_ecrites(Version::V4)?;

    assert_eq!(
        lignes_photo(&au_choix),
        ["PHOTO:data:image/jpeg;base64,/9j/AQ=="]
    );
    Ok(())
}
