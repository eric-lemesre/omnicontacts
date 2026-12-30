//! Reprise des groupes d'un export vCard : les fiches existantes s'y rangent,
//! rien d'autre n'est lu ni créé.
// [impl->req~reprise-des-groupes~1]

use std::collections::{BTreeMap, BTreeSet};

use crate::champ::Champ;
use crate::groupes::{ErreurGroupe, chemin};
use crate::identifiants::{FicheId, SourceId};
use crate::normalisation::{cle, mots_plies};
use crate::referentiel::Referentiel;
use crate::temps::Horodatage;
use crate::vcard::Carte;

/// Groupes que Google tient lui-même : tous les contacts, et les favoris.
const DU_SYSTEME: [&str; 4] = ["mycontacts", "my contacts", "starred", "starred in android"];

/// Groupe lu dans un export.
#[derive(Debug, Clone, PartialEq, Eq, Default)]
pub struct GroupeLu {
    /// Fiches reconnues.
    pub fiches: BTreeSet<FicheId>,
    /// Cartes dont aucune fiche n'est reconnue avec certitude.
    pub introuvables: usize,
}

/// Mots d'un nom, dans un ordre qui ne dépend pas de celui de la source.
fn nom_plie(texte: &str) -> Vec<String> {
    let mut mots = mots_plies(texte);
    mots.sort();
    mots
}

/// Contact d'un service, réduit à ce qui le fait reconnaître et le range.
#[derive(Debug, Clone, PartialEq, Eq, Default)]
pub struct ContactRange {
    /// Nom affiché, s'il en a un.
    pub nom: Option<String>,
    /// Numéros et adresses électroniques.
    pub moyens: Vec<(Champ, String)>,
    /// Groupes où le service le range, par leur nom.
    pub groupes: Vec<String>,
}

impl From<&Carte> for ContactRange {
    fn from(carte: &Carte) -> Self {
        let valeurs = carte.valeurs(SourceId::nouveau(), Horodatage::depuis_millis(0));
        let textes = |champ: Champ| {
            let siennes = valeurs.get(&champ).into_iter().flatten();
            siennes.map(|v| v.texte.clone())
        };
        Self {
            nom: textes(Champ::NomAffiche).next(),
            moyens: [Champ::Telephone, Champ::Email]
                .into_iter()
                .flat_map(|champ| textes(champ).map(move |t| (champ, t)))
                .collect(),
            groupes: textes(Champ::Groupes).collect(),
        }
    }
}

/// Contacts d'un service, rapportés aux fiches.
#[derive(Debug, Clone, PartialEq, Eq, Default)]
pub(super) struct Rattachement {
    /// Groupes lus, par leur chemin.
    pub groupes: BTreeMap<String, GroupeLu>,
    /// Fiches dont un contact au moins est reconnu, rangé ou non.
    pub reconnues: BTreeSet<FicheId>,
}

impl Referentiel {
    /// Groupes des contacts d'un service, et leurs fiches.
    #[must_use]
    pub fn groupes_des_contacts(&self, contacts: &[ContactRange]) -> BTreeMap<String, GroupeLu> {
        self.reconnaitre(contacts, self.groupes()).groupes
    }

    /// Rapporte des contacts aux fiches, et leurs groupes à ceux de `connus`
    /// qui ne diffèrent que par la casse.
    ///
    /// Une fiche se reconnaît à son nom et à un numéro ou une adresse en
    /// commun ; sinon à son seul nom, s'il est unique. Un numéro seul ne
    /// suffit que pour un contact sans nom : un foyer en partage un.
    pub(super) fn reconnaitre(
        &self,
        contacts: &[ContactRange],
        connus: impl IntoIterator<Item = String>,
    ) -> Rattachement {
        let mut par_nom: BTreeMap<Vec<String>, BTreeSet<FicheId>> = BTreeMap::new();
        let mut par_moyen: BTreeMap<(Champ, String), BTreeSet<FicheId>> = BTreeMap::new();
        for fiche in self.fiches() {
            for nom in fiche.textes(Champ::NomAffiche) {
                par_nom
                    .entry(nom_plie(&nom))
                    .or_default()
                    .insert(fiche.id());
            }
            for champ in [Champ::Telephone, Champ::Email] {
                for texte in fiche.textes(champ) {
                    par_moyen
                        .entry((champ, cle(champ, &texte)))
                        .or_default()
                        .insert(fiche.id());
                }
            }
        }
        // « famille » rejoint le groupe « Famille » s'il existe.
        let connus: BTreeMap<String, String> =
            connus.into_iter().map(|g| (g.to_lowercase(), g)).collect();
        let mut lus = Rattachement::default();
        for contact in contacts {
            let homonymes = contact
                .nom
                .as_deref()
                .map(nom_plie)
                .filter(|n| !n.is_empty())
                .map(|n| par_nom.get(&n).cloned().unwrap_or_default());
            let joints: BTreeSet<FicheId> = contact
                .moyens
                .iter()
                .filter_map(|(champ, t)| par_moyen.get(&(*champ, cle(*champ, t))))
                .flatten()
                .copied()
                .collect();
            let trouvees = match homonymes {
                None => joints,
                Some(homonymes) => {
                    let sures: BTreeSet<FicheId> = &homonymes & &joints;
                    if sures.is_empty() { homonymes } else { sures }
                }
            };
            if trouvees.len() == 1 {
                lus.reconnues.extend(&trouvees);
            }
            for texte in &contact.groupes {
                let lu = chemin(texte.trim_start_matches("* "));
                let plie = lu.to_lowercase();
                if lu.is_empty() || DU_SYSTEME.contains(&plie.as_str()) {
                    continue;
                }
                let groupe = lus
                    .groupes
                    .entry(connus.get(&plie).cloned().unwrap_or(lu))
                    .or_default();
                // Plusieurs fiches possibles, sans rien pour trancher : aucune.
                match trouvees.len() {
                    1 => groupe.fiches.extend(&trouvees),
                    _ => groupe.introuvables += 1,
                }
            }
        }
        lus
    }

    /// Ajoute des fiches à un groupe, en gardant leurs autres groupes ; rend
    /// combien n'y étaient pas.
    ///
    /// # Errors
    ///
    /// [`ErreurGroupe::FicheInconnue`] ; les fiches précédentes sont rangées.
    pub fn joindre_au_groupe(
        &mut self,
        groupe: &str,
        fiches: &BTreeSet<FicheId>,
        date: Horodatage,
    ) -> Result<usize, ErreurGroupe> {
        let mut ajoutees = 0;
        for &fiche in fiches {
            let mut siens = self.groupes_de(fiche);
            if siens.iter().any(|g| g == groupe) {
                continue;
            }
            siens.push(groupe.to_owned());
            let siens: Vec<&str> = siens.iter().map(String::as_str).collect();
            self.ranger(fiche, &siens, date)?;
            ajoutees += 1;
        }
        Ok(ajoutees)
    }
}
