use super::*;
use crate::fiche::Fiche;
use crate::identifiants::SourceId;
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

/// Source d'une copie déjà photographiée, telle que l'application la voit.
struct Echange {
    referentiel: Referentiel,
    source: SourceId,
    copie: CopieDistante,
    alix: FicheId,
}

impl Echange {
    fn nouveau(version: Version) -> Result<Self, Box<dyn std::error::Error>> {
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
        let copie = CopieDistante {
            uid: "a".to_owned(),
            etag: None,
            contenu,
        };
        referentiel.synchroniser(source, std::slice::from_ref(&copie), DATE)?;
        let alix = referentiel
            .fiches()
            .next()
            .map(Fiche::id)
            .ok_or("aucune fiche")?;
        Ok(Self {
            referentiel,
            source,
            copie,
            alix,
        })
    }

    fn choisir(&mut self, fin: u8) -> Result<(), ErreurPhoto> {
        let photo = self
            .referentiel
            .proposer_photo(self.alix, jpeg(fin), "Galerie", DATE)?;
        self.referentiel.retenir_photo(self.alix, Some(photo))
    }

    /// Une synchronisation ; rend les cartes écrites, que la source prend si
    /// elle les accepte.
    fn passe(&mut self, acceptee: bool) -> Result<Vec<String>, Box<dyn std::error::Error>> {
        let rapport =
            self.referentiel
                .synchroniser(self.source, std::slice::from_ref(&self.copie), DATE)?;
        let cartes: Vec<String> = rapport
            .ecritures
            .iter()
            .filter_map(|e| match e {
                Ecriture::Carte { contenu, .. } => Some(contenu.clone()),
                Ecriture::Suppression { .. } => None,
            })
            .collect();
        match cartes.first() {
            Some(carte) if acceptee => self.copie.contenu.clone_from(carte),
            Some(_) => self.referentiel.annuler_ecriture(&rapport, "a"),
            None => {}
        }
        Ok(cartes)
    }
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
    let mut echange = Echange::nouveau(Version::V3)?;
    let avant = echange.passe(true)?;
    echange.choisir(1)?;

    let au_choix = echange.passe(true)?;

    let ensuite = echange.passe(true)?;
    assert_eq!(
        (avant.len(), lignes_photo(&au_choix), ensuite.len()),
        (0, vec!["PHOTO;ENCODING=b;TYPE=JPEG:/9j/AQ=="], 0)
    );
    Ok(())
}

// [utest->req~photo-poussee-redimensionnee~1]
#[test]
fn une_carte_4_0_porte_la_photo_en_adresse_data() -> Essai {
    let mut echange = Echange::nouveau(Version::V4)?;
    echange.choisir(1)?;

    assert_eq!(
        lignes_photo(&echange.passe(true)?),
        ["PHOTO:data:image/jpeg;base64,/9j/AQ=="]
    );
    Ok(())
}

// [utest->req~photo-poussee-redimensionnee~1]
#[test]
fn une_photo_refusee_par_la_source_repart_a_la_synchronisation_suivante() -> Essai {
    let mut echange = Echange::nouveau(Version::V3)?;
    echange.choisir(1)?;
    echange.passe(false)?;

    assert_eq!(echange.passe(true)?.len(), 1);
    Ok(())
}

// [utest->req~photo-poussee-redimensionnee~1]
#[test]
fn revenir_a_une_photo_deja_ecrite_la_reecrit() -> Essai {
    let mut echange = Echange::nouveau(Version::V3)?;
    let dorigine = echange.copie.contenu.clone();
    echange.choisir(1)?;
    echange.passe(true)?;
    echange.referentiel.retenir_photo(echange.alix, None)?;
    echange.copie.contenu = dorigine;
    echange.passe(true)?;
    echange.choisir(1)?;

    assert_eq!(echange.passe(true)?.len(), 1);
    Ok(())
}
