//! Rattachement d'une relation sans fiche à la fiche que l'utilisateur
//! désigne, et fiches à lui proposer.
//!
//! Le choix se retient dans la mémoire de chaque copie (ADR-0011) : la carte
//! de la source n'est pas réécrite, et la relation reste reliée aux
//! synchronisations suivantes.
// [impl->req~relier-une-relation~1]

use super::{ErreurRelation, Relation, RelationSansFiche, TypeRelation};
use crate::champ::Champ;
use crate::corbeille::Reliure;
use crate::identifiants::FicheId;
use crate::normalisation::mots_plies;
use crate::referentiel::Referentiel;
use crate::temps::Horodatage;
use crate::vcard::{Memoire, lire};

/// Longueur à partir de laquelle deux mots se rejoignent à une lettre près.
const MOT_LONG: usize = 4;

/// Type d'une relation à laquelle la source n'en donne aucun.
const TYPE_PAR_DEFAUT: &str = "Relation";

impl Referentiel {
    /// Relie une relation sans fiche à une fiche, dans toutes les sources qui
    /// la donnent. La relation reste sur la fiche dont la carte la porte.
    ///
    /// # Errors
    ///
    /// Celles de [`Referentiel::lier`], et [`ErreurRelation::DejaReliee`] si
    /// aucune source ne donne plus cette relation ; rien n'est alors modifié.
    pub fn relier(
        &mut self,
        fiche: FicheId,
        relation: &RelationSansFiche,
        liee: FicheId,
        date: Horodatage,
    ) -> Result<(), ErreurRelation> {
        let Some(porteuse) = self.fiches.get(&fiche) else {
            return Err(ErreurRelation::FicheInconnue(fiche));
        };
        let ecritures: Vec<_> = porteuse
            .liens()
            .flat_map(|lien| {
                let cartes = lien.carte.as_deref().and_then(|c| lire(c).ok());
                cartes
                    .into_iter()
                    .flatten()
                    .take(1)
                    .flat_map(|carte| carte.relations_sans_fiche(&lien.memoire))
                    .filter(|(_, vue)| vue == relation)
                    .map(|(rendu, _)| (lien.source, rendu))
            })
            .collect();
        if ecritures.is_empty() {
            return Err(ErreurRelation::DejaReliee(relation.nom.clone()));
        }
        let type_relation = relation
            .type_relation
            .clone()
            .unwrap_or_else(|| TypeRelation::depuis_texte(TYPE_PAR_DEFAUT));
        self.verifier_lien(fiche, &type_relation, liee)?;
        // Même si l'autre fiche dit déjà ce lien : absente d'ici, la relation
        // passerait pour retirée et la source perdrait sa ligne.
        self.ajouter_relation(fiche, type_relation.clone(), liee, date);
        let texte = Relation {
            type_relation,
            fiche: liee,
        }
        .texte();
        let Some(porteuse) = self.fiches.get_mut(&fiche) else {
            return Err(ErreurRelation::FicheInconnue(fiche));
        };
        for (source, rendu) in ecritures {
            if let Some(lien) = porteuse.lien_mut(source) {
                lien.memoire.insert(rendu, texte.clone());
                // La copie porte déjà cette relation : rien à lui écrire.
                let base = lien.base.entry(Champ::Relation).or_default();
                if !base.contains(&texte) {
                    base.push(texte.clone());
                }
            }
        }
        Ok(())
    }

    /// Refait un rattachement défait par la suppression de la fiche liée, si
    /// la copie écrit toujours cette relation.
    pub(crate) fn rattacher(&mut self, reliure: &Reliure) {
        let Some(lien) = self
            .toutes_mut()
            .find(|f| f.id() == reliure.porteuse)
            .and_then(|f| f.lien_mut(reliure.source))
        else {
            return;
        };
        let ecrite = lien
            .carte
            .as_deref()
            .and_then(|c| lire(c).ok())
            .and_then(|cartes| cartes.into_iter().next())
            .is_some_and(|carte| {
                carte
                    .relations_sans_fiche(&Memoire::new())
                    .iter()
                    .any(|(rendu, _)| *rendu == reliure.rendu)
            });
        if !ecrite || lien.memoire.contains_key(&reliure.rendu) {
            return;
        }
        lien.memoire
            .insert(reliure.rendu.clone(), reliure.texte.clone());
        let base = lien.base.entry(Champ::Relation).or_default();
        if !base.contains(&reliure.texte) {
            base.push(reliure.texte.clone());
        }
    }

    /// Défait le rattachement des relations retirées dont le nom, dans la
    /// source, ne mène pas de lui-même à la fiche liée.
    pub(super) fn oublier_reliures(&mut self, fiche: FicheId, retirer: impl Fn(&Relation) -> bool) {
        let Some(porteuse) = self.fiches.get(&fiche) else {
            return;
        };
        let mut oubliees = Vec::new();
        for lien in porteuse.liens() {
            let retirees: Vec<(&String, &String, FicheId)> = lien
                .memoire
                .iter()
                .filter_map(|(rendu, texte)| {
                    let relation = Relation::depuis_texte(texte)?;
                    retirer(&relation).then_some((rendu, texte, relation.fiche))
                })
                .collect();
            if retirees.is_empty() {
                continue;
            }
            let Some(carte) = lien
                .carte
                .as_deref()
                .and_then(|c| lire(c).ok())
                .and_then(|cartes| cartes.into_iter().next())
            else {
                continue;
            };
            let annuaire = self.annuaire(lien.source);
            let par_nom = carte.relations_sans_fiche(&Memoire::new());
            for (rendu, texte, liee) in retirees {
                let a_la_main = par_nom
                    .iter()
                    .any(|(r, vue)| r == rendu && annuaire.fiche_de_nom(&vue.nom) != Some(liee));
                if a_la_main {
                    oubliees.push((lien.source, rendu.clone(), texte.clone()));
                }
            }
        }
        let Some(porteuse) = self.fiches.get_mut(&fiche) else {
            return;
        };
        for (source, rendu, texte) in oubliees {
            if let Some(lien) = porteuse.lien_mut(source) {
                lien.memoire.remove(&rendu);
                if let Some(base) = lien.base.get_mut(&Champ::Relation) {
                    base.retain(|t| *t != texte);
                }
            }
        }
    }

    /// Fiches dont le nom ressemble à celui d'une relation, de la plus
    /// ressemblante à la moins, hors la fiche qui la porte.
    #[must_use]
    pub fn fiches_ressemblantes(&self, porteuse: FicheId, nom: &str) -> Vec<FicheId> {
        let cherches = mots_plies(nom);
        let mut trouvees: Vec<(usize, FicheId)> = self
            .fiches
            .values()
            .filter(|f| f.id() != porteuse)
            .filter_map(|f| {
                let affiche = f.valeurs(Champ::NomAffiche).first()?;
                let note = ressemblance(&cherches, &mots_plies(&affiche.texte))?;
                Some((note, f.id()))
            })
            .collect();
        trouvees.sort_by_key(|(note, _)| std::cmp::Reverse(*note));
        trouvees.into_iter().map(|(_, id)| id).collect()
    }
}

/// Ressemblance de deux noms, sur 100, quel que soit l'ordre des mots ;
/// aucune si moins de la moitié des mots se rejoignent, à moins que l'un des
/// noms ne soit contenu dans l'autre (« Marine » et « Marine Dupont »).
fn ressemblance(a: &[String], b: &[String]) -> Option<usize> {
    let (court, long) = if a.len() <= b.len() { (a, b) } else { (b, a) };
    let mut libres: Vec<&String> = long.iter().collect();
    let (mut communs, mut note) = (0, 0);
    for mot in court {
        let exact = libres.iter().position(|l| *l == mot);
        let position = exact.or_else(|| libres.iter().position(|l| a_une_lettre_pres(l, mot)));
        if let Some(position) = position {
            libres.remove(position);
            communs += 1;
            note += if exact.is_some() { 100 } else { 90 };
        }
    }
    let retenue = communs > 0 && (communs == court.len() || communs * 2 >= long.len());
    retenue.then(|| note / long.len())
}

/// Vrai si deux mots longs ne diffèrent que d'une lettre, changée, ajoutée
/// ou retirée.
fn a_une_lettre_pres(a: &str, b: &str) -> bool {
    let (a, b): (Vec<char>, Vec<char>) = (a.chars().collect(), b.chars().collect());
    let court = a.len().min(b.len());
    if court < MOT_LONG {
        return false;
    }
    let debut = a.iter().zip(&b).take_while(|(x, y)| x == y).count();
    let fin = a
        .iter()
        .rev()
        .zip(b.iter().rev())
        .take_while(|(x, y)| x == y)
        .count()
        .min(court - debut);
    a.len().max(b.len()) - debut - fin <= 1
}
