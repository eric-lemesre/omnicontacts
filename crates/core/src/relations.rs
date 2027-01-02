//! Relations entre fiches : types, réciproques, fiche « moi », et leur
//! portage dans les vCard (ADR-0011).
//!
//! Une relation est une valeur du champ [`Champ::Relation`] de la fiche qui
//! la porte : son type et l'identifiant maître de la fiche liée, jamais son
//! nom. Le nom n'apparaît qu'à l'écriture vers une source qui ne sait
//! désigner la fiche liée autrement.
// [impl->req~liens-types~1]
// [impl->req~lien-par-identifiant-maitre~1]

mod reliure;

use std::collections::BTreeMap;

use crate::champ::{Champ, Provenance, Valeur};
use crate::identifiants::FicheId;
use crate::normalisation::mots_plies;
use crate::referentiel::Referentiel;
use crate::temps::Horodatage;
use crate::vcard::lire;

/// Relation dont une source ne donne que le nom de la personne liée,
/// qu'aucune fiche ne porte seule. Elle se montre, mais ne mène nulle part.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct RelationSansFiche {
    /// Type de la relation, si la source en donne un lisible.
    pub type_relation: Option<TypeRelation>,
    /// Nom de la personne liée, tel que la source l'écrit.
    pub nom: String,
}

/// Famille de liens, pour les choisir et les montrer ensemble.
// [impl->req~categories-de-liens~1]
#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Hash)]
pub enum Categorie {
    /// Parents et alliés.
    Famille,
    /// Amis et voisins.
    Amis,
    /// Soignants.
    Sante,
    /// Relations de travail.
    Travail,
    /// Tout autre lien.
    Autres,
}

impl Categorie {
    /// Catégories, dans l'ordre de présentation.
    pub const TOUTES: [Self; 5] = [
        Self::Famille,
        Self::Amis,
        Self::Sante,
        Self::Travail,
        Self::Autres,
    ];
}

/// Type d'une relation : l'un des types prédéfinis, ou un libellé choisi par
/// l'utilisateur.
#[derive(Debug, Clone, PartialEq, Eq, PartialOrd, Ord, Hash)]
pub enum TypeRelation {
    /// Conjoint.
    Conjoint,
    /// Enfant.
    Enfant,
    /// Parent.
    Parent,
    /// Frère ou sœur.
    FrereSoeur,
    /// Ami.
    Ami,
    /// Collègue.
    Collegue,
    /// Médecin.
    Medecin,
    /// Type personnalisé, désigné par son libellé.
    Personnalise(String),
}

impl TypeRelation {
    /// Libellés usuels sans type prédéfini, proposés avant même d'avoir
    /// servi ; les spécialités de santé sont à part ([`SOIGNANTS`]).
    pub const USUELS: [&'static str; 17] = [
        "Grand-parent",
        "Petit-enfant",
        "Oncle",
        "Tante",
        "Neveu",
        "Nièce",
        "Cousin",
        "Cousine",
        "Beau-frère",
        "Belle-sœur",
        "Parrain",
        "Marraine",
        "Filleul",
        "Voisin",
        "Responsable",
        "Collaborateur",
        "Client",
    ];

    /// Types prédéfinis, dans l'ordre de présentation.
    pub const PREDEFINIS: [Self; 7] = [
        Self::Conjoint,
        Self::Enfant,
        Self::Parent,
        Self::FrereSoeur,
        Self::Ami,
        Self::Collegue,
        Self::Medecin,
    ];

    /// Jeton enregistré du type : un mot fixe pour un type prédéfini, le
    /// libellé pour un type personnalisé.
    #[must_use]
    pub fn jeton(&self) -> &str {
        match self {
            Self::Conjoint => "conjoint",
            Self::Enfant => "enfant",
            Self::Parent => "parent",
            Self::FrereSoeur => "frere-soeur",
            Self::Ami => "ami",
            Self::Collegue => "collegue",
            Self::Medecin => "medecin",
            Self::Personnalise(libelle) => libelle,
        }
    }

    /// Libellé du type, tel que l'affiche l'application.
    #[must_use]
    pub fn libelle(&self) -> &str {
        match self {
            Self::Conjoint => "Conjoint",
            Self::Enfant => "Enfant",
            Self::Parent => "Parent",
            Self::FrereSoeur => "Frère/sœur",
            Self::Ami => "Ami",
            Self::Collegue => "Collègue",
            Self::Medecin => "Médecin",
            Self::Personnalise(libelle) => libelle,
        }
    }

    /// Type désigné par un jeton ou un libellé : un type prédéfini si le
    /// texte est son jeton ou son libellé, sans tenir compte de la casse ;
    /// sinon un type personnalisé, espaces de bord retirées.
    #[must_use]
    pub fn depuis_texte(texte: &str) -> Self {
        let texte = texte.trim();
        Self::PREDEFINIS
            .into_iter()
            .find(|t| {
                t.jeton().eq_ignore_ascii_case(texte)
                    || t.libelle().to_lowercase() == texte.to_lowercase()
            })
            .unwrap_or_else(|| Self::Personnalise(texte.to_owned()))
    }

    /// Catégorie du type ; celle de son inverse déduit est la même, et un
    /// libellé inconnu va aux autres liens.
    // [impl->req~categories-de-liens~1]
    #[must_use]
    pub fn categorie(&self) -> Categorie {
        match self {
            Self::Conjoint | Self::Enfant | Self::Parent | Self::FrereSoeur => {
                return Categorie::Famille;
            }
            Self::Ami => return Categorie::Amis,
            Self::Collegue => return Categorie::Travail,
            Self::Medecin => return Categorie::Sante,
            Self::Personnalise(_) => {}
        }
        let jeton = self.jeton();
        let code = plier(jeton.strip_suffix(SUFFIXE_INVERSE).unwrap_or(jeton));
        let est = |libelles: &[&str]| libelles.iter().any(|l| plier(l) == code);
        if est(&FAMILLE) || est(&COUPLE) {
            Categorie::Famille
        } else if est(&["Voisin", "Voisine"]) {
            Categorie::Amis
        } else if est(&SOIGNANTS) || est(&["Patient"]) {
            Categorie::Sante
        } else if est(&TRAVAIL) {
            Categorie::Travail
        } else {
            Categorie::Autres
        }
    }

    /// Inverse fixé d'un type prédéfini ; aucun pour médecin et les types
    /// personnalisés, dont l'inverse se déclare.
    // [impl->req~reciproques-automatiques~2]
    #[must_use]
    pub const fn inverse_predefini(&self) -> Option<Self> {
        match self {
            Self::Conjoint => Some(Self::Conjoint),
            Self::Enfant => Some(Self::Parent),
            Self::Parent => Some(Self::Enfant),
            Self::FrereSoeur => Some(Self::FrereSoeur),
            Self::Ami => Some(Self::Ami),
            Self::Collegue => Some(Self::Collegue),
            Self::Medecin | Self::Personnalise(_) => None,
        }
    }

    /// Inverse naturel d'un type que l'utilisateur n'a pas déclaré : tout
    /// lien en a un. À défaut d'un mot connu, « Parrain » a pour inverse
    /// « Parrain de », qui se lit devant le nom de l'autre personne.
    // [impl->req~reciproques-deduites~1]
    fn inverse_naturel(&self) -> Self {
        if let Some(inverse) = self.inverse_predefini() {
            return inverse;
        }
        let code = plier(self.jeton());
        if SYMETRIQUES.contains(&code.as_str()) {
            return self.clone();
        }
        if SOIGNANTS.iter().any(|s| plier(s) == code) {
            return Self::Personnalise("Patient".to_owned());
        }
        let connu = INVERSES_NATURELS.iter().find_map(|(a, b)| {
            if plier(a) == code {
                Some(*b)
            } else if plier(b) == code {
                Some(*a)
            } else {
                None
            }
        });
        let inverse = connu.map_or_else(
            || {
                self.jeton().strip_suffix(SUFFIXE_INVERSE).map_or_else(
                    || format!("{}{SUFFIXE_INVERSE}", self.jeton()),
                    str::to_owned,
                )
            },
            str::to_owned,
        );
        Self::depuis_texte(&inverse)
    }

    /// Vrai si les deux types disent le même lien : une fiche déjà
    /// « conjoint » n'a pas à se montrer aussi « partenaire ».
    fn equivaut(&self, autre: &Self) -> bool {
        let couple = |t: &Self| *t == Self::Conjoint || COUPLE.contains(&plier(t.jeton()).as_str());
        plier(self.jeton()) == plier(autre.jeton()) || (couple(self) && couple(autre))
    }
}

/// Fin du libellé de l'inverse d'un type que rien d'autre ne nomme.
const SUFFIXE_INVERSE: &str = " de";

/// Soignants proposés, outre « Médecin » ; chacun a pour inverse « Patient ».
pub const SOIGNANTS: [&str; 30] = [
    "Médecin traitant",
    "Allergologue",
    "Cardiologue",
    "Chirurgien",
    "Dentiste",
    "Dermatologue",
    "Diététicien",
    "Endocrinologue",
    "Gastro-entérologue",
    "Gynécologue",
    "Infirmier",
    "Kinésithérapeute",
    "Néphrologue",
    "Neurologue",
    "Oncologue",
    "Ophtalmologue",
    "ORL",
    "Orthodontiste",
    "Orthophoniste",
    "Ostéopathe",
    "Pédiatre",
    "Pharmacien",
    "Pneumologue",
    "Podologue",
    "Psychiatre",
    "Psychologue",
    "Radiologue",
    "Rhumatologue",
    "Sage-femme",
    "Urologue",
];

/// Liens de parenté sans type prédéfini.
const FAMILLE: [&str; 19] = [
    "Grand-parent",
    "Petit-enfant",
    "Oncle",
    "Tante",
    "Oncle ou tante",
    "Neveu",
    "Nièce",
    "Neveu ou nièce",
    "Cousin",
    "Cousine",
    "Beau-frère",
    "Belle-sœur",
    "Beau-frère ou belle-sœur",
    "Parrain",
    "Marraine",
    "Filleul",
    "Famille",
    "Relative",
    "Ex-conjoint",
];

/// Liens de travail sans type prédéfini, codes de Google compris.
const TRAVAIL: [&str; 9] = [
    "Manager",
    "Responsable",
    "Collaborateur",
    "Assistant",
    "Associé",
    "Employeur",
    "Employé",
    "Client",
    "Fournisseur",
];

/// Codes et libellés, pliés, des partenaires de vie.
const COUPLE: [&str; 3] = ["domesticpartner", "partner", "partenaire"];

/// Codes et libellés, pliés, des liens qui valent dans les deux sens.
const SYMETRIQUES: [&str; 12] = [
    "domesticpartner",
    "partner",
    "partenaire",
    "relative",
    "famille",
    "cousin",
    "cousine",
    "voisin",
    "voisine",
    "associe",
    "exconjoint",
    "beaufrereoubellesoeur",
];

/// Types personnalisés courants et leur inverse, valables dans les deux
/// sens ; le premier couple qui porte un type l'emporte. « Manager »,
/// « Assistant » et « Referred by » sont des codes de Google.
const INVERSES_NATURELS: [(&str, &str); 17] = [
    ("Médecin", "Patient"),
    ("Manager", "Collaborateur"),
    ("Responsable", "Collaborateur"),
    ("Assistant", "Manager"),
    ("Referred by", "Personne recommandée"),
    ("Parrain", "Filleul"),
    ("Marraine", "Filleul"),
    ("Grand-parent", "Petit-enfant"),
    ("Oncle", "Neveu ou nièce"),
    ("Tante", "Neveu ou nièce"),
    ("Employeur", "Employé"),
    ("Client", "Fournisseur"),
    ("Oncle ou tante", "Neveu ou nièce"),
    ("Neveu", "Oncle ou tante"),
    ("Nièce", "Oncle ou tante"),
    ("Beau-frère", "Beau-frère ou belle-sœur"),
    ("Belle-sœur", "Beau-frère ou belle-sœur"),
];

/// Type sans casse, accents ni séparateurs : `DOMESTIC_PARTNER` et
/// `Domestic partner` se rejoignent, comme le jeton `medecin` et « Médecin ».
fn plier(jeton: &str) -> String {
    mots_plies(jeton).concat()
}

/// Relation portée par une fiche : son type et la fiche liée.
#[derive(Debug, Clone, PartialEq, Eq, PartialOrd, Ord, Hash)]
pub struct Relation {
    /// Type de la relation.
    pub type_relation: TypeRelation,
    /// Identifiant maître de la fiche liée.
    pub fiche: FicheId,
}

impl Relation {
    /// Vrai si deux relations d'une même fiche disent le même lien.
    fn equivaut(&self, autre: &Self) -> bool {
        self.fiche == autre.fiche && self.type_relation.equivaut(&autre.type_relation)
    }

    /// Texte de la valeur du champ `Relation` : le jeton du type, `;`
    /// échappé, puis l'identifiant de la fiche liée.
    #[must_use]
    pub fn texte(&self) -> String {
        let jeton = self
            .type_relation
            .jeton()
            .replace('\\', "\\\\")
            .replace(';', "\\;");
        format!("{jeton};{}", self.fiche)
    }

    /// Relation lue d'une valeur du champ `Relation`, si elle est bien
    /// formée.
    #[must_use]
    pub fn depuis_texte(texte: &str) -> Option<Self> {
        let (jeton, fiche) = texte.rsplit_once(';')?;
        let fiche = fiche.trim().parse().ok()?;
        let mut type_texte = String::with_capacity(jeton.len());
        let mut caracteres = jeton.chars();
        while let Some(c) = caracteres.next() {
            if c == '\\' {
                type_texte.extend(caracteres.next());
            } else {
                type_texte.push(c);
            }
        }
        if type_texte.trim().is_empty() {
            return None;
        }
        Some(Self {
            type_relation: TypeRelation::depuis_texte(&type_texte),
            fiche,
        })
    }
}

/// Liens que chaque fiche reçoit d'autres fiches : pour chacun, la fiche qui
/// le porte et son type.
#[derive(Debug, Clone, PartialEq, Eq, Default)]
pub struct LiensRecus(BTreeMap<FicheId, Vec<Relation>>);

/// Erreur d'une opération sur les relations.
#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
pub enum ErreurRelation {
    /// Aucune fiche de cet identifiant.
    #[error("fiche inconnue : {0}")]
    FicheInconnue(FicheId),
    /// Une fiche ne se lie pas à elle-même.
    #[error("une fiche ne se lie pas à elle-même : {0}")]
    LienSurSoi(FicheId),
    /// Le libellé d'un type personnalisé est vide.
    #[error("le libellé d'un type de relation ne peut être vide")]
    LibelleVide,
    /// Aucune source ne donne cette relation sans fiche.
    #[error("la relation vers « {0} » n'est plus à relier")]
    DejaReliee(String),
    /// Ce type a déjà un inverse fixé.
    #[error("le type « {0} » a déjà un inverse fixé")]
    InverseFixe(String),
}

/// Inverses déclarés par l'utilisateur, valables dans les deux sens, entre
/// types sans inverse fixé (médecin et types personnalisés), par jeton.
#[derive(Debug, Clone, PartialEq, Eq, Default)]
pub struct Inverses(BTreeMap<String, String>);

impl Inverses {
    /// Couples déclarés, chacun une seule fois.
    pub fn couples(&self) -> impl Iterator<Item = (&str, &str)> {
        self.0
            .iter()
            .filter(|(a, b)| a <= b)
            .map(|(a, b)| (a.as_str(), b.as_str()))
    }

    /// Inverse d'un type : fixé pour un type prédéfini qui en a un, sinon
    /// celui que l'utilisateur a déclaré.
    // [impl->req~reciproques-automatiques~2]
    #[must_use]
    pub fn inverse(&self, type_relation: &TypeRelation) -> Option<TypeRelation> {
        type_relation.inverse_predefini().or_else(|| {
            self.0
                .get(type_relation.jeton())
                .map(|inverse| TypeRelation::depuis_texte(inverse))
        })
    }

    /// Inverse d'un type : fixé ou déclaré, sinon son inverse naturel.
    fn inverse_ou_naturel(&self, type_relation: &TypeRelation) -> TypeRelation {
        self.inverse(type_relation)
            .unwrap_or_else(|| type_relation.inverse_naturel())
    }

    /// Vrai si `aller`, d'une fiche vers une autre, et `retour`, de l'autre
    /// vers elle, disent le même lien. L'inverse se cherche des deux côtés :
    /// marraine et parrain ont tous deux pour inverse filleul.
    fn meme_lien(&self, aller: &TypeRelation, retour: &TypeRelation) -> bool {
        self.inverse_ou_naturel(aller).equivaut(retour)
            || self.inverse_ou_naturel(retour).equivaut(aller)
    }

    /// Déclare deux types inverses l'un de l'autre ; un type peut être son
    /// propre inverse. Remplace les déclarations précédentes de l'un et de
    /// l'autre.
    ///
    /// # Errors
    ///
    /// [`ErreurRelation::InverseFixe`] si l'un des types a un inverse fixé ;
    /// [`ErreurRelation::LibelleVide`] pour un libellé vide.
    pub fn declarer(&mut self, a: &TypeRelation, b: &TypeRelation) -> Result<(), ErreurRelation> {
        for t in [a, b] {
            if t.jeton().trim().is_empty() {
                return Err(ErreurRelation::LibelleVide);
            }
            if t.inverse_predefini().is_some() {
                return Err(ErreurRelation::InverseFixe(t.libelle().to_owned()));
            }
        }
        for t in [a, b] {
            if let Some(ancien) = self.0.remove(t.jeton()) {
                self.0.remove(&ancien);
            }
        }
        self.0.insert(a.jeton().to_owned(), b.jeton().to_owned());
        self.0.insert(b.jeton().to_owned(), a.jeton().to_owned());
        Ok(())
    }
}

impl Referentiel {
    /// Fiche du propriétaire, si une fiche est désignée « moi ».
    #[must_use]
    pub const fn moi(&self) -> Option<FicheId> {
        self.moi
    }

    /// Désigne la fiche du propriétaire ; la précédente perd cette qualité.
    /// `None` retire la désignation.
    ///
    /// # Errors
    ///
    /// [`ErreurRelation::FicheInconnue`] ; la désignation est alors
    /// inchangée.
    // [impl->req~fiche-moi~1]
    pub fn designer_moi(&mut self, fiche: Option<FicheId>) -> Result<(), ErreurRelation> {
        if let Some(id) = fiche
            && !self.fiches.contains_key(&id)
        {
            return Err(ErreurRelation::FicheInconnue(id));
        }
        self.moi = fiche;
        Ok(())
    }

    /// Inverses déclarés des types de relation.
    #[must_use]
    pub const fn inverses(&self) -> &Inverses {
        &self.inverses
    }

    /// Inverses déclarés, modifiables.
    pub const fn inverses_mut(&mut self) -> &mut Inverses {
        &mut self.inverses
    }

    /// Relations portées par une fiche, dans leur ordre ; vide pour une
    /// fiche inconnue.
    #[must_use]
    pub fn relations(&self, fiche: FicheId) -> Vec<Relation> {
        self.fiches.get(&fiche).map_or_else(Vec::new, |f| {
            f.valeurs(Champ::Relation)
                .iter()
                .filter_map(|v| Relation::depuis_texte(&v.texte))
                .collect()
        })
    }

    /// Liens reçus par chaque fiche, relevés en un seul passage : à garder
    /// pour montrer beaucoup de fiches.
    #[must_use]
    pub fn liens_recus(&self) -> LiensRecus {
        let mut recus: BTreeMap<FicheId, Vec<Relation>> = BTreeMap::new();
        for porteuse in self.fiches.keys() {
            for lien in self.relations(*porteuse) {
                recus.entry(lien.fiche).or_default().push(Relation {
                    type_relation: lien.type_relation,
                    fiche: *porteuse,
                });
            }
        }
        LiensRecus(recus)
    }

    /// Relations d'une fiche à montrer : les siennes, puis celles que
    /// d'autres fiches déclarent envers elle, prises dans l'autre sens. Un
    /// carnet n'écrit souvent le lien que d'un côté.
    ///
    /// Une réciproque se déduit à la lecture : elle n'est ni enregistrée ni
    /// écrite dans une source. Elle ne double pas un lien que la fiche porte
    /// déjà vers la même personne.
    // [impl->req~reciproques-deduites~1]
    #[must_use]
    pub fn relations_montrees(&self, fiche: FicheId, recus: &LiensRecus) -> Vec<Relation> {
        // Deux sources écrivent parfois le même lien de deux façons.
        let mut relations: Vec<Relation> = Vec::new();
        for relation in self.relations(fiche) {
            if !relations.iter().any(|r| r.equivaut(&relation)) {
                relations.push(relation);
            }
        }
        if !self.fiches.contains_key(&fiche) {
            return relations;
        }
        for recu in recus.0.get(&fiche).into_iter().flatten() {
            let deja = relations.iter().any(|r| {
                r.fiche == recu.fiche
                    && self
                        .inverses
                        .meme_lien(&r.type_relation, &recu.type_relation)
            });
            if recu.fiche != fiche && !deja {
                relations.push(Relation {
                    type_relation: self.inverses.inverse_ou_naturel(&recu.type_relation),
                    fiche: recu.fiche,
                });
            }
        }
        relations
    }

    /// Relations que les sources d'une fiche écrivent par un simple nom,
    /// sans qu'une fiche le porte seule ; sans doublon entre sources, ni
    /// répétition d'une relation déjà reliée.
    // [impl->req~relations-sans-fiche~1]
    #[must_use]
    pub fn relations_sans_fiche(&self, fiche: FicheId) -> Vec<RelationSansFiche> {
        let Some(porteuse) = self.fiches.get(&fiche) else {
            return Vec::new();
        };
        let mut vues: Vec<RelationSansFiche> = self
            .relations(fiche)
            .into_iter()
            .filter_map(|r| {
                let nom = self.fiches.get(&r.fiche)?.textes(Champ::NomAffiche);
                Some(RelationSansFiche {
                    type_relation: Some(r.type_relation),
                    nom: nom.first()?.trim().to_owned(),
                })
            })
            .collect();
        let reliees = vues.len();
        for lien in porteuse.liens() {
            let cartes = lien.carte.as_deref().and_then(|c| lire(c).ok());
            for relation in cartes
                .iter()
                .flatten()
                .take(1)
                .flat_map(|carte| carte.relations_sans_fiche(&lien.memoire))
                .map(|(_, relation)| relation)
            {
                if !vues.contains(&relation) {
                    vues.push(relation);
                }
            }
        }
        vues.split_off(reliees)
    }

    /// Fiches liées à la fiche « moi », sous la catégorie de leur lien, dans
    /// l'ordre des catégories ; qui a deux liens de catégories différentes
    /// figure sous les deux.
    // [impl->req~section-proches~2]
    #[must_use]
    pub fn proches_par_categorie(&self) -> Vec<(Categorie, Vec<FicheId>)> {
        let Some(moi) = self.moi else {
            return Vec::new();
        };
        let mut par_categorie: BTreeMap<Categorie, Vec<FicheId>> = BTreeMap::new();
        for relation in self.relations_montrees(moi, &self.liens_recus()) {
            if self.fiches.contains_key(&relation.fiche) {
                let fiches = par_categorie
                    .entry(relation.type_relation.categorie())
                    .or_default();
                if !fiches.contains(&relation.fiche) {
                    fiches.push(relation.fiche);
                }
            }
        }
        par_categorie.into_iter().collect()
    }

    /// Fiches liées à la fiche « moi », dans l'ordre de ses relations,
    /// réciproques comprises, sans doublon.
    #[must_use]
    pub fn proches(&self) -> Vec<FicheId> {
        let Some(moi) = self.moi else {
            return Vec::new();
        };
        let mut proches = Vec::new();
        for relation in self.relations_montrees(moi, &self.liens_recus()) {
            if self.fiches.contains_key(&relation.fiche) && !proches.contains(&relation.fiche) {
                proches.push(relation.fiche);
            }
        }
        proches
    }

    /// Lie une fiche à une autre par un lien unique, enregistré sur
    /// `fiche` et lu dans l'autre sens sur `liee`. Un lien équivalent, d'où
    /// qu'il se lise, n'est pas dupliqué ; un lien différent s'y ajoute.
    ///
    /// # Errors
    ///
    /// [`ErreurRelation`] si une fiche est inconnue, ou pour un lien d'une
    /// fiche vers elle-même ; rien n'est alors modifié.
    // [impl->req~liens-types~1]
    // [impl->req~reciproques-automatiques~2]
    pub fn lier(
        &mut self,
        fiche: FicheId,
        type_relation: TypeRelation,
        liee: FicheId,
        date: Horodatage,
    ) -> Result<(), ErreurRelation> {
        self.verifier_lien(fiche, &type_relation, liee)?;
        let voulue = Relation {
            type_relation,
            fiche: liee,
        };
        let deja = self
            .relations_montrees(fiche, &self.liens_recus())
            .iter()
            .any(|r| r.equivaut(&voulue));
        if !deja {
            self.ajouter_relation(fiche, voulue.type_relation, liee, date);
        }
        Ok(())
    }

    /// Retire un lien, de quelque fiche qu'on le lise : toutes ses écritures
    /// équivalentes, des deux côtés.
    ///
    /// # Errors
    ///
    /// [`ErreurRelation::FicheInconnue`] si une fiche est inconnue.
    // [impl->req~reciproques-automatiques~2]
    pub fn delier(
        &mut self,
        fiche: FicheId,
        type_relation: &TypeRelation,
        liee: FicheId,
    ) -> Result<(), ErreurRelation> {
        for id in [fiche, liee] {
            if !self.fiches.contains_key(&id) {
                return Err(ErreurRelation::FicheInconnue(id));
            }
        }
        self.retirer_relations(fiche, |r| {
            r.fiche == liee && r.type_relation.equivaut(type_relation)
        });
        // Une source l'écrit parfois aussi, ou seulement, sur l'autre fiche :
        // resté là, le lien reparaîtrait. Un autre lien de la fiche peut encore le
        // justifier : il demeure alors.
        let inverses = self.inverses.clone();
        let restants: Vec<TypeRelation> = self
            .relations(fiche)
            .into_iter()
            .filter(|r| r.fiche == liee)
            .map(|r| r.type_relation)
            .collect();
        self.retirer_relations(liee, |r| {
            r.fiche == fiche
                && inverses.meme_lien(type_relation, &r.type_relation)
                && !restants
                    .iter()
                    .any(|reste| inverses.meme_lien(reste, &r.type_relation))
        });
        Ok(())
    }

    fn verifier_lien(
        &self,
        fiche: FicheId,
        type_relation: &TypeRelation,
        liee: FicheId,
    ) -> Result<(), ErreurRelation> {
        for id in [fiche, liee] {
            if !self.fiches.contains_key(&id) {
                return Err(ErreurRelation::FicheInconnue(id));
            }
        }
        if fiche == liee {
            return Err(ErreurRelation::LienSurSoi(fiche));
        }
        if type_relation.jeton().trim().is_empty() {
            return Err(ErreurRelation::LibelleVide);
        }
        Ok(())
    }

    fn ajouter_relation(
        &mut self,
        fiche: FicheId,
        type_relation: TypeRelation,
        liee: FicheId,
        date: Horodatage,
    ) {
        let Some(porteuse) = self.fiches.get_mut(&fiche) else {
            return;
        };
        let relation = Relation {
            type_relation,
            fiche: liee,
        };
        let mut valeurs = porteuse.valeurs(Champ::Relation).to_vec();
        let deja = valeurs
            .iter()
            .any(|v| Relation::depuis_texte(&v.texte).as_ref() == Some(&relation));
        if !deja {
            valeurs.push(Valeur::new(relation.texte(), Provenance::referentiel(date)));
            porteuse.definir_multivalue(Champ::Relation, valeurs);
        }
    }

    /// Retire des relations d'une fiche. Celles qu'une source n'écrit que par
    /// un nom où la fiche liée ne se reconnaît pas y redeviennent des
    /// relations sans fiche : la source garde la ligne qu'elle portait.
    fn retirer_relations(&mut self, fiche: FicheId, retirer: impl Fn(&Relation) -> bool) {
        self.oublier_reliures(fiche, &retirer);
        let Some(porteuse) = self.fiches.get_mut(&fiche) else {
            return;
        };
        let valeurs: Vec<Valeur> = porteuse
            .valeurs(Champ::Relation)
            .iter()
            .filter(|v| !Relation::depuis_texte(&v.texte).is_some_and(|r| retirer(&r)))
            .cloned()
            .collect();
        porteuse.definir_multivalue(Champ::Relation, valeurs);
    }

    /// Retire toute trace d'une fiche disparue : les liens qui la désignent,
    /// sa qualité de fiche « moi », ses canaux.
    pub(crate) fn oublier_fiche(&mut self, disparue: FicheId) {
        if self.moi == Some(disparue) {
            self.moi = None;
        }
        self.canaux.remove(&disparue);
        self.suivis.remove(&disparue);
        self.albums.remove(&disparue);
        self.cles.remove(&disparue);
        self.notes.remove(&disparue);
        let porteuses: Vec<FicheId> = self.fiches.keys().copied().collect();
        for fiche in porteuses {
            self.retirer_relations(fiche, |r| r.fiche == disparue);
        }
    }

    /// Reporte sur une fiche les liens, la qualité « moi » et les canaux
    /// d'une autre, réunie avec elle ; ses classements ne valent que si la
    /// fiche réunie n'en a pas.
    pub(crate) fn rediriger_fiche(&mut self, absorbee: FicheId, reunie: FicheId) {
        if self.moi == Some(absorbee) {
            self.moi = Some(reunie);
        }
        for recus in self.groupes_recus.values_mut() {
            *recus = std::mem::take(recus)
                .into_iter()
                .map(|(groupe, f)| (groupe, if f == absorbee { reunie } else { f }))
                .collect();
        }
        if let Some(suivi) = self.suivis.remove(&absorbee) {
            let reuni = self.suivi(reunie).reuni(suivi);
            self.suivis.insert(reunie, reuni);
        }
        self.reunir_cles(absorbee, reunie);
        if let Some(notes) = self.notes.remove(&absorbee) {
            self.reunir_notes(reunie, notes);
        }
        if let Some(album) = self.albums.remove(&absorbee) {
            self.albums.entry(reunie).or_default().reunir(album);
        }
        if let Some(propres) = self.canaux.remove(&absorbee) {
            let cible = self.canaux.entry(reunie).or_default();
            for canal in propres.declares {
                if !cible.declares.iter().any(|c| c.cle() == canal.cle()) {
                    cible.declares.push(canal);
                }
            }
            for (cle, note) in propres.notes {
                cible.notes.entry(cle).or_insert(note);
            }
            if cible.pro.is_empty() {
                cible.pro = propres.pro;
            }
            if cible.perso.is_empty() {
                cible.perso = propres.perso;
            }
        }
        for jetee in self.corbeille.values_mut() {
            let porteuses = jetee.entrantes.iter_mut().map(|(p, _)| p);
            for porteuse in porteuses.chain(jetee.reliures.iter_mut().map(|r| &mut r.porteuse)) {
                if *porteuse == absorbee {
                    *porteuse = reunie;
                }
            }
        }
        for porteuse in self.toutes_mut() {
            let id = porteuse.id();
            let mut vues = Vec::new();
            let valeurs: Vec<Valeur> = porteuse
                .valeurs(Champ::Relation)
                .iter()
                .filter_map(|v| {
                    let Some(mut relation) = Relation::depuis_texte(&v.texte) else {
                        return Some(v.clone());
                    };
                    if relation.fiche == absorbee {
                        relation.fiche = reunie;
                    }
                    if relation.fiche == id || vues.contains(&relation) {
                        return None;
                    }
                    vues.push(relation.clone());
                    let mut valeur = v.clone();
                    valeur.texte = relation.texte();
                    Some(valeur)
                })
                .collect();
            porteuse.definir_multivalue(Champ::Relation, valeurs);
        }
    }
}

#[cfg(test)]
mod tests;
