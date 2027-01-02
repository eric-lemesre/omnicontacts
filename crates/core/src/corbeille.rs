//! Corbeille : une fiche supprimée y reste trente jours, avec ses liens, ses
//! canaux et les relations qui la désignaient, et peut en revenir.

use crate::canaux::CanauxDeFiche;
use crate::champ::{Champ, Valeur};
use crate::cles::ClePublique;
use crate::fiche::Fiche;
use crate::identifiants::{FicheId, SourceId};
use crate::notes::NoteDatee;
use crate::photos::Album;
use crate::referentiel::Referentiel;
use crate::relations::Relation;
use crate::suivi::Suivi;
use crate::temps::Horodatage;

/// Durée de garde d'une fiche supprimée, en millisecondes : trente jours.
pub const DUREE: i64 = 30 * 24 * 60 * 60 * 1000;

/// Fiche supprimée, telle qu'elle était.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct FicheSupprimee {
    pub(crate) fiche: Fiche,
    pub(crate) canaux: Option<CanauxDeFiche>,
    pub(crate) suivi: Option<Suivi>,
    pub(crate) album: Option<Album>,
    pub(crate) cles: Option<Vec<ClePublique>>,
    pub(crate) notes: Option<Vec<NoteDatee>>,
    /// Vrai si c'était la fiche « moi ».
    pub(crate) moi: bool,
    /// Relations d'autres fiches qui la désignaient, avec leur porteuse.
    pub(crate) entrantes: Vec<(FicheId, Valeur)>,
    /// Relations écrites par un nom dans une source, et rattachées à elle.
    pub(crate) reliures: Vec<Reliure>,
    pub(crate) le: Horodatage,
}

impl FicheSupprimee {
    /// La fiche, telle qu'à sa suppression.
    #[must_use]
    pub const fn fiche(&self) -> &Fiche {
        &self.fiche
    }

    /// Date de la suppression.
    #[must_use]
    pub const fn supprimee_le(&self) -> Horodatage {
        self.le
    }

    /// Date à laquelle elle quitte la corbeille.
    #[must_use]
    pub const fn expire_le(&self) -> Horodatage {
        Horodatage::depuis_millis(self.le.millis().saturating_add(DUREE))
    }
}

/// Rattachement d'une relation écrite dans la copie d'une fiche.
#[derive(Debug, Clone, PartialEq, Eq)]
pub(crate) struct Reliure {
    pub(crate) porteuse: FicheId,
    pub(crate) source: SourceId,
    /// Relation telle que la copie l'écrit.
    pub(crate) rendu: String,
    /// Relation qu'elle désigne.
    pub(crate) texte: String,
}

/// Aucune fiche de cet identifiant dans la corbeille.
#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
#[error("fiche absente de la corbeille : {0}")]
pub struct AbsenteDeLaCorbeille(pub FicheId);

impl Referentiel {
    /// Fiches supprimées, la plus récente d'abord.
    // [impl->req~corbeille-de-trente-jours~1]
    #[must_use]
    pub fn corbeille(&self) -> Vec<&FicheSupprimee> {
        let mut fiches: Vec<&FicheSupprimee> = self.corbeille.values().collect();
        fiches.sort_by_key(|f| std::cmp::Reverse(f.le));
        fiches
    }

    /// Garde une fiche qui vient de quitter le référentiel, avant que les
    /// autres n'en oublient la trace.
    // [impl->req~corbeille-de-trente-jours~1]
    pub(crate) fn jeter(&mut self, fiche: Fiche, le: Horodatage) {
        let id = fiche.id();
        let entrantes = self
            .fiches
            .values()
            .flat_map(|f| f.valeurs(Champ::Relation).iter().map(|v| (f.id(), v)))
            .filter(|(_, v)| designe(v, id))
            .map(|(porteuse, v)| (porteuse, v.clone()))
            .collect();
        let mut reliures = Vec::new();
        for porteuse in self.fiches.values() {
            for lien in porteuse.liens() {
                let designees = lien
                    .memoire
                    .iter()
                    .filter(|(_, t)| Relation::depuis_texte(t).is_some_and(|r| r.fiche == id));
                reliures.extend(designees.map(|(rendu, texte)| Reliure {
                    porteuse: porteuse.id(),
                    source: lien.source,
                    rendu: rendu.clone(),
                    texte: texte.clone(),
                }));
            }
        }
        // Une copie n'appartient qu'à une fiche : la dernière jetée la garde.
        for lien in fiche.liens() {
            for ancienne in self.corbeille.values_mut() {
                if ancienne
                    .fiche
                    .lien(lien.source)
                    .is_some_and(|l| l.uid == lien.uid)
                {
                    ancienne.fiche.detacher(lien.source);
                }
            }
        }
        let jetee = FicheSupprimee {
            canaux: self.canaux.get(&id).cloned(),
            suivi: self.suivis.get(&id).copied(),
            album: self.albums.get(&id).cloned(),
            cles: self.cles.get(&id).cloned(),
            notes: self.notes.get(&id).cloned(),
            moi: self.moi == Some(id),
            entrantes,
            reliures,
            le,
            fiche,
        };
        self.corbeille.insert(id, jetee);
    }

    /// Remet une fiche supprimée dans le référentiel, sous le même
    /// identifiant.
    ///
    /// Une suppression qui n'est pas encore partie vers une source est
    /// annulée. Rien ne dit si une copie existe encore : la synchronisation
    /// suivante la relie si elle est là, la recrée sinon, sans jamais y voir
    /// une nouvelle suppression. Une copie reprise par une autre fiche, ou
    /// d'une source retirée, est laissée. Les relations reviennent avec les fiches qui existent
    /// encore, ou attendent dans la corbeille avec les autres.
    ///
    /// # Errors
    ///
    /// [`AbsenteDeLaCorbeille`].
    // [impl->req~restauration-d-une-fiche~1]
    pub fn sortir_de_la_corbeille(&mut self, id: FicheId) -> Result<(), AbsenteDeLaCorbeille> {
        let Some(jetee) = self.corbeille.remove(&id) else {
            return Err(AbsenteDeLaCorbeille(id));
        };
        let mut fiche = jetee.fiche;
        let liens: Vec<_> = fiche.liens().cloned().collect();
        for mut lien in liens {
            let copie = (lien.source, lien.uid.clone());
            let reprise = self
                .fiches
                .values()
                .any(|f| f.lien(lien.source).is_some_and(|l| l.uid == lien.uid));
            if reprise || self.sources.source(lien.source).is_none() {
                fiche.detacher(lien.source);
            } else {
                self.a_supprimer.remove(&copie);
                self.ignorees.remove(&copie);
                lien.a_restaurer = true;
                fiche.lier(lien);
            }
        }

        let mut relations = Vec::new();
        for valeur in fiche.valeurs(Champ::Relation) {
            let Some(relation) = Relation::depuis_texte(&valeur.texte) else {
                relations.push(valeur.clone());
                continue;
            };
            if self.fiches.contains_key(&relation.fiche) {
                relations.push(valeur.clone());
            } else if let Some(autre) = self.corbeille.get_mut(&relation.fiche) {
                autre.entrantes.push((id, valeur.clone()));
            }
        }
        fiche.definir_multivalue(Champ::Relation, relations);
        self.fiches.insert(id, fiche);

        for (porteuse, valeur) in jetee.entrantes {
            let porteuse = match self.fiches.get_mut(&porteuse) {
                Some(vivante) => vivante,
                None => match self.corbeille.get_mut(&porteuse) {
                    Some(autre) => &mut autre.fiche,
                    None => continue,
                },
            };
            let mut valeurs = porteuse.valeurs(Champ::Relation).to_vec();
            if !valeurs.iter().any(|v| v.texte == valeur.texte) {
                valeurs.push(valeur);
                porteuse.definir_multivalue(Champ::Relation, valeurs);
            }
        }
        for reliure in &jetee.reliures {
            self.rattacher(reliure);
        }
        if let Some(canaux) = jetee.canaux {
            self.canaux.insert(id, canaux);
        }
        if let Some(suivi) = jetee.suivi {
            self.suivis.insert(id, suivi);
        }
        if let Some(album) = jetee.album {
            self.albums.insert(id, album);
        }
        if let Some(cles) = jetee.cles {
            self.cles.insert(id, cles);
        }
        if let Some(notes) = jetee.notes {
            self.notes.insert(id, notes);
        }
        if jetee.moi && self.moi.is_none() {
            self.moi = Some(id);
        }
        Ok(())
    }

    /// Fiches en place et fiches de la corbeille.
    pub(crate) fn toutes_mut(&mut self) -> impl Iterator<Item = &mut Fiche> {
        let jetees = self.corbeille.values_mut().map(|j| &mut j.fiche);
        self.fiches.values_mut().chain(jetees)
    }

    /// Retire définitivement une fiche de la corbeille.
    ///
    /// # Errors
    ///
    /// [`AbsenteDeLaCorbeille`].
    pub fn effacer_de_la_corbeille(&mut self, id: FicheId) -> Result<(), AbsenteDeLaCorbeille> {
        self.corbeille
            .remove(&id)
            .map(|_| ())
            .ok_or(AbsenteDeLaCorbeille(id))
    }

    /// Vide la corbeille.
    pub fn vider_corbeille(&mut self) {
        self.corbeille.clear();
    }

    /// Retire définitivement les fiches dont la garde est échue ; rend leur
    /// nombre.
    // [impl->req~corbeille-de-trente-jours~1]
    pub fn purger_corbeille(&mut self, maintenant: Horodatage) -> usize {
        let avant = self.corbeille.len();
        self.corbeille.retain(|_, f| f.expire_le() > maintenant);
        avant - self.corbeille.len()
    }
}

/// Vrai si la relation désigne cette fiche.
fn designe(valeur: &Valeur, fiche: FicheId) -> bool {
    Relation::depuis_texte(&valeur.texte).is_some_and(|r| r.fiche == fiche)
}

#[cfg(test)]
mod tests;
