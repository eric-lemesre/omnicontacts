//! Relations dans les vCard : `RELATED` en 4.0, convention Apple
//! (`X-ABRELATEDNAMES` et `X-ABLabel` d'un même groupe) en 3.0 (ADR-0011).
// [impl->req~synchronisation-relations~1]

use std::collections::BTreeMap;

use super::{Carte, Parametre, Propriete, Version};
use crate::identifiants::FicheId;
use crate::relations::{Relation, RelationSansFiche, TypeRelation};

/// Mémoire des relations d'une copie : chaque écriture de relation déjà lue
/// ou écrite dans la source, et le texte de la relation qu'elle désigne.
pub type Memoire = BTreeMap<String, String>;

/// Ce qu'il faut savoir des fiches pour désigner une fiche liée dans une
/// source : l'UID de sa copie dans cette source, et son nom affiché.
#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct Annuaire {
    par_uid: BTreeMap<String, FicheId>,
    uids: BTreeMap<FicheId, String>,
    par_nom: BTreeMap<String, Vec<FicheId>>,
    noms: BTreeMap<FicheId, String>,
}

impl Annuaire {
    /// Annuaire vide : aucune fiche liée ne s'y désigne.
    #[must_use]
    pub fn new() -> Self {
        Self::default()
    }

    /// Ajoute une fiche, avec son nom affiché et l'UID de sa copie dans la
    /// source, s'ils existent.
    pub fn ajouter(&mut self, fiche: FicheId, nom: Option<&str>, uid: Option<&str>) {
        if let Some(nom) = nom.map(str::trim).filter(|n| !n.is_empty()) {
            self.par_nom.entry(nom.to_owned()).or_default().push(fiche);
            self.noms.insert(fiche, nom.to_owned());
        }
        if let Some(uid) = uid.map(str::trim).filter(|u| !u.is_empty()) {
            self.par_uid.insert(uid.to_owned(), fiche);
            self.uids.insert(fiche, uid.to_owned());
        }
    }

    fn fiche_de_uid(&self, uid: &str) -> Option<FicheId> {
        self.par_uid.get(uid.trim()).copied()
    }

    /// Fiche d'un nom affiché, s'il n'est porté que par elle.
    pub(crate) fn fiche_de_nom(&self, nom: &str) -> Option<FicheId> {
        match self.par_nom.get(nom.trim()).map(Vec::as_slice) {
            Some([fiche]) => Some(*fiche),
            _ => None,
        }
    }

    /// Nom affiché d'une fiche, s'il la désigne seule.
    fn nom_unique(&self, fiche: FicheId) -> Option<&str> {
        self.noms
            .get(&fiche)
            .filter(|nom| self.fiche_de_nom(nom) == Some(fiche))
            .map(String::as_str)
    }

    /// Vrai si la relation peut s'écrire dans une carte de cette version :
    /// la fiche liée y a une copie (4.0), ou un nom qui la désigne seule.
    #[must_use]
    pub fn peut_porter(&self, texte: &str, version: Version) -> bool {
        Relation::depuis_texte(texte).is_some_and(|r| {
            (version == Version::V4 && self.uids.contains_key(&r.fiche))
                || self.nom_unique(r.fiche).is_some()
        })
    }
}

/// Relation lue d'une propriété.
pub(super) struct Lue {
    /// Texte de la relation, au format du champ `Relation`.
    pub(super) texte: String,
    /// Propriété compagne, qui porte le libellé (convention Apple).
    pub(super) compagnon: Option<usize>,
    /// Écriture de la relation, clé de la mémoire.
    pub(super) rendu: String,
}

/// Relation telle que la carte l'écrit, avant de chercher la fiche liée.
struct Ecrite {
    /// Type, si l'écriture en porte un que l'on sait lire.
    type_relation: Option<TypeRelation>,
    /// Nom ou identifiant de la personne liée.
    valeur: String,
    /// Vrai si la valeur est un nom, et non un identifiant.
    par_nom: bool,
    compagnon: Option<usize>,
    rendu: String,
}

/// Écriture de relation portée par la propriété d'indice donné.
fn ecrite(carte: &Carte, indice: usize) -> Option<Ecrite> {
    let propriete = carte.proprietes.get(indice)?;
    if propriete.nom == "RELATED" {
        let types = propriete.types();
        let libelle = parametre(propriete, "X-ABLABEL");
        let type_relation = match &libelle {
            Some(libelle) => Some(TypeRelation::depuis_texte(libelle)),
            None => types.iter().find_map(|t| type_rfc(t)),
        };
        let par_nom = parametre(propriete, "VALUE").is_some_and(|v| v.eq_ignore_ascii_case("text"));
        let valeur = if par_nom {
            decoder(&propriete.valeur)
        } else {
            propriete.valeur.trim().to_owned()
        };
        let rendu = format!(
            "RELATED|{}|{}|{valeur}",
            types.join(","),
            libelle.unwrap_or_default()
        );
        Some(Ecrite {
            type_relation,
            valeur,
            par_nom,
            compagnon: None,
            rendu,
        })
    } else if propriete.nom == "X-ABRELATEDNAMES" {
        let trouve = propriete.groupe.as_deref().and_then(|groupe| {
            carte.proprietes.iter().enumerate().find_map(|(i, p)| {
                (p.nom == "X-ABLABEL"
                    && p.groupe
                        .as_deref()
                        .is_some_and(|g| g.eq_ignore_ascii_case(groupe)))
                .then(|| (i, decoder(&p.valeur)))
            })
        });
        let (compagnon, libelle) = trouve.unzip();
        let libelle = libelle.unwrap_or_default();
        let valeur = decoder(&propriete.valeur);
        Some(Ecrite {
            type_relation: type_apple(&libelle),
            rendu: format!("X-ABRELATEDNAMES|{libelle}|{valeur}"),
            valeur,
            par_nom: true,
            compagnon,
        })
    } else {
        None
    }
}

/// Relations écrites par un nom qui n'a mené à aucune fiche : elles sont
/// absentes de la mémoire de la copie. Chacune vient avec son écriture, clé
/// de cette mémoire.
// [impl->req~relations-sans-fiche~1]
pub(super) fn sans_fiche(carte: &Carte, memoire: &Memoire) -> Vec<(String, RelationSansFiche)> {
    (0..carte.proprietes.len())
        .filter_map(|indice| {
            let ecrite = ecrite(carte, indice)?;
            let nom = ecrite.valeur.trim();
            if !ecrite.par_nom || nom.is_empty() || memoire.contains_key(&ecrite.rendu) {
                return None;
            }
            // Un type hors du RFC 6350 (`TYPE=partner`) se lit comme le
            // libellé Apple de même nom.
            let type_relation = ecrite.type_relation.or_else(|| {
                let types = carte.proprietes.get(indice)?.types();
                type_apple(&format!("_$!<{}>!$_", types.first()?))
            });
            let relation = RelationSansFiche {
                type_relation,
                nom: nom.to_owned(),
            };
            Some((ecrite.rendu, relation))
        })
        .collect()
}

/// Relation portée par la propriété d'indice donné, si c'en est une que
/// l'on sait résoudre ; sinon la propriété reste conservée telle quelle.
pub(super) fn lire(
    carte: &Carte,
    indice: usize,
    annuaire: &Annuaire,
    memoire: &Memoire,
) -> Option<Lue> {
    let Ecrite {
        type_relation,
        valeur,
        par_nom,
        compagnon,
        rendu,
    } = ecrite(carte, indice)?;
    // La mémoire d'abord : une relation reliée à la main peut être d'un type
    // que l'écriture ne donne pas.
    if let Some(texte) = memoire.get(&rendu) {
        return Some(Lue {
            texte: texte.clone(),
            compagnon,
            rendu,
        });
    }
    let type_relation = type_relation?;
    let fiche = if par_nom {
        annuaire.fiche_de_nom(&valeur)?
    } else {
        let uid = valeur
            .get(..9)
            .filter(|debut| debut.eq_ignore_ascii_case("urn:uuid:"))
            .and_then(|_| valeur.get(9..))
            .unwrap_or(&valeur);
        annuaire
            .fiche_de_uid(uid)
            .or_else(|| annuaire.fiche_de_uid(&valeur))?
    };
    Some(Lue {
        texte: Relation {
            type_relation,
            fiche,
        }
        .texte(),
        compagnon,
        rendu,
    })
}

/// Propriétés qui écrivent une relation dans une carte de cette version ;
/// aucune si la fiche liée ne peut s'y désigner. `groupe` est le dernier
/// numéro de groupe `itemN` employé dans la carte.
pub(super) fn produire(
    texte: &str,
    version: Version,
    annuaire: &Annuaire,
    groupe: &mut u32,
) -> Vec<Propriete> {
    let Some(relation) = Relation::depuis_texte(texte) else {
        return Vec::new();
    };
    match version {
        Version::V4 => {
            let mut parametres = vec![Parametre {
                nom: "TYPE".to_owned(),
                valeurs: vec![
                    rfc_de(&relation.type_relation)
                        .unwrap_or("contact")
                        .to_owned(),
                ],
            }];
            if rfc_de(&relation.type_relation).is_none() {
                parametres.push(Parametre {
                    nom: "X-ABLABEL".to_owned(),
                    valeurs: vec![relation.type_relation.libelle().to_owned()],
                });
            }
            let valeur = if let Some(uid) = annuaire.uids.get(&relation.fiche) {
                if uid.contains(':') {
                    uid.clone()
                } else {
                    format!("urn:uuid:{uid}")
                }
            } else if let Some(nom) = annuaire.nom_unique(relation.fiche) {
                parametres.push(Parametre {
                    nom: "VALUE".to_owned(),
                    valeurs: vec!["text".to_owned()],
                });
                encoder(nom)
            } else {
                return Vec::new();
            };
            vec![Propriete::nouvelle("RELATED", parametres, valeur)]
        }
        Version::V3 => {
            let Some(nom) = annuaire.nom_unique(relation.fiche) else {
                return Vec::new();
            };
            par_nom(&libelle_apple(&relation.type_relation), nom, groupe)
        }
    }
}

/// Convention Apple : le nom lié, et son libellé dans le même groupe.
pub(super) fn par_nom(libelle: &str, nom: &str, groupe: &mut u32) -> Vec<Propriete> {
    *groupe += 1;
    let item = format!("item{groupe}");
    [("X-ABRELATEDNAMES", nom), ("X-ABLABEL", libelle)]
        .into_iter()
        .filter(|(_, texte)| !texte.is_empty())
        .map(|(propriete, texte)| {
            let mut propriete = Propriete::nouvelle(propriete, Vec::new(), encoder(texte));
            propriete.groupe = Some(item.clone());
            propriete
        })
        .collect()
}

/// Plus grand numéro `N` des groupes `itemN` des propriétés.
pub(super) fn dernier_groupe<'a>(proprietes: impl Iterator<Item = &'a Propriete>) -> u32 {
    proprietes
        .filter_map(|p| p.groupe.as_deref())
        .filter_map(|g| {
            g.get(..4)
                .filter(|debut| debut.eq_ignore_ascii_case("item"))
                .and_then(|_| g.get(4..))
        })
        .filter_map(|n| n.parse::<u32>().ok())
        .max()
        .unwrap_or(0)
}

fn parametre(propriete: &Propriete, nom: &str) -> Option<String> {
    propriete
        .parametres
        .iter()
        .find(|p| p.nom.eq_ignore_ascii_case(nom))
        .and_then(|p| p.valeurs.first())
        .cloned()
}

/// Type d'une valeur de `TYPE` du RFC 6350, s'il a un équivalent.
fn type_rfc(jeton: &str) -> Option<TypeRelation> {
    match jeton {
        "spouse" => Some(TypeRelation::Conjoint),
        "child" => Some(TypeRelation::Enfant),
        "parent" => Some(TypeRelation::Parent),
        "sibling" => Some(TypeRelation::FrereSoeur),
        "friend" => Some(TypeRelation::Ami),
        "colleague" | "co-worker" => Some(TypeRelation::Collegue),
        _ => None,
    }
}

/// Valeur de `TYPE` du RFC 6350 d'un type, s'il en a une.
const fn rfc_de(type_relation: &TypeRelation) -> Option<&'static str> {
    match type_relation {
        TypeRelation::Conjoint => Some("spouse"),
        TypeRelation::Enfant => Some("child"),
        TypeRelation::Parent => Some("parent"),
        TypeRelation::FrereSoeur => Some("sibling"),
        TypeRelation::Ami => Some("friend"),
        TypeRelation::Collegue => Some("colleague"),
        TypeRelation::Medecin | TypeRelation::Personnalise(_) => None,
    }
}

/// Type d'un libellé Apple : `_$!<Spouse>!$_` pour un libellé prédéfini,
/// sinon le libellé en clair. Aucun pour un libellé vide.
fn type_apple(libelle: &str) -> Option<TypeRelation> {
    let interne = libelle
        .trim()
        .strip_prefix("_$!<")
        .and_then(|l| l.strip_suffix(">!$_"));
    let Some(interne) = interne else {
        return (!libelle.trim().is_empty()).then(|| TypeRelation::depuis_texte(libelle));
    };
    Some(match interne.to_ascii_lowercase().as_str() {
        "spouse" | "partner" | "husband" | "wife" => TypeRelation::Conjoint,
        "child" | "son" | "daughter" => TypeRelation::Enfant,
        "parent" | "father" | "mother" => TypeRelation::Parent,
        "sibling" | "brother" | "sister" => TypeRelation::FrereSoeur,
        "friend" => TypeRelation::Ami,
        _ => TypeRelation::depuis_texte(interne),
    })
}

/// Libellé Apple d'un type.
fn libelle_apple(type_relation: &TypeRelation) -> String {
    match type_relation {
        TypeRelation::Conjoint => "_$!<Spouse>!$_".to_owned(),
        TypeRelation::Enfant => "_$!<Child>!$_".to_owned(),
        TypeRelation::Parent => "_$!<Parent>!$_".to_owned(),
        TypeRelation::Ami => "_$!<Friend>!$_".to_owned(),
        autre => autre.libelle().to_owned(),
    }
}

fn decoder(valeur: &str) -> String {
    super::ecriture::decoder(crate::champ::Champ::Note, valeur)
}

fn encoder(texte: &str) -> String {
    super::ecriture::encoder(crate::champ::Champ::Note, texte)
}
