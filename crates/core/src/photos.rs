//! Photos d'une fiche : plusieurs candidates, chacune avec sa provenance et sa
//! date, dont une au plus est retenue. La retenue va aux sources en écriture ;
//! sans elle, le portrait reste celui du téléphone.
// [impl->req~photos-candidates~1]

use std::sync::Arc;

use crate::identifiants::{FicheId, PhotoId};
use crate::referentiel::Referentiel;
use crate::temps::Horodatage;

/// Taille maximale d'une photo, en octets : un carré de 512 points en tient
/// le dixième, et toutes les sources l'acceptent.
pub const TAILLE_MAX: usize = 512 * 1024;

/// Photo candidate, en JPEG.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Photo {
    /// Identifiant de la candidate.
    pub id: PhotoId,
    /// Image, partagée entre les copies du référentiel.
    pub octets: Arc<[u8]>,
    /// D'où elle vient : « Galerie », « Partage », le nom d'un fournisseur.
    pub provenance: String,
    /// Date de son ajout.
    pub date: Horodatage,
}

/// Candidates d'une fiche.
#[derive(Debug, Clone, PartialEq, Eq, Default)]
pub struct Album {
    candidates: Vec<Photo>,
    retenue: Option<PhotoId>,
}

impl Album {
    /// Candidates, de la première ajoutée à la dernière.
    #[must_use]
    pub fn candidates(&self) -> &[Photo] {
        &self.candidates
    }

    /// Photo retenue.
    #[must_use]
    pub fn retenue(&self) -> Option<&Photo> {
        self.candidates.iter().find(|p| Some(p.id) == self.retenue)
    }

    /// Ajoute une candidate, telle que la base la porte.
    pub(crate) fn ranger(&mut self, photo: Photo, retenue: bool) {
        if retenue {
            self.retenue = Some(photo.id);
        }
        self.candidates.push(photo);
    }

    /// Reprend les candidates d'une fiche réunie à celle-ci, dont le choix
    /// l'emporte.
    pub(crate) fn reunir(&mut self, autre: Self) {
        let retenue = autre.retenue().map(|p| Arc::clone(&p.octets));
        for photo in autre.candidates {
            if !self.candidates.iter().any(|p| p.octets == photo.octets) {
                self.candidates.push(photo);
            }
        }
        if self.retenue.is_none() {
            self.retenue = self
                .candidates
                .iter()
                .find(|p| Some(&p.octets) == retenue.as_ref())
                .map(|p| p.id);
        }
    }
}

/// Erreur d'une opération sur les photos.
#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
pub enum ErreurPhoto {
    /// Aucune fiche de cet identifiant.
    #[error("fiche inconnue : {0}")]
    FicheInconnue(FicheId),
    /// Aucune candidate de cet identifiant pour la fiche.
    #[error("photo inconnue : {0}")]
    PhotoInconnue(PhotoId),
    /// L'image n'est pas un JPEG.
    #[error("cette image n'est pas un JPEG")]
    FormatRefuse,
    /// L'image est trop lourde.
    #[error("image trop lourde : {0} octets, au plus {TAILLE_MAX}")]
    TropLourde(usize),
}

impl Referentiel {
    /// Photos d'une fiche.
    #[must_use]
    pub fn album(&self, fiche: FicheId) -> Option<&Album> {
        self.albums.get(&fiche)
    }

    /// Ajoute une candidate ; la même image n'entre qu'une fois.
    ///
    /// # Errors
    ///
    /// [`ErreurPhoto`] pour une fiche inconnue, ou une image refusée.
    pub fn proposer_photo(
        &mut self,
        fiche: FicheId,
        octets: Vec<u8>,
        provenance: &str,
        date: Horodatage,
    ) -> Result<PhotoId, ErreurPhoto> {
        if !self.fiches.contains_key(&fiche) {
            return Err(ErreurPhoto::FicheInconnue(fiche));
        }
        if !octets.starts_with(&[0xFF, 0xD8, 0xFF]) {
            return Err(ErreurPhoto::FormatRefuse);
        }
        if octets.len() > TAILLE_MAX {
            return Err(ErreurPhoto::TropLourde(octets.len()));
        }
        let album = self.albums.entry(fiche).or_default();
        if let Some(connue) = album.candidates.iter().find(|p| *p.octets == *octets) {
            return Ok(connue.id);
        }
        let photo = Photo {
            id: PhotoId::nouveau(),
            octets: octets.into(),
            provenance: provenance.to_owned(),
            date,
        };
        let id = photo.id;
        album.ranger(photo, false);
        Ok(id)
    }

    /// Retient une candidate, ou aucune ; les autres restent candidates.
    ///
    /// # Errors
    ///
    /// [`ErreurPhoto::PhotoInconnue`] si la fiche ne porte pas cette photo.
    pub fn retenir_photo(
        &mut self,
        fiche: FicheId,
        photo: Option<PhotoId>,
    ) -> Result<(), ErreurPhoto> {
        let Some(album) = self.albums.get_mut(&fiche) else {
            return photo.map_or(Ok(()), |p| Err(ErreurPhoto::PhotoInconnue(p)));
        };
        if let Some(id) = photo
            && !album.candidates.iter().any(|p| p.id == id)
        {
            return Err(ErreurPhoto::PhotoInconnue(id));
        }
        if album.retenue != photo {
            album.retenue = photo;
            self.oublier_photo_ecrite(fiche);
        }
        Ok(())
    }

    /// Oublie une candidate ; retenue, elle ne l'est plus.
    ///
    /// # Errors
    ///
    /// [`ErreurPhoto::PhotoInconnue`] si la fiche ne porte pas cette photo.
    pub fn retirer_photo(&mut self, fiche: FicheId, photo: PhotoId) -> Result<(), ErreurPhoto> {
        let inconnue = ErreurPhoto::PhotoInconnue(photo);
        let album = self
            .albums
            .get_mut(&fiche)
            .ok_or_else(|| inconnue.clone())?;
        let avant = album.candidates.len();
        album.candidates.retain(|p| p.id != photo);
        if album.candidates.len() == avant {
            return Err(inconnue);
        }
        let etait_retenue = album.retenue == Some(photo);
        if etait_retenue {
            album.retenue = None;
        }
        if album.candidates.is_empty() {
            self.albums.remove(&fiche);
        }
        if etait_retenue {
            self.oublier_photo_ecrite(fiche);
        }
        Ok(())
    }

    /// Un nouveau choix se réécrit partout, même s'il revient à une photo déjà
    /// écrite : la source a pu en changer entre-temps.
    fn oublier_photo_ecrite(&mut self, fiche: FicheId) {
        if let Some(fiche) = self.fiches.get_mut(&fiche) {
            for lien in fiche.liens_mut() {
                lien.photo = None;
            }
        }
    }
}

#[cfg(test)]
mod tests;
