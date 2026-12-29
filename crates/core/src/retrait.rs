//! Retrait d'une source : ce que deviennent les contacts venus d'elle seule.
//!
//! Le retrait est local et se fait d'un seul geste : la source retirée n'est
//! ni écrite, ni vidée. Un contact affecté à une autre source y sera créé à
//! sa prochaine synchronisation.

use std::collections::BTreeMap;

use crate::decisions::{Nature, Statut};
use crate::fiche::{Fiche, Lien};
use crate::identifiants::{FicheId, SourceId};
use crate::referentiel::Referentiel;
use crate::vcard::{Annuaire, Carte, lire};

/// Sort d'un contact venu de la seule source retirée.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Sort {
    /// Garder la fiche, sans plus de copie sur un serveur.
    Garder,
    /// Retirer la fiche du référentiel, sans toucher au serveur.
    Retirer,
    /// Créer la fiche dans une autre source.
    Affecter(SourceId),
}

/// Ce qu'emporterait le retrait d'une source.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Apercu {
    /// Fiches liées à cette seule source : celles dont le sort se choisit.
    pub seules: Vec<FicheId>,
    /// Nombre de fiches liées aussi à une autre source : elles y restent.
    pub partagees: usize,
    /// Nombre de décisions ouvertes de la source, que le retrait clôt.
    pub decisions: usize,
    /// Sources auxquelles ces fiches peuvent être affectées : celles que
    /// leurs réglages autorisent en écriture.
    pub arrivees: Vec<SourceId>,
}

/// Erreur de retrait ; rien n'est alors changé.
#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
pub enum ErreurRetrait {
    /// La source n'est pas configurée.
    #[error("source inconnue : {0}")]
    SourceInconnue(SourceId),
    /// Un contact ne peut être affecté à cette source : inconnue, retirée,
    /// ou en lecture seule.
    #[error("un contact ne peut être affecté à la source {0}")]
    ArriveeInadmise(SourceId),
    /// Une fiche à traiter n'a pas de sort : la liste a changé depuis que
    /// l'utilisateur a choisi.
    #[error("la liste des contacts a changé depuis votre choix : vérifiez-la")]
    ListeChangee,
}

impl Referentiel {
    /// Ce qu'emporterait le retrait d'une source, sans rien changer.
    ///
    /// # Errors
    ///
    /// [`ErreurRetrait::SourceInconnue`].
    // [impl->req~retrait-d-une-source~1]
    pub fn apercu_retrait(&self, source: SourceId) -> Result<Apercu, ErreurRetrait> {
        if self.sources.source(source).is_none() {
            return Err(ErreurRetrait::SourceInconnue(source));
        }
        let (seules, partagees): (Vec<&Fiche>, Vec<&Fiche>) = self
            .fiches
            .values()
            .filter(|f| f.lien(source).is_some())
            .partition(|f| f.liens().count() == 1);
        Ok(Apercu {
            seules: seules.into_iter().map(Fiche::id).collect(),
            partagees: partagees.len(),
            decisions: self.ouvertes().filter(|d| d.source == source).count(),
            arrivees: self
                .sources
                .toutes()
                .map(|s| s.id)
                .filter(|id| *id != source && self.sources.ecrit_vers(*id))
                .collect(),
        })
    }

    /// Retire une source et donne à chaque fiche venue d'elle seule le sort
    /// choisi. Une fiche liée aussi à une autre source y reste et perd
    /// seulement son lien, quel que soit le sort donné. Les décisions
    /// ouvertes de la source sont closes, sa valeur n'étant pas retenue.
    ///
    /// # Errors
    ///
    /// [`ErreurRetrait`] si la source est inconnue, si une arrivée ne
    /// convient pas, ou si une fiche venue de cette seule source n'a pas de
    /// sort ; rien n'est alors changé.
    // [impl->req~retrait-d-une-source~1]
    pub fn retirer_source(
        &mut self,
        source: SourceId,
        sorts: &BTreeMap<FicheId, Sort>,
    ) -> Result<(), ErreurRetrait> {
        let apercu = self.apercu_retrait(source)?;
        let inadmise = sorts.values().find_map(|sort| match sort {
            Sort::Affecter(arrivee) if !apercu.arrivees.contains(arrivee) => Some(*arrivee),
            _ => None,
        });
        if let Some(arrivee) = inadmise {
            return Err(ErreurRetrait::ArriveeInadmise(arrivee));
        }
        let choisis: Vec<(FicheId, Sort)> = apercu
            .seules
            .iter()
            .map(|id| sorts.get(id).map(|sort| (*id, *sort)))
            .collect::<Option<_>>()
            .ok_or(ErreurRetrait::ListeChangee)?;

        let depart = self.annuaire(source);
        for (id, sort) in choisis {
            match sort {
                Sort::Garder => {}
                Sort::Retirer => self.retirer_fiche(id),
                Sort::Affecter(arrivee) => self.affecter(id, (source, &depart), arrivee),
            }
        }
        for fiche in self.fiches.values_mut() {
            fiche.detacher(source);
        }
        for decision in self
            .decisions
            .iter_mut()
            .filter(|d| d.est_ouverte() && d.source == source)
        {
            decision.statut = Statut::Resolue;
        }
        self.a_supprimer.retain(|(s, _)| *s != source);
        self.ignorees.retain(|(s, _)| *s != source);
        self.sources.retirer(source);
        Ok(())
    }

    /// Oublie toutes les copies d'une source sans toucher aux fiches : liens,
    /// copies écartées ou à supprimer, décisions ouvertes. La source reste
    /// configurée ; sa prochaine lecture passe par la détection des doublons.
    ///
    /// Sert quand les identifiants de la source ne désignent plus les mêmes
    /// contacts, comme les rangs d'une SIM lue sur un autre téléphone.
    // [impl->req~restauration-sur-un-autre-appareil~1]
    pub fn oublier_copies(&mut self, source: SourceId) {
        for fiche in self.fiches.values_mut() {
            fiche.detacher(source);
        }
        for decision in self
            .decisions
            .iter_mut()
            .filter(|d| d.est_ouverte() && d.source == source)
        {
            decision.statut = Statut::Resolue;
        }
        self.a_supprimer.retain(|(s, _)| *s != source);
        self.ignorees.retain(|(s, _)| *s != source);
    }

    /// Retire une fiche du référentiel, sans suppression sur aucune source.
    fn retirer_fiche(&mut self, id: FicheId) {
        self.fiches.remove(&id);
        self.clore_decisions_de(id);
        for decision in self.decisions.iter_mut().filter(|d| {
            d.est_ouverte() && matches!(d.nature, Nature::DoublonProbable { autre } if autre == id)
        }) {
            decision.statut = Statut::Resolue;
        }
        self.oublier_fiche(id);
    }

    /// Lie une fiche à une source où elle n'a pas encore de copie : elle y
    /// sera créée à la prochaine synchronisation, avec les propriétés non
    /// interprétées de sa copie de départ.
    fn affecter(
        &mut self,
        id: FicheId,
        (depart, annuaire): (SourceId, &Annuaire),
        arrivee: SourceId,
    ) {
        let Some(version) = self.sources.source(arrivee).map(|s| s.version) else {
            return;
        };
        let Some(fiche) = self.fiches.get_mut(&id) else {
            return;
        };
        let mut lien = Lien::new(arrivee, id.to_string());
        lien.a_restaurer = true;
        lien.carte = fiche.lien(depart).and_then(|ancien| {
            let carte: Carte = lire(ancien.carte.as_deref()?).ok()?.into_iter().next()?;
            Some(
                carte
                    .transposer(version, &lien.uid, fiche, annuaire, &ancien.memoire)
                    .ecrire(),
            )
        });
        fiche.lier(lien);
    }
}

#[cfg(test)]
mod tests;
