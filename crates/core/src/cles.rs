//! Clés publiques des contacts : gardées à part des coordonnées, avec ce que
//! l'utilisateur en a vérifié.
// [impl->req~cles-publiques-openpgp~1]

use std::collections::BTreeSet;
use std::sync::Arc;

use crate::identifiants::FicheId;
use crate::referentiel::Referentiel;
use crate::temps::Horodatage;

/// Taille maximale d'une clé, en octets : large, même très signée.
pub const TAILLE_MAX: usize = 256 * 1024;

/// Clé publique d'un contact.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ClePublique {
    /// Empreinte, en hexadécimal majuscule : elle désigne la clé.
    pub empreinte: String,
    /// Clé, en binaire.
    pub octets: Arc<[u8]>,
    /// D'où elle vient : un annuaire, « Collage ».
    pub provenance: String,
    /// Date de son ajout ou de sa dernière mise à jour.
    pub date: Horodatage,
    /// Vrai si l'utilisateur a comparé l'empreinte avec la personne.
    pub verifiee: bool,
}

/// Erreur d'une opération sur les clés.
#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
pub enum ErreurClePublique {
    /// Aucune fiche de cet identifiant.
    #[error("fiche inconnue : {0}")]
    FicheInconnue(FicheId),
    /// Aucune clé de cette empreinte pour la fiche.
    #[error("clé inconnue : {0}")]
    CleInconnue(String),
    /// La clé est trop lourde.
    #[error("clé trop lourde : {0} octets, au plus {TAILLE_MAX}")]
    TropLourde(usize),
}

/// Trace d'une clé : de quoi la reconnaître d'une synchronisation à l'autre,
/// sans rien garantir (FNV-1a).
fn trace(octets: &[u8]) -> String {
    let somme = octets.iter().fold(0xcbf2_9ce4_8422_2325_u64, |somme, o| {
        (somme ^ u64::from(*o)).wrapping_mul(0x0100_0000_01b3)
    });
    format!("{}-{somme:016x}", octets.len())
}

/// Accord entre les clés d'une fiche et celles de sa copie dans une source.
#[derive(Debug, Default)]
pub(crate) struct Accord {
    /// Clés que la copie porte et que la fiche n'a jamais eues.
    pub a_lire: Vec<Vec<u8>>,
    /// Clés à ajouter à la copie.
    pub a_ajouter: Vec<Arc<[u8]>>,
    /// Clés que l'utilisateur a retirées ou remplacées ici.
    pub a_retirer: Vec<Vec<u8>>,
    /// Traces à retenir.
    pub base: BTreeSet<String>,
}

/// Accorde les clés : chaque côté reçoit ce que l'autre a de neuf, un retrait
/// fait ici part vers la source écrite, et un retrait fait là-bas n'ôte rien
/// ici. Une clé que l'application ne sait pas lire reste où elle est.
// [impl->req~cles-dans-les-comptes~1]
pub(crate) fn accorder(
    ici: &[ClePublique],
    copie: Vec<Vec<u8>>,
    base: &BTreeSet<String>,
    ecrit: bool,
) -> Accord {
    let siennes: BTreeSet<String> = ici.iter().map(|c| trace(&c.octets)).collect();
    let mut accord = Accord::default();
    let mut la_bas = BTreeSet::new();
    for octets in copie {
        let t = trace(&octets);
        let (connue, gardee) = (base.contains(&t), siennes.contains(&t));
        la_bas.insert(t.clone());
        if gardee {
            accord.base.insert(t);
        } else if !connue {
            accord.a_lire.push(octets);
        } else if ecrit {
            accord.a_retirer.push(octets);
        } else {
            accord.base.insert(t);
        }
    }
    for cle in ici {
        let t = trace(&cle.octets);
        if la_bas.contains(&t) {
            continue;
        }
        if base.contains(&t) {
            accord.base.insert(t);
        } else if ecrit {
            accord.a_ajouter.push(Arc::clone(&cle.octets));
            accord.base.insert(t);
        }
    }
    accord
}

impl Referentiel {
    /// Clés publiques d'une fiche, de la première ajoutée à la dernière.
    #[must_use]
    pub fn cles_publiques(&self, fiche: FicheId) -> &[ClePublique] {
        self.cles.get(&fiche).map_or(&[], Vec::as_slice)
    }

    /// Ajoute une clé, ou met à jour celle de même empreinte, qui garde sa
    /// vérification : c'est toujours la même clé. Rend vrai pour une nouvelle.
    ///
    /// # Errors
    ///
    /// [`ErreurClePublique`] pour une fiche inconnue ou une clé trop lourde.
    pub fn ajouter_cle_publique(
        &mut self,
        fiche: FicheId,
        cle: ClePublique,
    ) -> Result<bool, ErreurClePublique> {
        if !self.fiches.contains_key(&fiche) {
            return Err(ErreurClePublique::FicheInconnue(fiche));
        }
        if cle.octets.len() > TAILLE_MAX {
            return Err(ErreurClePublique::TropLourde(cle.octets.len()));
        }
        let cles = self.cles.entry(fiche).or_default();
        if let Some(connue) = cles.iter_mut().find(|c| c.empreinte == cle.empreinte) {
            let verifiee = connue.verifiee || cle.verifiee;
            *connue = ClePublique { verifiee, ..cle };
            return Ok(false);
        }
        cles.push(cle);
        Ok(true)
    }

    /// Note que l'utilisateur a vérifié une clé, ou s'en dédit.
    ///
    /// # Errors
    ///
    /// [`ErreurClePublique::CleInconnue`] si la fiche ne la porte pas.
    pub fn verifier_cle_publique(
        &mut self,
        fiche: FicheId,
        empreinte: &str,
        verifiee: bool,
    ) -> Result<(), ErreurClePublique> {
        self.cles
            .get_mut(&fiche)
            .and_then(|c| c.iter_mut().find(|c| c.empreinte == empreinte))
            .map(|c| c.verifiee = verifiee)
            .ok_or_else(|| ErreurClePublique::CleInconnue(empreinte.to_owned()))
    }

    /// Oublie une clé.
    ///
    /// # Errors
    ///
    /// [`ErreurClePublique::CleInconnue`] si la fiche ne la porte pas.
    pub fn retirer_cle_publique(
        &mut self,
        fiche: FicheId,
        empreinte: &str,
    ) -> Result<(), ErreurClePublique> {
        let inconnue = || ErreurClePublique::CleInconnue(empreinte.to_owned());
        let cles = self.cles.get_mut(&fiche).ok_or_else(inconnue)?;
        let avant = cles.len();
        cles.retain(|c| c.empreinte != empreinte);
        if cles.len() == avant {
            return Err(inconnue());
        }
        if cles.is_empty() {
            self.cles.remove(&fiche);
        }
        Ok(())
    }

    /// Reporte sur une fiche les clés d'une autre, réunie avec elle.
    pub(crate) fn reunir_cles(&mut self, absorbee: FicheId, reunie: FicheId) {
        let Some(cles) = self.cles.remove(&absorbee) else {
            return;
        };
        let cible = self.cles.entry(reunie).or_default();
        for cle in cles {
            match cible.iter_mut().find(|c| c.empreinte == cle.empreinte) {
                Some(connue) => connue.verifiee |= cle.verifiee,
                None => cible.push(cle),
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::fiche::Fiche;

    fn cle(empreinte: &str, verifiee: bool) -> ClePublique {
        ClePublique {
            empreinte: empreinte.to_owned(),
            octets: Arc::from([1, 2, 3].as_slice()),
            provenance: "Collage".to_owned(),
            date: Horodatage::depuis_millis(1),
            verifiee,
        }
    }

    fn avec_fiche() -> (Referentiel, FicheId) {
        let mut referentiel = Referentiel::new();
        let fiche = Fiche::nouvelle();
        let id = fiche.id();
        referentiel.fiches.insert(id, fiche);
        (referentiel, id)
    }

    // [utest->req~cles-publiques-openpgp~1]
    #[test]
    fn une_cle_retrouvee_reste_verifiee_une_autre_ne_l_est_pas() -> Result<(), ErreurClePublique> {
        let (mut referentiel, id) = avec_fiche();
        referentiel.ajouter_cle_publique(id, cle("A", false))?;
        referentiel.verifier_cle_publique(id, "A", true)?;

        referentiel.ajouter_cle_publique(id, cle("A", false))?;
        referentiel.ajouter_cle_publique(id, cle("B", false))?;

        assert_eq!(
            referentiel.cles_publiques(id),
            [cle("A", true), cle("B", false)]
        );
        Ok(())
    }

    #[test]
    fn deux_fiches_reunies_mettent_leurs_cles_en_commun() -> Result<(), ErreurClePublique> {
        let (mut referentiel, id) = avec_fiche();
        let autre = Fiche::nouvelle();
        let absorbee = autre.id();
        referentiel.fiches.insert(absorbee, autre);
        referentiel.ajouter_cle_publique(id, cle("A", false))?;
        referentiel.ajouter_cle_publique(absorbee, cle("A", true))?;
        referentiel.ajouter_cle_publique(absorbee, cle("B", false))?;

        referentiel.reunir_cles(absorbee, id);

        assert_eq!(
            referentiel.cles_publiques(id),
            [cle("A", true), cle("B", false)]
        );
        Ok(())
    }

    #[test]
    fn une_fiche_sortie_de_la_corbeille_retrouve_ses_cles() -> Result<(), Box<dyn std::error::Error>>
    {
        let (mut referentiel, id) = avec_fiche();
        referentiel.ajouter_cle_publique(id, cle("A", true))?;
        referentiel.supprimer_fiche(id, &[], Horodatage::depuis_millis(5))?;
        let jetee = referentiel.cles_publiques(id).len();

        referentiel.sortir_de_la_corbeille(id)?;

        assert_eq!((jetee, referentiel.cles_publiques(id).len()), (0, 1));
        Ok(())
    }

    #[test]
    fn une_cle_absente_ou_trop_lourde_est_refusee() {
        let (mut referentiel, id) = avec_fiche();
        let lourde = ClePublique {
            octets: vec![0; TAILLE_MAX + 1].into(),
            ..cle("A", false)
        };

        assert_eq!(
            (
                referentiel.retirer_cle_publique(id, "A").is_err(),
                referentiel.ajouter_cle_publique(id, lourde).is_err()
            ),
            (true, true)
        );
    }
}
