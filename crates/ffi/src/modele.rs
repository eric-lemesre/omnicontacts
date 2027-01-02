//! Types échangés avec Kotlin, et leur traduction depuis le cœur.
// [impl->req~vue-comparee~1]

use omnicontacts_carddav::Bilan;
use omnicontacts_core::decisions::{
    Action, Choix, Decision, IssueDoublon, IssueSuppression, Nature, Resolution, Statut,
};
use omnicontacts_core::noms::{
    CasseNom, OrdreNom, a_un_prenom, dans_l_ordre, dans_la_casse, parties_de_tri,
};
use omnicontacts_core::photos::Album;
use omnicontacts_core::rappels::{Portee, Rappel, Regle};
use omnicontacts_core::referentiel::Referentiel;
use omnicontacts_core::reglages::{
    Autorite, Conflits, Direction, Partage, Reglages, Source, Sources, Suppressions,
};
use omnicontacts_core::vcard::Version;
use std::collections::{BTreeSet, HashMap};

use omnicontacts_core::canaux::Contexte;
use omnicontacts_core::dates::{DateDeFiche, TypeDate};
use omnicontacts_core::envoi::{Changement, EcritureContact, Geste};
use omnicontacts_core::groupes::{Combinaison, Filtre};
use omnicontacts_core::import::{ContactLu, RelationLue, ValeurLue};
use omnicontacts_core::relations::{Categorie, LiensRecus, Relation, SOIGNANTS, TypeRelation};
use omnicontacts_core::stockage::{Modification, ValeurPassee};
use omnicontacts_core::{Champ, Fiche, Origine, Valeur, signes};

/// Contenu d'une copie de la base, montré avant de la restaurer.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ApercuBaseFfi {
    /// Nombre de fiches.
    pub fiches: u32,
    /// Noms des sources.
    pub sources: Vec<String>,
}

/// Nom de l'origine « référentiel », tel que l'affiche l'application.
const REFERENTIEL: &str = "OmniContacts";

/// Origine d'une valeur venue d'une source retirée depuis.
const SOURCE_RETIREE: &str = "source retirée";

/// Champ d'une fiche.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, uniffi::Enum)]
pub enum ChampFfi {
    /// Nom affiché.
    NomAffiche,
    /// Nom structuré : nom, prénom, autres prénoms, préfixe, suffixe.
    NomStructure,
    /// Organisation.
    Organisation,
    /// Fonction.
    Fonction,
    /// Note.
    Note,
    /// Date de naissance.
    Anniversaire,
    /// Téléphones.
    Telephone,
    /// E-mails.
    Email,
    /// Adresses postales.
    Adresse,
    /// Adresses web.
    Url,
    /// Relations : présentées à part ([`FicheFfi::relations`]), jamais
    /// éditées comme un champ.
    Relation,
    /// Groupes, par leur chemin : présentés à part ([`FicheFfi::groupes`]).
    Groupes,
    /// Dates autres que la naissance : présentées à part
    /// ([`FicheFfi::dates`]).
    Dates,
}

impl From<ChampFfi> for Champ {
    fn from(champ: ChampFfi) -> Self {
        match champ {
            ChampFfi::NomAffiche => Self::NomAffiche,
            ChampFfi::NomStructure => Self::NomStructure,
            ChampFfi::Organisation => Self::Organisation,
            ChampFfi::Fonction => Self::Fonction,
            ChampFfi::Note => Self::Note,
            ChampFfi::Anniversaire => Self::Anniversaire,
            ChampFfi::Telephone => Self::Telephone,
            ChampFfi::Email => Self::Email,
            ChampFfi::Adresse => Self::Adresse,
            ChampFfi::Url => Self::Url,
            ChampFfi::Relation => Self::Relation,
            ChampFfi::Groupes => Self::Groupes,
            ChampFfi::Dates => Self::Dates,
        }
    }
}

impl From<Champ> for ChampFfi {
    fn from(champ: Champ) -> Self {
        match champ {
            Champ::NomAffiche => Self::NomAffiche,
            Champ::NomStructure => Self::NomStructure,
            Champ::Organisation => Self::Organisation,
            Champ::Fonction => Self::Fonction,
            Champ::Note => Self::Note,
            Champ::Anniversaire => Self::Anniversaire,
            Champ::Telephone => Self::Telephone,
            Champ::Email => Self::Email,
            Champ::Adresse => Self::Adresse,
            Champ::Url => Self::Url,
            Champ::Relation => Self::Relation,
            Champ::Groupes => Self::Groupes,
            Champ::Dates => Self::Dates,
        }
    }
}

/// Carnet d'adresses trouvé sur un serveur.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct CarnetFfi {
    /// Nom du carnet sur le serveur.
    pub nom: String,
    /// Adresse de la collection.
    pub url: String,
}

/// Valeur d'un champ, avec sa provenance.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ValeurFfi {
    /// Valeur.
    pub texte: String,
    /// Types (`home`, `work`, `cell`…).
    pub types: Vec<String>,
    /// Nom de la source d'où vient la valeur, ou « OmniContacts ».
    pub origine: String,
    /// Date de sa dernière modification, en millisecondes depuis 1970.
    pub date_millis: i64,
    /// Noms de toutes les sources qui portent cette valeur ; vide hors d'une fiche.
    #[uniffi(default = [])]
    pub sources: Vec<String>,
}

/// Valeur retenue pour un partage.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ValeurRetenueFfi {
    /// Champ.
    pub champ: ChampFfi,
    /// Valeur, telle que la fiche la porte.
    pub texte: String,
}

/// Date retenue pour un partage.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct DateRetenueFfi {
    /// Code du type ([`DateFfi::code`]).
    pub code: String,
    /// Date ([`DateFfi::texte`]).
    pub texte: String,
}

/// Valeurs d'un champ.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ChampValeursFfi {
    /// Champ.
    pub champ: ChampFfi,
    /// Valeurs, dans leur ordre.
    pub valeurs: Vec<ValeurFfi>,
}

/// Fiche en entier.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct FicheFfi {
    /// Identifiant stable.
    pub id: String,
    /// Nom à afficher.
    pub nom: String,
    /// Champs renseignés.
    pub champs: Vec<ChampValeursFfi>,
    /// Noms des sources auxquelles la fiche est liée.
    pub sources: Vec<String>,
    /// Relations vers d'autres fiches, dans leur ordre.
    pub relations: Vec<RelationFfi>,
    /// Relations connues par un simple nom, sans fiche liée.
    pub relations_sans_fiche: Vec<RelationSansFicheFfi>,
    /// Vrai pour la fiche du propriétaire.
    pub est_moi: bool,
    /// Vrai si la fiche est favorite.
    pub favori: bool,
    /// Vrai si la fiche est rangée hors de la liste.
    pub archivee: bool,
    /// Vrai si la personne est décédée.
    pub decedee: bool,
    /// Exception aux rappels.
    pub rappel: RappelFfi,
    /// Jours voulus entre deux échanges, si la personne est suivie.
    #[uniffi(default = None)]
    pub rythme: Option<u32>,
    /// Jour du dernier échange noté, compté depuis le 1er janvier 1970.
    #[uniffi(default = None)]
    pub dernier_echange: Option<i64>,
    /// Photo retenue.
    #[uniffi(default = None)]
    pub photo: Option<String>,
    /// Groupes de la fiche, par leur chemin.
    pub groupes: Vec<String>,
    /// Dates de la fiche, naissance comprise.
    pub dates: Vec<DateFfi>,
    /// Canaux disponibles, dans leur ordre.
    pub canaux: Vec<CanalFfi>,
    /// Classement pro enregistré, par clés de canal ; vide, l'autre vaut.
    pub classement_pro: Vec<String>,
    /// Classement perso enregistré, par clés de canal ; vide, l'autre vaut.
    pub classement_perso: Vec<String>,
}

/// Canal disponible d'une fiche.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct CanalFfi {
    /// Clé du canal : type et identifiant normalisé.
    pub cle: String,
    /// Code du type (`appel`, `sms`, `email`, `signal`…).
    pub code: String,
    /// Libellé du type.
    pub libelle: String,
    /// Numéro, adresse ou pseudonyme.
    pub identifiant: String,
    /// Note libre.
    pub note: Option<String>,
    /// Vrai pour une messagerie déclarée.
    pub declare: bool,
    /// Vrai si c'est le canal préféré pour une communication pro.
    pub prefere_pro: bool,
    /// Vrai si c'est le canal préféré pour une communication perso.
    pub prefere_perso: bool,
}

/// Date d'une fiche.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct DateFfi {
    /// Code du type : `naissance`, `mariage`, `fete`, ou le libellé d'une
    /// date personnalisée.
    pub code: String,
    /// Libellé du type.
    pub libelle: String,
    /// Date : `AAAA-MM-JJ`, ou `--MM-JJ` sans année.
    pub texte: String,
    /// Année, si elle est connue.
    pub annee: Option<i32>,
    /// Mois, de 1 à 12.
    pub mois: u8,
    /// Jour, de 1 à 31.
    pub jour: u8,
    /// Signe astrologique d'une naissance.
    #[uniffi(default = None)]
    pub astrologique: Option<String>,
    /// Signe chinois d'une naissance dont l'année est connue.
    #[uniffi(default = None)]
    pub chinois: Option<String>,
    /// Formule du croisement de ces deux signes.
    #[uniffi(default = None)]
    pub croisement: Option<String>,
}

/// Rappel d'une fiche, au regard du réglage général.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum RappelFfi {
    /// Selon le réglage général.
    Suivre,
    /// Toujours.
    Toujours,
    /// Jamais.
    Jamais,
}

impl From<Rappel> for RappelFfi {
    fn from(rappel: Rappel) -> Self {
        match rappel {
            Rappel::Suivre => Self::Suivre,
            Rappel::Toujours => Self::Toujours,
            Rappel::Jamais => Self::Jamais,
        }
    }
}

impl From<RappelFfi> for Rappel {
    fn from(rappel: RappelFfi) -> Self {
        match rappel {
            RappelFfi::Suivre => Self::Suivre,
            RappelFfi::Toujours => Self::Toujours,
            RappelFfi::Jamais => Self::Jamais,
        }
    }
}

/// Personnes rappelées d'office.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum PorteeRappelsFfi {
    /// Tout le monde.
    Tous,
    /// Selon les favoris, les catégories et les groupes choisis.
    Choisis,
}

/// Réglage général des rappels.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct RegleRappelsFfi {
    /// Personnes rappelées d'office.
    pub portee: PorteeRappelsFfi,
    /// Vrai pour les favoris ; sans objet si la portée est tout le monde,
    /// comme les deux suivants.
    pub favoris: bool,
    /// Catégories de proches.
    pub categories: Vec<CategorieFfi>,
    /// Groupes, par leur chemin.
    pub groupes: Vec<String>,
    /// Vrai pour toutes les dates ; sinon les seuls anniversaires.
    pub toutes_dates: bool,
    /// Jours d'avance du rappel préalable ; 0 : aucun.
    pub avance: u32,
    /// Vrai pour rappeler chaque jour, du rappel préalable à la date.
    pub chaque_jour: bool,
}

impl From<RegleRappelsFfi> for Regle {
    fn from(regle: RegleRappelsFfi) -> Self {
        Self {
            portee: match regle.portee {
                PorteeRappelsFfi::Tous => Portee::Tous,
                PorteeRappelsFfi::Choisis => Portee::Choisis {
                    favoris: regle.favoris,
                    categories: regle.categories.into_iter().map(Into::into).collect(),
                    groupes: regle.groupes,
                },
            },
            toutes_dates: regle.toutes_dates,
            avance: regle.avance,
            chaque_jour: regle.chaque_jour,
        }
    }
}

/// Date à venir d'une fiche.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct DateAVenirFfi {
    /// Fiche concernée.
    pub fiche_id: String,
    /// Nom de la fiche.
    pub nom: String,
    /// Date.
    pub date: DateFfi,
    /// Jours d'ici la prochaine occurrence ; 0 : aujourd'hui.
    pub dans_jours: u32,
    /// Âge ou années atteintes à cette occurrence, si l'année est connue.
    pub annees: Option<u32>,
    /// Exception de la fiche aux rappels.
    pub rappel: RappelFfi,
}

/// Photo candidate d'une fiche, sans son image.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct PhotoFfi {
    /// Identifiant de la candidate.
    pub id: String,
    /// D'où elle vient.
    pub provenance: String,
    /// Date de son ajout, en millisecondes depuis le 1er janvier 1970.
    pub date: i64,
    /// Vrai si c'est la photo retenue.
    pub retenue: bool,
}

/// Ce qu'une recherche de photos demanderait.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct DemandesFfi {
    /// Nombre de demandes, au plus.
    pub nombre: u32,
    /// Hôtes à qui elles partiraient, sans doublon.
    pub hotes: Vec<String>,
}

/// Ce qu'un service a donné pour une fiche.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct RechercheFfi {
    /// Images reçues, dans leur format d'origine.
    pub images: Vec<Vec<u8>>,
    /// Vrai si le service a été interrogé : la fiche y a une adresse ou un profil.
    pub interroge: bool,
    /// Motif du dernier échec.
    pub echec: Option<String>,
    /// Vrai si le service n'accepte plus de demande pour le moment.
    pub limite: bool,
}

/// Clé publique `OpenPGP` d'un contact.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct CleFfi {
    /// Empreinte, en hexadécimal majuscule.
    pub empreinte: String,
    /// Noms et adresses que la clé porte.
    pub identites: Vec<String>,
    /// Date de création, en millisecondes depuis le 1er janvier 1970.
    pub creation: i64,
    /// Vrai si la clé annonce sa révocation.
    pub revoquee: bool,
    /// Fin de validité annoncée, en millisecondes.
    pub expiration: Option<i64>,
    /// Vrai si cette fin est passée.
    pub expiree: bool,
    /// D'où elle vient.
    pub provenance: String,
    /// Vrai si l'utilisateur l'a vérifiée.
    pub verifiee: bool,
    /// Clé en texte, à copier ou à partager.
    pub texte: String,
}

/// Ce que valent les clés d'une fiche, de la moins à la plus sûre.
#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, uniffi::Enum)]
pub enum EtatCleFfi {
    /// Toutes ont expiré.
    Expiree,
    /// L'une est valide, sans que l'utilisateur l'ait vérifiée.
    AVerifier,
    /// L'une est valide et vérifiée.
    Verifiee,
}

/// Personne nommée dans la photothèque Immich de l'utilisateur.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct PersonneFfi {
    /// Identifiant chez Immich.
    pub id: String,
    /// Nom donné par l'utilisateur.
    pub nom: String,
}

/// Ce qu'un annuaire de clés a donné pour une fiche.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct RechercheClesFfi {
    /// Clés trouvées, déjà connues comprises.
    pub trouvees: u32,
    /// Clés que la fiche n'avait pas.
    pub nouvelles: u32,
    /// Motif du dernier échec.
    pub echec: Option<String>,
}

/// Service de photos en ligne.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct FournisseurFfi {
    /// Code, à redonner pour l'interroger.
    pub code: String,
    /// Nom à afficher.
    pub nom: String,
}

/// Personne suivie, avec l'échéance du prochain échange.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct RelanceFfi {
    /// Fiche concernée.
    pub fiche_id: String,
    /// Nom de la fiche.
    pub nom: String,
    /// Jours voulus entre deux échanges.
    pub rythme: u32,
    /// Jour du dernier échange noté, compté depuis le 1er janvier 1970.
    pub dernier_echange: Option<i64>,
    /// Jours d'ici le prochain échange voulu ; négatif : en retard.
    pub dans_jours: i64,
}

/// Date traduite.
pub(crate) fn date(date: &DateDeFiche) -> DateFfi {
    let naissance = (date.type_date == TypeDate::Naissance).then_some(date.date);
    DateFfi {
        code: date.type_date.code().to_owned(),
        libelle: date.type_date.libelle().to_owned(),
        texte: date.date.texte(),
        annee: date.date.annee,
        mois: date.date.mois,
        jour: date.date.jour,
        astrologique: naissance.and_then(signes::astrologique).map(str::to_owned),
        chinois: naissance.and_then(signes::chinois).map(str::to_owned),
        croisement: naissance.and_then(signes::croisement).map(str::to_owned),
    }
}

/// Texte lisible d'une valeur du champ `Dates` : « Fête du prénom : --05-18 ».
fn date_lisible(texte: &str) -> String {
    DateDeFiche::depuis_texte(texte).map_or_else(
        || texte.to_owned(),
        |d| format!("{} : {}", d.type_date.libelle(), d.date.texte()),
    )
}

/// Filtre de la liste des fiches.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct FiltreFfi {
    /// Groupes retenus, par leur chemin ; aucun : pas de filtre de groupe.
    pub groupes: Vec<String>,
    /// Vrai pour les fiches de tous les groupes à la fois ; sinon de l'un
    /// d'eux.
    pub intersection: bool,
    /// Vrai si un sous-groupe compte pour son groupe.
    pub sous_groupes: bool,
    /// Texte cherché dans le nom.
    pub recherche: String,
    /// Code du canal dont les fiches doivent disposer, s'il y en a un.
    pub canal: Option<String>,
}

impl From<FiltreFfi> for Filtre {
    fn from(filtre: FiltreFfi) -> Self {
        Self {
            groupes: filtre.groupes,
            combinaison: if filtre.intersection {
                Combinaison::Intersection
            } else {
                Combinaison::Union
            },
            sous_groupes: filtre.sous_groupes,
            recherche: filtre.recherche,
            canal: filtre.canal,
        }
    }
}

/// Relation d'une fiche vers une autre.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct RelationFfi {
    /// Code du type : mot fixe d'un type prédéfini, ou libellé.
    pub code: String,
    /// Libellé du type.
    pub libelle: String,
    /// Identifiant de la fiche liée.
    pub fiche_id: String,
    /// Nom de la fiche liée.
    pub nom: String,
    /// Catégorie sous laquelle la montrer.
    pub categorie: CategorieFfi,
}

/// Relation vers une personne qui n'a pas de fiche.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct RelationSansFicheFfi {
    /// Code du type, si la source en donne un.
    pub code: Option<String>,
    /// Libellé du type ; « Relation » si la source n'en donne pas.
    pub libelle: String,
    /// Nom de la personne, tel que la source l'écrit.
    pub nom: String,
    /// Catégorie sous laquelle la montrer.
    pub categorie: CategorieFfi,
}

/// Type de relation proposé à l'utilisateur.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct TypeRelationFfi {
    /// Code du type : mot fixe d'un type prédéfini, ou libellé.
    pub code: String,
    /// Libellé du type.
    pub libelle: String,
    /// Libellé de son inverse, s'il en a un.
    pub inverse: Option<String>,
    /// Vrai pour un type prédéfini.
    pub predefini: bool,
    /// Catégorie sous laquelle il se choisit et se montre.
    pub categorie: CategorieFfi,
}

/// Catégorie d'un lien.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum CategorieFfi {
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

impl From<Categorie> for CategorieFfi {
    fn from(categorie: Categorie) -> Self {
        match categorie {
            Categorie::Famille => Self::Famille,
            Categorie::Amis => Self::Amis,
            Categorie::Sante => Self::Sante,
            Categorie::Travail => Self::Travail,
            Categorie::Autres => Self::Autres,
        }
    }
}

impl From<CategorieFfi> for Categorie {
    fn from(categorie: CategorieFfi) -> Self {
        match categorie {
            CategorieFfi::Famille => Self::Famille,
            CategorieFfi::Amis => Self::Amis,
            CategorieFfi::Sante => Self::Sante,
            CategorieFfi::Travail => Self::Travail,
            CategorieFfi::Autres => Self::Autres,
        }
    }
}

/// Proches d'une même catégorie.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ProchesFfi {
    /// Catégorie de leur lien avec la fiche « moi ».
    pub categorie: CategorieFfi,
    /// Leurs fiches.
    pub fiches: Vec<ResumeFicheFfi>,
}

/// Résumé d'une fiche, pour une liste.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ResumeFicheFfi {
    /// Identifiant stable.
    pub id: String,
    /// Nom à afficher.
    pub nom: String,
    /// Nom dans l'ordre du tri, sous l'initiale duquel la fiche se range.
    pub cle_tri: String,
    /// Premier téléphone.
    pub telephone: Option<String>,
    /// Premier e-mail.
    pub email: Option<String>,
}

/// Groupe trouvé dans un export de contacts.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct GroupeLuFfi {
    /// Chemin du groupe.
    pub chemin: String,
    /// Contacts reconnus dans le référentiel.
    pub contacts: u32,
    /// Contacts de l'export qui ne se reconnaissent pas.
    pub introuvables: u32,
}

/// Résultat de l'import d'un fichier, pour l'interface.
pub(crate) fn import_fichier(import: &omnicontacts_core::fichier::ImportFichier) -> ImportFfi {
    ImportFfi {
        creees: compte(import.creees),
        rattachees: compte(import.rattachees),
        decisions: compte(import.decisions),
        illisibles: compte(import.illisibles),
    }
}

/// Où lire les groupes d'un service. Son `Debug` ne montre aucun secret.
// [impl->req~groupes-suivis~1]
#[derive(Clone, PartialEq, Eq, uniffi::Enum)]
pub enum AccesGroupesFfi {
    /// Libellés d'un compte Google.
    Google {
        /// Client OAuth de l'utilisateur.
        client: ClientGoogleFfi,
        /// Jeton de renouvellement, d'une autorisation de lecture.
        renouvellement: String,
    },
    /// Catégories d'un carnet CardDAV, que l'on ne fait que lire.
    Carnet {
        /// Adresse du carnet.
        adresse: String,
        /// Identifiant de connexion.
        utilisateur: String,
        /// Mot de passe.
        mot_de_passe: String,
    },
}

impl std::fmt::Debug for AccesGroupesFfi {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str(match self {
            Self::Google { .. } => "Google(***)",
            Self::Carnet { .. } => "Carnet(***)",
        })
    }
}

/// Ce qu'a changé la relecture des groupes d'un service.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Record)]
pub struct BilanGroupesFfi {
    /// Contacts rangés dans un groupe.
    pub ajoutes: u32,
    /// Contacts sortis d'un groupe.
    pub retires: u32,
}

/// Accès demandé à Google (ADR-0029).
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum PorteeGoogleFfi {
    /// Synchroniser les contacts.
    Contacts,
    /// Lire les contacts et leurs libellés.
    Libelles,
}

/// Ce selon quoi une fiche se trie, outre son nom complet.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct RepereTriFfi {
    /// Fiche.
    pub fiche_id: String,
    /// Nom de famille, ou le nom affiché s'il ne se distingue pas.
    pub famille: String,
    /// Prénom, ou le nom affiché s'il ne se distingue pas.
    pub prenom: String,
    /// Société ; vide s'il n'y en a pas.
    pub societe: String,
    /// Chemins de ses groupes.
    pub groupes: Vec<String>,
    /// Catégories de ses liens avec la fiche « moi ».
    pub categories: Vec<CategorieFfi>,
}

/// Sens de synchronisation d'une source.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum DirectionFfi {
    /// Lue et écrite.
    Bidirectionnelle,
    /// Lue seulement.
    LectureSeule,
    /// Écrite seulement.
    EcritureSeule,
}

impl From<DirectionFfi> for Direction {
    fn from(valeur: DirectionFfi) -> Self {
        match valeur {
            DirectionFfi::Bidirectionnelle => Self::Bidirectionnelle,
            DirectionFfi::LectureSeule => Self::LectureSeule,
            DirectionFfi::EcritureSeule => Self::EcritureSeule,
        }
    }
}

impl From<Direction> for DirectionFfi {
    fn from(valeur: Direction) -> Self {
        match valeur {
            Direction::Bidirectionnelle => Self::Bidirectionnelle,
            Direction::LectureSeule => Self::LectureSeule,
            Direction::EcritureSeule => Self::EcritureSeule,
        }
    }
}

/// Traitement d'une suppression détectée sur une source.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum SuppressionsFfi {
    /// Créer une décision.
    Demander,
    /// Supprimer la fiche partout.
    Propager,
    /// Détacher la fiche de la source.
    Ignorer,
}

impl From<SuppressionsFfi> for Suppressions {
    fn from(valeur: SuppressionsFfi) -> Self {
        match valeur {
            SuppressionsFfi::Demander => Self::Demander,
            SuppressionsFfi::Propager => Self::Propager,
            SuppressionsFfi::Ignorer => Self::Ignorer,
        }
    }
}

impl From<Suppressions> for SuppressionsFfi {
    fn from(valeur: Suppressions) -> Self {
        match valeur {
            Suppressions::Demander => Self::Demander,
            Suppressions::Propager => Self::Propager,
            Suppressions::Ignorer => Self::Ignorer,
        }
    }
}

/// Traitement d'un conflit avec une source.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum ConflitsFfi {
    /// Créer une décision.
    Demander,
    /// Retenir la valeur de qui fait foi.
    AutoriteGagne,
}

impl From<ConflitsFfi> for Conflits {
    fn from(valeur: ConflitsFfi) -> Self {
        match valeur {
            ConflitsFfi::Demander => Self::Demander,
            ConflitsFfi::AutoriteGagne => Self::AutoriteGagne,
        }
    }
}

impl From<Conflits> for ConflitsFfi {
    fn from(valeur: Conflits) -> Self {
        match valeur {
            Conflits::Demander => Self::Demander,
            Conflits::AutoriteGagne => Self::AutoriteGagne,
        }
    }
}

/// Réglages d'une source.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Record)]
pub struct ReglagesFfi {
    /// Sens de synchronisation.
    pub direction: DirectionFfi,
    /// Vrai si la source est la référence générale.
    pub fait_foi: bool,
    /// Traitement des suppressions.
    pub suppressions: SuppressionsFfi,
    /// Traitement des conflits.
    pub conflits: ConflitsFfi,
}

impl From<ReglagesFfi> for Reglages {
    fn from(reglages: ReglagesFfi) -> Self {
        Self {
            direction: reglages.direction.into(),
            autorite: if reglages.fait_foi {
                Autorite::CetteSource
            } else {
                Autorite::Referentiel
            },
            suppressions: reglages.suppressions.into(),
            conflits: reglages.conflits.into(),
        }
    }
}

impl From<Reglages> for ReglagesFfi {
    fn from(reglages: Reglages) -> Self {
        Self {
            direction: reglages.direction.into(),
            fait_foi: reglages.autorite == Autorite::CetteSource,
            suppressions: reglages.suppressions.into(),
            conflits: reglages.conflits.into(),
        }
    }
}

/// Source configurée.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct SourceFfi {
    /// Identifiant.
    pub id: String,
    /// Nom donné par l'utilisateur.
    pub nom: String,
    /// Vrai si la source sert du vCard 4.0.
    pub vcard4: bool,
    /// Réglages.
    pub reglages: ReglagesFfi,
    /// Champs pour lesquels la source est désignée comme faisant foi.
    pub champs_autorite: Vec<ChampFfi>,
    /// Partage des fiches qui n'ont pas le leur.
    pub partage: PartageFfi,
}

/// Compte où copier plusieurs fiches, et ce que la copie y ferait.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct DestinationFfi {
    /// Source.
    pub source_id: String,
    /// Son nom.
    pub nom: String,
    /// Fiches qui n'y sont pas.
    pub a_ajouter: u32,
    /// Fiches qui y sont déjà.
    pub presentes: u32,
}

/// Ce qu'une source reçoit d'une fiche (ADR-0027).
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Enum)]
pub enum PartageFfi {
    /// Toute la fiche, photo comprise.
    Tout,
    /// Ces seuls champs ; aucun : rien n'y est écrit.
    Champs {
        /// Champs partagés.
        champs: Vec<ChampFfi>,
    },
}

impl From<PartageFfi> for Partage {
    fn from(partage: PartageFfi) -> Self {
        match partage {
            PartageFfi::Tout => Self::Tout,
            PartageFfi::Champs { champs } => {
                Self::Champs(champs.into_iter().map(Champ::from).collect())
            }
        }
    }
}

impl From<&Partage> for PartageFfi {
    fn from(partage: &Partage) -> Self {
        match partage {
            Partage::Tout => Self::Tout,
            Partage::Champs(champs) => Self::Champs {
                champs: champs.iter().map(|c| (*c).into()).collect(),
            },
        }
    }
}

/// Place d'une fiche dans une source.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct PlaceFfi {
    /// Source.
    pub source: SourceFfi,
    /// Vrai si la fiche y a une copie, ou doit y être créée.
    pub liee: bool,
    /// Vrai si la source est écrite.
    pub ecrite: bool,
    /// Partage propre à la fiche ; nul : celui de la source.
    pub partage: Option<PartageFfi>,
}

/// Changement d'une valeur d'un contact du compte.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ChangementFfi {
    /// Valeur lue, à remplacer ou à retirer ; nulle pour un ajout.
    pub avant: Option<ValeurLueFfi>,
    /// Valeur voulue ; nulle pour un retrait.
    pub apres: Option<ValeurLueFfi>,
}

/// Geste à faire sur un contact du compte.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum GesteFfi {
    /// Créer le contact.
    Creer,
    /// Changer ces seules valeurs.
    Modifier,
    /// Supprimer le contact.
    Supprimer,
}

/// Écriture d'un contact du compte. Une valeur du champ `DATES` porte la
/// date en texte, et pour seul type son code ou son libellé.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct EcritureContactFfi {
    /// Identifiant du contact dans la source.
    pub uid: String,
    /// Geste à faire.
    pub geste: GesteFfi,
    /// Valeurs à changer ; toutes des ajouts pour une création.
    pub changements: Vec<ChangementFfi>,
}

/// Ce que ferait l'écriture d'un compte.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ApercuEnvoiFfi {
    /// Contacts à créer.
    pub crees: u32,
    /// Contacts à supprimer.
    pub supprimes: u32,
    /// Contacts à modifier.
    pub modifies: Vec<ResumeFicheFfi>,
    /// Nombre de contacts touchés, par champ.
    pub champs: HashMap<ChampFfi, u32>,
}

/// Valeur écrite ; une date se défait de son code.
fn valeur_ecrite(valeur: &ValeurLue) -> ValeurLueFfi {
    let (texte, types) = match (valeur.champ, valeur.texte.rsplit_once(';')) {
        (Champ::Dates, Some((_, date))) => {
            let libelle = DateDeFiche::depuis_texte(&valeur.texte).map(|d| match d.type_date {
                TypeDate::Fete => d.type_date.libelle().to_owned(),
                autre => autre.code().to_owned(),
            });
            (date.to_owned(), libelle.into_iter().collect())
        }
        _ => (valeur.texte.clone(), valeur.types.clone()),
    };
    ValeurLueFfi {
        champ: valeur.champ.into(),
        texte,
        types,
    }
}

pub(crate) fn ecriture_contact(ecriture: &EcritureContact) -> EcritureContactFfi {
    let ajout = |v: &ValeurLue| ChangementFfi {
        avant: None,
        apres: Some(valeur_ecrite(v)),
    };
    let (geste, changements) = match &ecriture.geste {
        Geste::Creer(valeurs) => (GesteFfi::Creer, valeurs.iter().map(ajout).collect()),
        Geste::Supprimer => (GesteFfi::Supprimer, Vec::new()),
        Geste::Modifier(changements) => (
            GesteFfi::Modifier,
            changements
                .iter()
                .map(|c| match c {
                    Changement::Ajouter(v) => ajout(v),
                    Changement::Remplacer { avant, apres } => ChangementFfi {
                        avant: Some(valeur_ecrite(avant)),
                        apres: Some(valeur_ecrite(apres)),
                    },
                    Changement::Retirer(v) => ChangementFfi {
                        avant: Some(valeur_ecrite(v)),
                        apres: None,
                    },
                })
                .collect(),
        ),
    };
    EcritureContactFfi {
        uid: ecriture.uid.clone(),
        geste,
        changements,
    }
}

/// Sort d'un contact venu de la seule source que l'on retire.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Enum)]
pub enum SortFfi {
    /// Garder la fiche, sans copie sur un serveur.
    Garder,
    /// Retirer la fiche, sans toucher au serveur.
    Retirer,
    /// Créer la fiche dans une autre source.
    Affecter {
        /// Identifiant de la source d'arrivée.
        source: String,
    },
}

/// Ce qu'emporterait le retrait d'une source.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ApercuRetraitFfi {
    /// Contacts venus de cette seule source, triés par nom.
    pub contacts: Vec<ResumeFicheFfi>,
    /// Nombre de contacts présents aussi dans une autre source.
    pub partages: u32,
    /// Nombre de décisions en attente ou reportées que le retrait clôt.
    pub decisions: u32,
    /// Sources auxquelles ces contacts peuvent être affectés.
    pub arrivees: Vec<SourceFfi>,
}

/// Ce sur quoi porte une décision.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Enum)]
pub enum NatureFfi {
    /// Un champ a changé différemment des deux côtés.
    Divergence {
        /// Champ concerné.
        champ: ChampFfi,
    },
    /// La fiche a disparu de la source.
    Suppression,
    /// La fiche ressemble à une autre, sans certitude.
    DoublonProbable {
        /// Identifiant de l'autre fiche.
        autre_fiche: String,
        /// Nom de l'autre fiche.
        autre_nom: String,
    },
    /// Nouvelle photo proposée.
    NouvellePhoto,
}

/// Statut d'une décision.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum StatutFfi {
    /// À trancher.
    EnAttente,
    /// Remise à plus tard.
    Reportee,
    /// Tranchée.
    Resolue,
}

/// Choix offert pour une décision.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum ChoixFfi {
    /// Garder la valeur du référentiel.
    GarderReferentiel,
    /// Garder la valeur de la source.
    GarderSource,
    /// Garder les deux.
    GarderLesDeux,
    /// Saisir une valeur.
    Saisir,
    /// Propager la suppression.
    Propager,
    /// Restaurer la fiche sur la source.
    Restaurer,
    /// Détacher la fiche de la source.
    Detacher,
    /// Réunir les deux fiches.
    Fusionner,
    /// Garder deux fiches.
    Distinguer,
    /// Remettre à plus tard.
    Reporter,
}

/// Décision, avec tout ce que la vue comparée affiche.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct DecisionFfi {
    /// Identifiant.
    pub id: String,
    /// Nature.
    pub nature: NatureFfi,
    /// Fiche concernée.
    pub fiche_id: String,
    /// Nom de la fiche.
    pub fiche_nom: String,
    /// Nom de la source concernée.
    pub source_nom: String,
    /// Date de création, en millisecondes depuis 1970.
    pub creee_le_millis: i64,
    /// Statut.
    pub statut: StatutFfi,
    /// Choix offerts.
    pub choix: Vec<ChoixFfi>,
    /// Valeurs du référentiel, avec leur origine et leur date.
    pub referentiel: Vec<ValeurFfi>,
    /// Valeurs de la source, avec la source et la date de réception.
    pub source: Vec<ValeurFfi>,
    /// Valeurs du dernier état synchronisé.
    pub base: Vec<String>,
}

/// Résolution choisie.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Enum)]
pub enum ResolutionFfi {
    /// Garder la valeur du référentiel.
    GarderReferentiel,
    /// Garder la valeur de la source.
    GarderSource,
    /// Garder les deux.
    GarderLesDeux,
    /// Retenir des valeurs saisies.
    Saisir {
        /// Valeurs saisies.
        valeurs: Vec<String>,
    },
    /// Propager la suppression partout.
    Propager,
    /// Restaurer la fiche sur la source.
    Restaurer,
    /// Détacher la fiche de la source.
    Detacher,
    /// Réunir les deux fiches.
    Fusionner,
    /// Garder deux fiches.
    Distinguer,
}

impl From<ResolutionFfi> for Resolution {
    fn from(resolution: ResolutionFfi) -> Self {
        match resolution {
            ResolutionFfi::GarderReferentiel => Self::Divergence(Action::GarderReferentiel),
            ResolutionFfi::GarderSource => Self::Divergence(Action::GarderSource),
            ResolutionFfi::GarderLesDeux => Self::Divergence(Action::GarderLesDeux),
            ResolutionFfi::Saisir { valeurs } => Self::Divergence(Action::Saisir(valeurs)),
            ResolutionFfi::Propager => Self::Suppression(IssueSuppression::Propager),
            ResolutionFfi::Restaurer => Self::Suppression(IssueSuppression::Restaurer),
            ResolutionFfi::Detacher => Self::Suppression(IssueSuppression::Detacher),
            ResolutionFfi::Fusionner => Self::Doublon(IssueDoublon::Fusionner),
            ResolutionFfi::Distinguer => Self::Doublon(IssueDoublon::Distinguer),
        }
    }
}

/// Bilan d'une synchronisation.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct BilanFfi {
    /// Cartes écrites sur le serveur.
    pub ecrites: u32,
    /// Cartes supprimées du serveur.
    pub supprimees: u32,
    /// Écritures refusées, qui repartiront au tour suivant.
    pub refusees: u32,
    /// Décisions créées ou mises à jour.
    pub decisions: u32,
    /// Cartes illisibles laissées en l'état.
    pub illisibles: u32,
}

pub(crate) fn compte(n: usize) -> u32 {
    u32::try_from(n).unwrap_or(u32::MAX)
}

pub(crate) fn bilan(bilan: &Bilan) -> BilanFfi {
    BilanFfi {
        ecrites: compte(bilan.ecrites),
        supprimees: compte(bilan.supprimees),
        refusees: compte(bilan.refus.len()),
        decisions: compte(bilan.rapport.decisions.len()),
        illisibles: compte(bilan.rapport.illisibles.len()),
    }
}

/// Ordre d'un nom de personne.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum OrdreNomFfi {
    /// Prénom, puis nom de famille.
    PrenomNom,
    /// Nom de famille, puis prénom.
    NomPrenom,
}

impl From<OrdreNomFfi> for OrdreNom {
    fn from(ordre: OrdreNomFfi) -> Self {
        match ordre {
            OrdreNomFfi::PrenomNom => Self::PrenomNom,
            OrdreNomFfi::NomPrenom => Self::NomPrenom,
        }
    }
}

/// Casse des noms à l'écran.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum CasseNomFfi {
    /// Comme la fiche le porte.
    Saisie,
    /// Une majuscule à chaque mot, particules à part.
    NomPropre,
    /// Tout en majuscules.
    Majuscules,
    /// Tout en minuscules.
    Minuscules,
}

impl From<CasseNomFfi> for CasseNom {
    fn from(casse: CasseNomFfi) -> Self {
        match casse {
            CasseNomFfi::Saisie => Self::Saisie,
            CasseNomFfi::NomPropre => Self::NomPropre,
            CasseNomFfi::Majuscules => Self::Majuscules,
            CasseNomFfi::Minuscules => Self::Minuscules,
        }
    }
}

/// Présentation d'un nom ; par défaut, tel que la fiche le porte.
#[derive(Debug, Clone, Copy, Default)]
pub(crate) struct Presentation {
    pub(crate) ordre: Option<OrdreNom>,
    pub(crate) casse: CasseNom,
}

/// Noms à l'écran, et noms selon lesquels trier : réglés séparément.
#[derive(Debug, Clone, Copy, Default)]
pub(crate) struct ReglageNoms {
    pub(crate) affichage: Presentation,
    pub(crate) tri: Presentation,
}

/// Nom à afficher : nom affiché, sinon prénom et nom, sinon organisation,
/// sinon premier e-mail ou téléphone.
pub(crate) fn nom(fiche: &Fiche, presentation: Presentation) -> String {
    let premier = |champ: Champ| fiche.valeurs(champ).first().map(|v| v.texte.clone());
    presentation
        .ordre
        .and_then(|ordre| dans_l_ordre(fiche, ordre))
        .or_else(|| premier(Champ::NomAffiche))
        .or_else(|| {
            premier(Champ::NomStructure).map(|n| {
                let parties: Vec<&str> = n.split(';').collect();
                [parties.get(1), parties.first()]
                    .into_iter()
                    .flatten()
                    .filter(|p| !p.trim().is_empty())
                    .copied()
                    .collect::<Vec<_>>()
                    .join(" ")
            })
        })
        .filter(|n| !n.trim().is_empty())
        .map(|n| dans_la_casse(&n, presentation.casse, a_un_prenom(fiche)))
        .or_else(|| {
            premier(Champ::Organisation).map(|o| o.split(';').next().unwrap_or_default().to_owned())
        })
        .or_else(|| premier(Champ::Email))
        .or_else(|| premier(Champ::Telephone))
        .unwrap_or_else(|| "(sans nom)".to_owned())
}

fn valeur(valeur: &Valeur, sources: &Sources) -> ValeurFfi {
    let origine = match valeur.provenance.origine {
        Origine::Referentiel => REFERENTIEL.to_owned(),
        Origine::Source(id) => sources
            .source(id)
            .map_or_else(|| SOURCE_RETIREE.to_owned(), |s| s.nom.clone()),
    };
    ValeurFfi {
        texte: valeur.texte.clone(),
        types: valeur.types.clone(),
        origine,
        date_millis: valeur.provenance.date.millis(),
        sources: Vec::new(),
    }
}

pub(crate) fn repere_tri(
    fiche: &Fiche,
    noms: ReglageNoms,
    categories: Vec<CategorieFfi>,
) -> RepereTriFfi {
    let (famille, prenom) = parties_de_tri(fiche).unwrap_or_else(|| {
        let lu = nom(fiche, noms.tri);
        (lu.clone(), lu)
    });
    let societe = fiche.valeurs(Champ::Organisation).first();
    RepereTriFfi {
        fiche_id: fiche.id().to_string(),
        famille,
        prenom,
        societe: societe
            .and_then(|v| v.texte.split(';').next())
            .map(|s| s.trim().to_owned())
            .unwrap_or_default(),
        groupes: fiche.textes(Champ::Groupes),
        categories,
    }
}

pub(crate) fn resume(fiche: &Fiche, noms: ReglageNoms) -> ResumeFicheFfi {
    let premier = |champ: Champ| fiche.valeurs(champ).first().map(|v| v.texte.clone());
    ResumeFicheFfi {
        id: fiche.id().to_string(),
        nom: nom(fiche, noms.affichage),
        cle_tri: nom(fiche, noms.tri),
        telephone: premier(Champ::Telephone),
        email: premier(Champ::Email),
    }
}

pub(crate) fn fiche(
    fiche: &Fiche,
    referentiel: &Referentiel,
    recus: &LiensRecus,
    affichage: Presentation,
) -> FicheFfi {
    let sources = referentiel.sources();
    let canaux_propres = referentiel.canaux_de(fiche.id());
    let suivi = referentiel.suivi(fiche.id());
    FicheFfi {
        id: fiche.id().to_string(),
        nom: nom(fiche, affichage),
        champs: fiche
            .champs()
            .filter(|(champ, _)| !matches!(champ, Champ::Relation | Champ::Groupes | Champ::Dates))
            .map(|(champ, valeurs)| ChampValeursFfi {
                champ: champ.into(),
                valeurs: valeurs
                    .iter()
                    .map(|v| ValeurFfi {
                        sources: fiche
                            .porteuses(champ, v)
                            .filter_map(|id| sources.source(id))
                            .map(|s| s.nom.clone())
                            .collect(),
                        ..valeur(v, sources)
                    })
                    .collect(),
            })
            .collect(),
        sources: fiche
            .liens()
            .filter_map(|l| sources.source(l.source))
            .map(|s| s.nom.clone())
            .collect(),
        relations: referentiel
            .relations_montrees(fiche.id(), recus)
            .iter()
            .map(|r| relation(r, referentiel, affichage))
            .collect(),
        // [impl->req~relations-sans-fiche~1]
        relations_sans_fiche: referentiel
            .relations_sans_fiche(fiche.id())
            .into_iter()
            .map(|r| RelationSansFicheFfi {
                code: r.type_relation.as_ref().map(|t| t.jeton().to_owned()),
                categorie: r
                    .type_relation
                    .as_ref()
                    .map_or(Categorie::Autres, TypeRelation::categorie)
                    .into(),
                libelle: r
                    .type_relation
                    .map_or_else(|| "Relation".to_owned(), |t| libelle_relation(&t)),
                nom: r.nom,
            })
            .collect(),
        est_moi: referentiel.moi() == Some(fiche.id()),
        favori: suivi.favori,
        archivee: suivi.archivee,
        decedee: suivi.decedee,
        rappel: suivi.rappel.into(),
        rythme: suivi.cadence.rythme,
        dernier_echange: suivi.cadence.dernier,
        photo: referentiel
            .album(fiche.id())
            .and_then(Album::retenue)
            .map(|p| p.id.to_string()),
        groupes: fiche.textes(Champ::Groupes),
        dates: referentiel.dates(fiche.id()).iter().map(date).collect(),
        canaux: canaux(fiche, referentiel),
        // Tels qu'enregistrés : un classement emprunté à l'autre contexte se
        // figerait à la première modification.
        classement_pro: canaux_propres.map_or_else(Vec::new, |c| c.pro.clone()),
        classement_perso: canaux_propres.map_or_else(Vec::new, |c| c.perso.clone()),
    }
}

/// Canaux disponibles d'une fiche, préférés pro et perso marqués.
// [impl->req~actions-triees-par-preference~2]
fn canaux(fiche: &Fiche, referentiel: &Referentiel) -> Vec<CanalFfi> {
    let prefere = |contexte| {
        referentiel
            .canal_prefere(fiche.id(), contexte)
            .map(|c| c.cle())
    };
    let (pro, perso) = (prefere(Contexte::Pro), prefere(Contexte::Perso));
    referentiel
        .canaux(fiche.id())
        .into_iter()
        .map(|d| {
            let cle = d.canal.cle();
            CanalFfi {
                prefere_pro: pro.as_ref() == Some(&cle),
                prefere_perso: perso.as_ref() == Some(&cle),
                cle,
                code: d.canal.type_canal.code().to_owned(),
                libelle: d.canal.type_canal.libelle().to_owned(),
                identifiant: d.canal.identifiant,
                note: d.note,
                declare: d.declare,
            }
        })
        .collect()
}

/// Libellé à afficher d'un type de relation.
///
/// Google et Apple nomment certains types par un code (`DOMESTIC_PARTNER`) :
/// il se traduit ici seulement, pour que la source garde le sien.
fn libelle_relation(type_relation: &TypeRelation) -> String {
    let libelle = type_relation.libelle();
    match libelle.to_lowercase().replace(['_', ' ', '-'], "").as_str() {
        "domesticpartner" => "Partenaire",
        "relative" => "Famille",
        "manager" => "Responsable",
        "assistant" => "Assistant",
        "referredby" => "Recommandé par",
        _ => libelle,
    }
    .to_owned()
}

/// Relation traduite, avec le nom de la fiche liée.
// [impl->req~synchronisation-relations~1]
pub(crate) fn relation(
    relation: &Relation,
    referentiel: &Referentiel,
    affichage: Presentation,
) -> RelationFfi {
    RelationFfi {
        code: relation.type_relation.jeton().to_owned(),
        libelle: libelle_relation(&relation.type_relation),
        fiche_id: relation.fiche.to_string(),
        nom: referentiel
            .fiche(relation.fiche)
            .map_or_else(|| "(fiche disparue)".to_owned(), |f| nom(f, affichage)),
        categorie: relation.type_relation.categorie().into(),
    }
}

/// Texte lisible d'une valeur de relation : « Parent : Basile ».
fn relation_lisible(texte: &str, referentiel: &Referentiel, affichage: Presentation) -> String {
    Relation::depuis_texte(texte).map_or_else(
        || texte.to_owned(),
        |r| {
            let lue = relation(&r, referentiel, affichage);
            format!("{} : {}", lue.libelle, lue.nom)
        },
    )
}

/// Types de relation à proposer : les prédéfinis, les usuels, puis les
/// personnalisés déjà employés ou dotés d'un inverse, par ordre alphabétique ;
/// deux écritures du même libellé ne se proposent qu'une fois.
pub(crate) fn types_relation(referentiel: &Referentiel) -> Vec<TypeRelationFfi> {
    let inverses = referentiel.inverses();
    let mut personnalises: BTreeSet<String> = inverses
        .couples()
        .flat_map(|(a, b)| [a.to_owned(), b.to_owned()])
        .collect();
    for fiche in referentiel.fiches() {
        for r in referentiel.relations(fiche.id()) {
            if let TypeRelation::Personnalise(libelle) = r.type_relation {
                personnalises.insert(libelle);
            }
        }
    }
    let predefinis = TypeRelation::PREDEFINIS.into_iter();
    let autres = TypeRelation::USUELS
        .into_iter()
        .chain(SOIGNANTS)
        .chain(personnalises.iter().map(String::as_str))
        .map(TypeRelation::depuis_texte)
        .filter(|t| matches!(t, TypeRelation::Personnalise(_)));
    let mut libelles = BTreeSet::new();
    predefinis
        .chain(autres)
        .filter(|t| libelles.insert(libelle_relation(t).to_lowercase()))
        .map(|t| TypeRelationFfi {
            code: t.jeton().to_owned(),
            libelle: libelle_relation(&t),
            inverse: inverses.inverse(&t).map(|i| libelle_relation(&i)),
            predefini: !matches!(t, TypeRelation::Personnalise(_)),
            categorie: t.categorie().into(),
        })
        .collect()
}

pub(crate) fn source(sources: &Sources, source: &Source) -> SourceFfi {
    SourceFfi {
        id: source.id.to_string(),
        nom: source.nom.clone(),
        vcard4: source.version == Version::V4,
        reglages: source.reglages.into(),
        champs_autorite: sources
            .designations()
            .filter(|(_, id)| *id == source.id)
            .map(|(champ, _)| champ.into())
            .collect(),
        partage: (&source.partage).into(),
    }
}

fn choix(choix: Choix) -> ChoixFfi {
    match choix {
        Choix::GarderReferentiel => ChoixFfi::GarderReferentiel,
        Choix::GarderSource => ChoixFfi::GarderSource,
        Choix::GarderLesDeux => ChoixFfi::GarderLesDeux,
        Choix::Saisir => ChoixFfi::Saisir,
        Choix::Propager => ChoixFfi::Propager,
        Choix::Restaurer => ChoixFfi::Restaurer,
        Choix::Detacher => ChoixFfi::Detacher,
        Choix::Fusionner => ChoixFfi::Fusionner,
        Choix::Distinguer => ChoixFfi::Distinguer,
        Choix::Reporter => ChoixFfi::Reporter,
    }
}

/// Décision traduite : pour une divergence, les valeurs du référentiel
/// viennent de la fiche, avec leur provenance ; celles de la source portent
/// le nom de la source et la date de la décision, qui est celle de leur
/// réception.
pub(crate) fn decision(
    decision: &Decision,
    referentiel: &Referentiel,
    affichage: Presentation,
) -> DecisionFfi {
    let sources = referentiel.sources();
    let source_nom = sources
        .source(decision.source)
        .map_or_else(|| decision.source.to_string(), |s| s.nom.clone());
    let fiche = referentiel.fiche(decision.fiche);
    let champ_divergent = match decision.nature {
        Nature::Divergence { champ } => Some(champ),
        _ => None,
    };
    let relations = champ_divergent == Some(Champ::Relation);
    let lisible = |texte: &str| match champ_divergent {
        Some(Champ::Relation) => relation_lisible(texte, referentiel, affichage),
        Some(Champ::Dates) => date_lisible(texte),
        _ => texte.to_owned(),
    };
    let recu = |textes: &[String], origine: &str| -> Vec<ValeurFfi> {
        textes
            .iter()
            .map(|t| ValeurFfi {
                texte: lisible(t),
                types: Vec::new(),
                origine: origine.to_owned(),
                date_millis: decision.creee_le.millis(),
                sources: Vec::new(),
            })
            .collect()
    };
    let nature = match decision.nature {
        Nature::Divergence { champ } => NatureFfi::Divergence {
            champ: champ.into(),
        },
        Nature::Suppression => NatureFfi::Suppression,
        Nature::DoublonProbable { autre } => NatureFfi::DoublonProbable {
            autre_fiche: autre.to_string(),
            autre_nom: referentiel
                .fiche(autre)
                .map(|f| nom(f, affichage))
                .unwrap_or_default(),
        },
        Nature::NouvellePhoto => NatureFfi::NouvellePhoto,
    };
    let referentiel_valeurs = match (decision.nature, fiche) {
        (Nature::Divergence { champ }, Some(fiche)) => fiche
            .valeurs(champ)
            .iter()
            .map(|v| ValeurFfi {
                texte: lisible(&v.texte),
                ..valeur(v, sources)
            })
            .collect(),
        _ => recu(&decision.versions.referentiel, REFERENTIEL),
    };
    DecisionFfi {
        id: decision.id.to_string(),
        nature,
        fiche_id: decision.fiche.to_string(),
        fiche_nom: fiche.map(|f| nom(f, affichage)).unwrap_or_default(),
        source_nom: source_nom.clone(),
        creee_le_millis: decision.creee_le.millis(),
        statut: match decision.statut {
            Statut::EnAttente => StatutFfi::EnAttente,
            Statut::Reportee => StatutFfi::Reportee,
            Statut::Resolue => StatutFfi::Resolue,
        },
        // Une relation se choisit, elle ne se saisit pas : sa valeur désigne
        // une fiche par son identifiant.
        choix: decision
            .choix()
            .into_iter()
            .filter(|c| !(relations && *c == Choix::Saisir))
            .map(choix)
            .collect(),
        referentiel: referentiel_valeurs,
        source: recu(&decision.versions.source, &source_nom),
        base: decision.versions.base.iter().map(|t| lisible(t)).collect(),
    }
}

/// Valeur d'un contact lu hors du cœur (stockage local).
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ValeurLueFfi {
    /// Champ ; ni relation, ni groupe, ni date.
    pub champ: ChampFfi,
    /// Texte ; composantes séparées par `;` pour le nom et l'adresse.
    pub texte: String,
    /// Types (`home`, `work`, `cell`…).
    pub types: Vec<String>,
}

/// Date d'un contact lu hors du cœur.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct DateLueFfi {
    /// Code du type (`naissance`, `mariage`, `fete`) ou libellé.
    pub code: String,
    /// Date (`AAAA-MM-JJ`, `--MM-JJ`…).
    pub texte: String,
}

/// Contact lu hors du cœur, à importer.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ContactLuFfi {
    /// Identifiant du contact dans sa source, stable d'un import à l'autre.
    pub uid: String,
    /// Valeurs du contact.
    pub valeurs: Vec<ValeurLueFfi>,
    /// Dates du contact.
    pub dates: Vec<DateLueFfi>,
    /// Relations du contact.
    #[uniffi(default = [])]
    pub relations: Vec<RelationLueFfi>,
}

/// Relation lue hors du cœur, connue par le nom de la personne liée.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct RelationLueFfi {
    /// Libellé, en clair ou prédéfini d'Apple ; vide s'il est inconnu.
    pub libelle: String,
    /// Nom de la personne liée.
    pub nom: String,
}

/// Fiche dans la corbeille.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct FicheSupprimeeFfi {
    /// Identifiant de la fiche, inchangé si elle revient.
    pub id: String,
    /// Nom, selon l'ordre réglé.
    pub nom: String,
    /// Date de suppression, en millisecondes.
    pub supprimee_le: i64,
    /// Date d'effacement définitif, en millisecondes.
    pub expire_le: i64,
}

/// Note datée d'une fiche.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct NoteDateeFfi {
    /// Jour, compté depuis le 1er janvier 1970.
    pub jour: i64,
    /// Texte.
    pub texte: String,
}

/// Changement d'un champ, avec ses valeurs d'avant et d'après.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ChampModifieFfi {
    /// Champ changé.
    pub champ: ChampFfi,
    /// Valeurs d'avant ; vide, le champ l'était.
    pub avant: Vec<String>,
    /// Valeurs d'après ; vide, le champ l'est devenu.
    pub apres: Vec<String>,
}

/// Ce qu'un enregistrement a changé dans une fiche.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ModificationFfi {
    /// Numéro de la modification.
    pub numero: i64,
    /// Identifiant de la fiche.
    pub fiche: String,
    /// Nom de la fiche aujourd'hui, selon l'ordre réglé.
    pub nom: String,
    /// Date, en millisecondes.
    pub le: i64,
    /// Champs changés.
    pub champs: Vec<ChampModifieFfi>,
}

impl ModificationFfi {
    /// Modification telle que l'application la montre.
    pub fn new(modification: &Modification, nom: String) -> Self {
        let textes = |valeurs: &[ValeurPassee]| valeurs.iter().map(|v| v.texte.clone()).collect();
        Self {
            numero: modification.numero,
            fiche: modification.fiche.to_string(),
            nom,
            le: modification.le.millis(),
            champs: modification
                .champs
                .iter()
                .map(|(champ, c)| ChampModifieFfi {
                    champ: (*champ).into(),
                    avant: textes(&c.avant),
                    apres: textes(&c.apres),
                })
                .collect(),
        }
    }
}

/// Compte rendu d'un import.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ImportFfi {
    /// Fiches créées.
    pub creees: u32,
    /// Contacts rattachés à une fiche existante.
    pub rattachees: u32,
    /// Décisions créées ou mises à jour (doublons probables, divergences).
    pub decisions: u32,
    /// Contacts ou dates illisibles, laissés de côté.
    pub illisibles: u32,
}

pub(crate) fn contact_lu(contact: ContactLuFfi) -> ContactLu {
    ContactLu {
        uid: contact.uid,
        valeurs: contact
            .valeurs
            .into_iter()
            .map(|v| ValeurLue {
                champ: v.champ.into(),
                texte: v.texte,
                types: v.types,
            })
            .collect(),
        dates: contact
            .dates
            .into_iter()
            .map(|d| (TypeDate::depuis_texte(&d.code), d.texte))
            .collect(),
        relations: contact
            .relations
            .into_iter()
            .map(|r| RelationLue {
                libelle: r.libelle,
                nom: r.nom,
            })
            .collect(),
    }
}

/// Client OAuth que l'utilisateur a créé dans la console Google (ADR-0028).
/// Son `Debug` ne montre pas le secret.
#[derive(Clone, PartialEq, Eq, uniffi::Record)]
pub struct ClientGoogleFfi {
    /// Identifiant du client.
    pub identifiant: String,
    /// Secret remis avec lui, s'il en a un.
    pub secret: Option<String>,
}

impl std::fmt::Debug for ClientGoogleFfi {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("ClientGoogleFfi")
            .field("identifiant", &self.identifiant)
            .finish_non_exhaustive()
    }
}

/// Demande d'autorisation d'un compte Google (ADR-0017). Son `Debug` ne
/// montre pas le vérificateur.
#[derive(Clone, PartialEq, Eq, uniffi::Record)]
pub struct DemandeGoogleFfi {
    /// Page d'autorisation à ouvrir dans le navigateur.
    pub url: String,
    /// Vérificateur PKCE, à garder chiffré jusqu'au retour.
    pub verificateur: String,
    /// Valeur de `state`, que le retour doit rendre à l'identique.
    pub etat: String,
}

impl std::fmt::Debug for DemandeGoogleFfi {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("DemandeGoogleFfi")
            .field("url", &self.url)
            .finish_non_exhaustive()
    }
}
