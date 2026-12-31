//! Interface étrangère d'OmniContacts (ADR-0006, ADR-0009) : le cœur et le
//! connecteur CardDAV vus de Kotlin, par UniFFI.
//!
//! Un seul objet, [`Coeur`], tient le référentiel en mémoire et sa base
//! SQLite. Chaque opération qui modifie le référentiel l'enregistre aussitôt,
//! en une transaction courte. La synchronisation d'une source ne verrouille
//! le référentiel qu'aux phases locales (fusion, report), jamais pendant le
//! réseau (ADR-0007). Aucune logique métier ne vit côté Kotlin : ce crate
//! traduit, il ne décide rien.
// [impl->req~synchronisation-directe~1]
// [impl->req~ecriture-sous-compte-unique~1]

uniffi::setup_scaffolding!();

mod modele;
mod qr;
mod saisie;

use std::collections::BTreeSet;
use std::collections::{BTreeMap, HashMap};
use std::path::PathBuf;
use std::str::FromStr;
use std::sync::{Arc, Mutex, MutexGuard};

use omnicontacts_carddav::oauth::{ClientOAuth, ErreurOAuth, Jeton, Points, Portee};
use omnicontacts_carddav::{
    Carnet, ClientCardDav, Compte, ErreurCardDav, Libelles, MotDePasse, decouvrir, envoyer,
    lire_carnet, reporter,
};
use omnicontacts_core::canaux::{Contexte, TypeCanal};
use omnicontacts_core::cles::{ClePublique, ErreurClePublique, TAILLE_MAX};
use omnicontacts_core::dates::{AVenir, Date, DateDeFiche, TypeDate};
use omnicontacts_core::envoi::Geste;
use omnicontacts_core::groupes::{ContactRange, GroupeLu};
use omnicontacts_core::notes::NoteDatee;
use omnicontacts_core::rappels::Regle;
use omnicontacts_core::referentiel::Referentiel;
use omnicontacts_core::reglages::{Direction, Partage, Reglages};
use omnicontacts_core::relations::{RelationSansFiche, TypeRelation};
use omnicontacts_core::retrait::Sort;
use omnicontacts_core::stockage::Stockage;
use omnicontacts_core::vcard::{Carte, Version};
use omnicontacts_core::{Champ, DecisionId, Fiche, FicheId, Horodatage, SourceId};

use omnicontacts_fournisseurs::immich::{ErreurImmich, Immich};
use omnicontacts_fournisseurs::{
    Annuaire, DemandeCle, ErreurFournisseur, Fournisseur, Identite, Reseau, openpgp,
};

pub use modele::{
    AccesGroupesFfi, ApercuBaseFfi, ApercuRetraitFfi, BilanFfi, BilanGroupesFfi, CanalFfi,
    CarnetFfi, ChampFfi, ChoixFfi, ClientGoogleFfi, ConflitsFfi, ContactLuFfi, DateAVenirFfi,
    DateFfi, DateLueFfi, DateRetenueFfi, DecisionFfi, DemandeGoogleFfi, DestinationFfi,
    DirectionFfi, EtatCleFfi, FicheFfi, FicheSupprimeeFfi, FiltreFfi, ImportFfi, NatureFfi,
    OrdreNomFfi, PorteeGoogleFfi, ReglagesFfi, RelationFfi, ResolutionFfi, ResumeFicheFfi, SortFfi,
    SourceFfi, StatutFfi, SuppressionsFfi, TypeRelationFfi, ValeurFfi, ValeurLueFfi,
    ValeurRetenueFfi,
};
pub use modele::{
    ApercuEnvoiFfi, ChangementFfi, EcritureContactFfi, GesteFfi, PartageFfi, PlaceFfi,
};
pub use modele::{
    CasseNomFfi, CategorieFfi, CleFfi, DemandesFfi, FournisseurFfi, GroupeLuFfi, PersonneFfi,
    PhotoFfi, PorteeRappelsFfi, ProchesFfi, RappelFfi, RechercheClesFfi, RechercheFfi,
    RegleRappelsFfi, RelanceFfi, RepereTriFfi,
};
pub use modele::{ChampModifieFfi, ModificationFfi, NoteDateeFfi};
use modele::{Presentation, ReglageNoms};
pub use qr::{CodeQrFfi, code_qr};
pub use saisie::{
    ChampSaisiFfi, DateSaisieFfi, RelationSaisieFfi, SaisieFicheFfi, ValeurSaisieFfi,
};

/// Erreur rendue à Kotlin.
#[derive(Debug, thiserror::Error, uniffi::Error)]
#[uniffi(flat_error)]
pub enum ErreurFfi {
    /// La base ne s'ouvre pas, ou ne s'enregistre pas.
    #[error("stockage : {0}")]
    Stockage(String),
    /// Objet introuvable (fiche, source, décision).
    #[error("introuvable : {0}")]
    Introuvable(String),
    /// Demande refusée par le cœur.
    #[error("refusé : {0}")]
    Refuse(String),
    /// Le carnet CardDAV n'a pu être lu.
    #[error("carnet : {0}")]
    Carnet(String),
    /// Les identifiants sont refusés, ou l'autorisation OAuth est refusée,
    /// révoquée ou expirée : l'utilisateur doit les ressaisir (ADR-0010) ou
    /// autoriser à nouveau l'application (ADR-0017).
    #[error("autorisation à renouveler : {0}")]
    Autorisation(String),
    /// État interne inutilisable : un fil a échoué en tenant le verrou.
    #[error("état interne inutilisable")]
    Interne,
}

impl ErreurFfi {
    fn refuse(erreur: impl std::fmt::Display) -> Self {
        Self::Refuse(erreur.to_string())
    }
}

/// Référentiel ouvert et sa base.
struct Etat {
    referentiel: Referentiel,
    stockage: Stockage,
    noms: ReglageNoms,
}

impl Etat {
    /// Enregistre le référentiel. En cas d'échec, il redevient ce que porte
    /// la base : une modification annoncée refusée ne doit pas s'enregistrer
    /// avec la suivante.
    fn enregistrer(&mut self) -> Result<(), ErreurFfi> {
        self.stockage.enregistrer(&self.referentiel).map_err(|e| {
            if let Ok(relu) = self.stockage.charger() {
                self.referentiel = relu;
            }
            ErreurFfi::Stockage(e.to_string())
        })
    }

    /// Ajoute des clés publiques à une fiche et enregistre ; rend leur nombre,
    /// et celui des nouvelles.
    fn retenir_cles(
        &mut self,
        id: FicheId,
        cles: Vec<openpgp::Cle>,
        provenance: &str,
    ) -> Result<(u32, u32), ErreurFfi> {
        // Tout ou rien : une clé refusée ne laisse pas les autres en mémoire.
        if let Some(lourde) = cles.iter().find(|c| c.octets.len() > TAILLE_MAX) {
            return Err(ErreurFfi::refuse(ErreurClePublique::TropLourde(
                lourde.octets.len(),
            )));
        }
        let date = Horodatage::maintenant();
        let (mut trouvees, mut nouvelles) = (0, 0);
        for cle in cles {
            let cle = ClePublique {
                empreinte: cle.empreinte,
                octets: cle.octets.into(),
                provenance: provenance.to_owned(),
                date,
                verifiee: false,
            };
            let nouvelle = self
                .referentiel
                .ajouter_cle_publique(id, cle)
                .map_err(ErreurFfi::refuse)?;
            trouvees += 1;
            nouvelles += u32::from(nouvelle);
        }
        self.enregistrer()?;
        Ok((trouvees, nouvelles))
    }

    /// Ajoute aux fiches les clés que portent leurs copies. D'une clé déjà
    /// connue, la copie la plus récente l'emporte. Une clé d'un autre genre, ou
    /// trop lourde, reste dans la copie.
    // [impl->req~cles-dans-les-comptes~1]
    fn reprendre_cles(&mut self, lues: &[(FicheId, Vec<u8>)], provenance: &str) {
        for (fiche, octets) in lues {
            for cle in openpgp::lire(octets).unwrap_or_default() {
                let connue = self
                    .referentiel
                    .cles_publiques(*fiche)
                    .iter()
                    .find(|c| c.empreinte == cle.empreinte)
                    .and_then(|c| openpgp::lire(&c.octets).ok()?.into_iter().next());
                if connue.is_some_and(|c| (c.revoquee, c.attestee) >= (cle.revoquee, cle.attestee))
                {
                    continue;
                }
                // Refusée si la fiche vient d'être supprimée, ou la clé trop lourde.
                let _ = self.referentiel.ajouter_cle_publique(
                    *fiche,
                    ClePublique {
                        empreinte: cle.empreinte,
                        octets: cle.octets.into(),
                        provenance: provenance.to_owned(),
                        date: Horodatage::maintenant(),
                        verifiee: false,
                    },
                );
            }
        }
    }

    /// Efface de la corbeille les fiches dont la garde est échue.
    // [impl->req~corbeille-de-trente-jours~1]
    fn purger(&mut self) -> Result<(), ErreurFfi> {
        if self.referentiel.purger_corbeille(Horodatage::maintenant()) > 0 {
            self.enregistrer()?;
        }
        Ok(())
    }
}

/// Le cœur d'OmniContacts, ouvert sur sa base.
#[derive(uniffi::Object)]
pub struct Coeur {
    etat: Mutex<Etat>,
    /// Client des services de photos.
    reseau: Reseau,
}

/// Minuit d'un jour compté depuis le 1er janvier 1970.
const fn minuit(jour: i64) -> Horodatage {
    Horodatage::depuis_millis(jour.saturating_mul(86_400_000))
}

fn a_venir(etat: &Etat, date: &AVenir) -> DateAVenirFfi {
    DateAVenirFfi {
        fiche_id: date.fiche.to_string(),
        nom: etat
            .referentiel
            .fiche(date.fiche)
            .map(|f| modele::nom(f, etat.noms.affichage))
            .unwrap_or_default(),
        date: modele::date(&date.date),
        dans_jours: date.dans_jours,
        annees: date.annees,
        rappel: etat.referentiel.suivi(date.fiche).rappel.into(),
    }
}

fn identifiant<T: FromStr>(texte: &str, quoi: &str) -> Result<T, ErreurFfi> {
    texte
        .parse()
        .map_err(|_| ErreurFfi::Introuvable(format!("{quoi} {texte}")))
}

fn identifiants(fiches: &[String]) -> Result<BTreeSet<FicheId>, ErreurFfi> {
    fiches.iter().map(|id| identifiant(id, "fiche")).collect()
}

/// Ce que porte une copie de la base, sans rien restaurer.
///
/// # Errors
///
/// [`ErreurFfi::Stockage`] si la copie est étrangère, altérée ou d'une
/// version plus récente.
// [impl->req~restauration-complete~1]
#[uniffi::export]
pub fn apercu_base(chemin: String) -> Result<ApercuBaseFfi, ErreurFfi> {
    let referentiel = Stockage::lire_copie(&PathBuf::from(chemin))
        .map_err(|e| ErreurFfi::Stockage(e.to_string()))?;
    Ok(ApercuBaseFfi {
        fiches: u32::try_from(referentiel.fiches().count()).unwrap_or(u32::MAX),
        sources: referentiel
            .sources()
            .toutes()
            .map(|s| s.nom.clone())
            .collect(),
    })
}

/// Carnets d'adresses d'un compte `CardDAV`, trouvés depuis l'adresse de son
/// serveur ou d'un carnet. Échange réseau : à appeler hors du fil de
/// l'interface.
///
/// # Errors
///
/// [`ErreurFfi::Autorisation`] si le serveur refuse les identifiants ;
/// [`ErreurFfi::Carnet`] si aucun carnet n'est trouvé ou si le serveur ne
/// répond pas.
// [impl->req~decouverte-du-carnet~1]
#[uniffi::export]
pub fn decouvrir_carnets(
    adresse: &str,
    utilisateur: &str,
    mot_de_passe: String,
) -> Result<Vec<CarnetFfi>, ErreurFfi> {
    let carnets = decouvrir(adresse, utilisateur, &MotDePasse::new(mot_de_passe)).map_err(|e| {
        if matches!(e, ErreurCardDav::Statut { code: 401, .. }) {
            ErreurFfi::Autorisation(e.to_string())
        } else {
            ErreurFfi::Carnet(e.to_string())
        }
    })?;
    Ok(carnets
        .into_iter()
        .map(|c| CarnetFfi {
            nom: c.nom,
            url: c.url,
        })
        .collect())
}

#[uniffi::export]
impl Coeur {
    /// Ouvre la base du référentiel, la crée au besoin.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Stockage`] si la base ne s'ouvre pas.
    #[uniffi::constructor]
    pub fn ouvrir(chemin: String) -> Result<Arc<Self>, ErreurFfi> {
        let stockage = Stockage::ouvrir(&PathBuf::from(chemin))
            .map_err(|e| ErreurFfi::Stockage(e.to_string()))?;
        let mut referentiel = stockage
            .charger()
            .map_err(|e| ErreurFfi::Stockage(e.to_string()))?;
        referentiel.oublier_faux_noms();
        let mut etat = Etat {
            referentiel,
            stockage,
            noms: ReglageNoms::default(),
        };
        etat.purger()?;
        Ok(Arc::new(Self {
            etat: Mutex::new(etat),
            reseau: Reseau::default(),
        }))
    }

    /// Fiches supprimées depuis moins de trente jours, la plus récente
    /// d'abord ; celles dont la garde est échue sont effacées au passage.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Stockage`] si l'effacement ne s'enregistre pas.
    // [impl->req~corbeille-de-trente-jours~1]
    pub fn corbeille(&self) -> Result<Vec<FicheSupprimeeFfi>, ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.purger()?;
        Ok(etat
            .referentiel
            .corbeille()
            .into_iter()
            .map(|jetee| FicheSupprimeeFfi {
                id: jetee.fiche().id().to_string(),
                nom: modele::resume(jetee.fiche(), etat.noms).nom,
                supprimee_le: jetee.supprimee_le().millis(),
                expire_le: jetee.expire_le().millis(),
            })
            .collect())
    }

    /// Remet une fiche de la corbeille dans le référentiel ; les sources où
    /// sa copie a été supprimée la recréent à leur prochaine synchronisation.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si elle n'y est plus ;
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    // [impl->req~restauration-d-une-fiche~1]
    pub fn restaurer_fiche(&self, id: String) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.referentiel
            .sortir_de_la_corbeille(identifiant(&id, "fiche")?)
            .map_err(|e| ErreurFfi::Introuvable(e.to_string()))?;
        etat.enregistrer()
    }

    /// Notes datées d'une fiche, la plus récente d'abord.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si l'identifiant est mal formé.
    // [impl->req~notes-datees~1]
    pub fn notes_datees(&self, id: String) -> Result<Vec<NoteDateeFfi>, ErreurFfi> {
        let id: FicheId = identifiant(&id, "fiche")?;
        Ok(self
            .verrou()?
            .referentiel
            .notes_datees(id)
            .iter()
            .map(|n| NoteDateeFfi {
                jour: n.jour,
                texte: n.texte.clone(),
            })
            .collect())
    }

    /// Remplace les notes datées d'une fiche ; une note vide disparaît.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si la fiche est inconnue ou une note trop
    /// longue ; [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    // [impl->req~notes-datees~1]
    pub fn definir_notes_datees(
        &self,
        id: String,
        notes: Vec<NoteDateeFfi>,
    ) -> Result<(), ErreurFfi> {
        let id: FicheId = identifiant(&id, "fiche")?;
        let notes = notes.into_iter().map(|n| NoteDatee {
            jour: n.jour,
            texte: n.texte,
        });
        let mut etat = self.verrou()?;
        etat.referentiel
            .definir_notes_datees(id, notes.collect())
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Modifications des trente derniers jours, la plus récente d'abord ;
    /// celles d'une seule fiche si `id` est donné. Une fiche à la corbeille n'y
    /// figure pas.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si l'identifiant est mal formé ;
    /// [`ErreurFfi::Stockage`] si la lecture échoue.
    // [impl->req~modifications-recentes~1]
    pub fn modifications(&self, id: Option<String>) -> Result<Vec<ModificationFfi>, ErreurFfi> {
        let voulue = id
            .map(|id| identifiant::<FicheId>(&id, "fiche"))
            .transpose()?;
        let etat = self.verrou()?;
        Ok(etat
            .stockage
            .modifications(Horodatage::maintenant())
            .map_err(|e| ErreurFfi::Stockage(e.to_string()))?
            .iter()
            .filter(|m| voulue.is_none_or(|id| id == m.fiche))
            .filter_map(|m| {
                let fiche = etat.referentiel.fiche(m.fiche)?;
                Some(ModificationFfi::new(
                    m,
                    modele::resume(fiche, etat.noms).nom,
                ))
            })
            .collect())
    }

    /// Rend aux champs d'une modification leurs valeurs d'avant, avec leurs
    /// types. C'est une modification comme une autre : elle part vers les
    /// sources, et se défait à son tour. Les autres champs ne changent pas.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si la modification ou la fiche n'existe
    /// plus ; [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    // [impl->req~annuler-une-modification~1]
    pub fn annuler_modification(&self, numero: i64) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        let maintenant = Horodatage::maintenant();
        let modification = etat
            .stockage
            .modifications(maintenant)
            .map_err(|e| ErreurFfi::Stockage(e.to_string()))?
            .into_iter()
            .find(|m| m.numero == numero)
            .ok_or_else(|| ErreurFfi::Introuvable(format!("modification {numero}")))?;
        let mut essai = etat.referentiel.clone();
        let fiche = essai
            .fiche_mut(modification.fiche)
            .ok_or_else(|| ErreurFfi::Introuvable(format!("fiche {}", modification.fiche)))?;
        for (champ, changement) in &modification.champs {
            let avant: Vec<(&str, &[String])> = changement
                .avant
                .iter()
                .map(|v| (v.texte.as_str(), v.types.as_slice()))
                .collect();
            fiche
                .modifier_avec_types(*champ, &avant, maintenant)
                .map_err(ErreurFfi::refuse)?;
        }
        etat.referentiel = essai;
        etat.enregistrer()
    }

    /// Efface définitivement une fiche de la corbeille.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si elle n'y est plus ;
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    // [impl->req~corbeille-de-trente-jours~1]
    pub fn effacer_fiche(&self, id: String) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.referentiel
            .effacer_de_la_corbeille(identifiant(&id, "fiche")?)
            .map_err(|e| ErreurFfi::Introuvable(e.to_string()))?;
        etat.enregistrer()
    }

    /// Efface définitivement toute la corbeille.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    // [impl->req~corbeille-de-trente-jours~1]
    pub fn vider_corbeille(&self) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.referentiel.vider_corbeille();
        etat.enregistrer()
    }

    /// Écrit une copie cohérente de la base dans un fichier neuf.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Stockage`] si le fichier existe déjà ou ne s'écrit pas.
    // [impl->req~sauvegarde-chiffree~1]
    pub fn copier_base(&self, chemin: String) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.purger()?;
        etat.stockage
            .copier_vers(&PathBuf::from(chemin))
            .map_err(|e| ErreurFfi::Stockage(e.to_string()))
    }

    /// Remplace tout le référentiel par celui d'une copie de la base, en une
    /// seule transaction : la copie est lue et contrôlée avant toute
    /// écriture, et un refus laisse le référentiel tel quel.
    ///
    /// `etrangeres` : sources de la copie dont les identifiants ne valent que
    /// sur l'appareil d'où elle vient ; leurs copies sont oubliées, les
    /// fiches gardées. Une source inconnue de la copie est sans effet.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Stockage`] si la copie est étrangère, altérée ou d'une
    /// version plus récente, ou si l'écriture échoue ;
    /// [`ErreurFfi::Introuvable`] si un identifiant de source est mal formé.
    // [impl->req~restauration-complete~1]
    // [impl->req~restauration-sur-un-autre-appareil~1]
    pub fn restaurer_base(&self, chemin: String, etrangeres: Vec<String>) -> Result<(), ErreurFfi> {
        let etrangeres = etrangeres
            .iter()
            .map(|s| identifiant::<SourceId>(s, "source"))
            .collect::<Result<Vec<_>, _>>()?;
        let mut restaure = Stockage::lire_copie(&PathBuf::from(chemin))
            .map_err(|e| ErreurFfi::Stockage(e.to_string()))?;
        for source in etrangeres {
            restaure.oublier_copies(source);
        }
        let mut etat = self.verrou()?;
        etat.referentiel = restaure;
        etat.enregistrer()
    }

    /// Règle l'ordre et la casse des noms à l'écran, et l'ordre du tri, qui en
    /// est indépendant. Le réglage vaut tant que le cœur est ouvert : l'application
    /// le retient et le redonne.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'état est inutilisable.
    // [impl->req~ordre-des-noms~1]
    // [impl->req~casse-des-noms~1]
    pub fn regler_noms(
        &self,
        affichage: OrdreNomFfi,
        tri: OrdreNomFfi,
        casse: CasseNomFfi,
    ) -> Result<(), ErreurFfi> {
        self.verrou()?.noms = ReglageNoms {
            affichage: Presentation {
                ordre: Some(affichage.into()),
                casse: casse.into(),
            },
            tri: Presentation {
                ordre: Some(tri.into()),
                ..Presentation::default()
            },
        };
        Ok(())
    }

    /// Résumé de toutes les fiches, triées par nom.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'état est inutilisable.
    pub fn fiches(&self) -> Result<Vec<ResumeFicheFfi>, ErreurFfi> {
        let etat = self.verrou()?;
        let mut fiches: Vec<ResumeFicheFfi> = etat
            .referentiel
            .fiches()
            .map(|f| modele::resume(f, etat.noms))
            .collect();
        fiches.sort_by_key(|f| f.cle_tri.to_lowercase());
        Ok(fiches)
    }

    /// Nom, prénom, société, groupes et catégories de lien de chaque fiche :
    /// de quoi trier la liste sur plusieurs champs.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'état est inutilisable.
    // [impl->req~tri-sur-plusieurs-champs~1]
    pub fn reperes_de_tri(&self) -> Result<Vec<RepereTriFfi>, ErreurFfi> {
        let etat = self.verrou()?;
        let proches = etat.referentiel.proches_par_categorie();
        Ok(etat
            .referentiel
            .fiches()
            .map(|f| {
                let categories = proches
                    .iter()
                    .filter(|(_, fiches)| fiches.contains(&f.id()))
                    .map(|(categorie, _)| (*categorie).into())
                    .collect();
                modele::repere_tri(f, etat.noms, categories)
            })
            .collect())
    }

    /// Toutes les fiches en entier : ce qu'Android écrit dans ses contacts,
    /// une fois chacune, sous le seul compte de l'application.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'état est inutilisable.
    // [impl->req~ecriture-sous-compte-unique~1]
    pub fn fiches_completes(&self) -> Result<Vec<FicheFfi>, ErreurFfi> {
        let etat = self.verrou()?;
        let recus = etat.referentiel.liens_recus();
        Ok(etat
            .referentiel
            .fiches()
            // Le nom tel quel : l'ordre choisi ne vaut que pour nos écrans.
            .map(|f| modele::fiche(f, &etat.referentiel, &recus, Presentation::default()))
            .collect())
    }

    /// Une fiche en entier, valeurs et provenance comprises.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si la fiche n'existe pas.
    pub fn fiche(&self, id: String) -> Result<FicheFfi, ErreurFfi> {
        let etat = self.verrou()?;
        let fiche = etat
            .referentiel
            .fiche(identifiant(&id, "fiche")?)
            .ok_or_else(|| ErreurFfi::Introuvable(format!("fiche {id}")))?;
        Ok(modele::fiche(
            fiche,
            &etat.referentiel,
            &etat.referentiel.liens_recus(),
            etat.noms.affichage,
        ))
    }

    /// Carte vCard d'une fiche, à remettre à un tiers : sans note, groupes,
    /// relations ni identifiant.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si la fiche n'existe pas.
    // [impl->req~partage-d-un-contact~1]
    // [impl->req~choix-des-champs-partages~1]
    pub fn carte_a_partager(
        &self,
        id: String,
        valeurs: Vec<ValeurRetenueFfi>,
        dates: Vec<DateRetenueFfi>,
    ) -> Result<String, ErreurFfi> {
        let etat = self.verrou()?;
        let fiche = etat
            .referentiel
            .fiche(identifiant(&id, "fiche")?)
            .ok_or_else(|| ErreurFfi::Introuvable(format!("fiche {id}")))?;
        // Ce qui est retenu, et non ce qui est tu : une valeur arrivée
        // pendant le choix ne part pas sans avoir été montrée.
        let retenue = |date: &DateDeFiche| {
            dates
                .iter()
                .any(|d| d.code == date.type_date.code() && d.texte == date.date.texte())
        };
        let fiche = fiche.reduite(|champ, texte| match champ {
            Champ::NomAffiche | Champ::NomStructure => true,
            Champ::Anniversaire => Date::lire(texte).is_some_and(|date| {
                retenue(&DateDeFiche {
                    type_date: TypeDate::Naissance,
                    date,
                })
            }),
            Champ::Dates => DateDeFiche::depuis_texte(texte).is_some_and(|date| retenue(&date)),
            _ => valeurs
                .iter()
                .any(|v| Champ::from(v.champ) == champ && v.texte == texte),
        });
        Ok(Carte::a_partager(&fiche).ecrire())
    }

    /// Crée une fiche vide et rend son identifiant.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    pub fn creer_fiche(&self) -> Result<String, ErreurFfi> {
        let mut etat = self.verrou()?;
        let id = etat.referentiel.ajouter(Fiche::nouvelle());
        etat.enregistrer()?;
        Ok(id.to_string())
    }

    /// Modifie un champ d'une fiche dans l'application.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si la fiche n'existe pas ;
    /// [`ErreurFfi::Refuse`] si un champ à valeur unique reçoit plusieurs
    /// valeurs.
    pub fn modifier_fiche(
        &self,
        id: String,
        champ: ChampFfi,
        valeurs: Vec<String>,
    ) -> Result<(), ErreurFfi> {
        let champ = saisie::champ_de_texte(champ)?;
        let mut etat = self.verrou()?;
        let fiche = etat
            .referentiel
            .fiche_mut(identifiant(&id, "fiche")?)
            .ok_or_else(|| ErreurFfi::Introuvable(format!("fiche {id}")))?;
        let textes: Vec<&str> = valeurs
            .iter()
            .map(|v| v.trim())
            .filter(|v| !v.is_empty())
            .collect();
        fiche
            .modifier(champ, &textes, Horodatage::maintenant())
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Enregistre la saisie d'une fiche, nouvelle si `id` est absent, et rend
    /// son identifiant. Tout s'écrit, ou rien : un refus laisse le
    /// référentiel tel qu'il était.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si une fiche n'existe pas ;
    /// [`ErreurFfi::Refuse`] si une valeur, un groupe, une date ou une
    /// relation est refusé ; [`ErreurFfi::Stockage`] si l'écriture échoue.
    // [impl->req~edition-par-blocs~1]
    pub fn enregistrer_fiche(
        &self,
        id: Option<String>,
        saisie: SaisieFicheFfi,
    ) -> Result<String, ErreurFfi> {
        let mut etat = self.verrou()?;
        let mut essai = etat.referentiel.clone();
        let fiche = match id {
            Some(id) => identifiant(&id, "fiche")?,
            None => essai.ajouter(Fiche::nouvelle()),
        };
        saisie::appliquer(&mut essai, fiche, &saisie, Horodatage::maintenant())?;
        etat.referentiel = essai;
        etat.enregistrer()?;
        Ok(fiche.to_string())
    }

    /// Lie une fiche à une autre par un type de relation (code ou libellé) :
    /// un seul lien, que chaque fiche lit sous son propre libellé.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] pour un identifiant mal formé ;
    /// [`ErreurFfi::Refuse`] si une fiche est inconnue, ou pour un lien
    /// d'une fiche vers elle-même.
    // [impl->req~liens-types~1]
    // [impl->req~reciproques-automatiques~2]
    pub fn lier(&self, id: String, type_relation: String, liee: String) -> Result<(), ErreurFfi> {
        let (fiche, liee) = (identifiant(&id, "fiche")?, identifiant(&liee, "fiche")?);
        let mut etat = self.verrou()?;
        etat.referentiel
            .lier(
                fiche,
                TypeRelation::depuis_texte(&type_relation),
                liee,
                Horodatage::maintenant(),
            )
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Retire un lien, de quelque fiche qu'on le lise.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] pour un identifiant mal formé ;
    /// [`ErreurFfi::Refuse`] si une fiche est inconnue.
    pub fn delier(&self, id: String, type_relation: String, liee: String) -> Result<(), ErreurFfi> {
        let (fiche, liee) = (identifiant(&id, "fiche")?, identifiant(&liee, "fiche")?);
        let mut etat = self.verrou()?;
        etat.referentiel
            .delier(fiche, &TypeRelation::depuis_texte(&type_relation), liee)
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Relie une relation sans fiche (son code, son nom) à une fiche, et crée
    /// la réciproque si le type a un inverse.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] pour un identifiant mal formé ;
    /// [`ErreurFfi::Refuse`] si une fiche est inconnue, pour un lien d'une
    /// fiche vers elle-même, ou si la relation n'est plus à relier.
    // [impl->req~relier-une-relation~1]
    pub fn relier(
        &self,
        id: String,
        code: Option<String>,
        nom: String,
        liee: String,
    ) -> Result<(), ErreurFfi> {
        let (fiche, liee) = (identifiant(&id, "fiche")?, identifiant(&liee, "fiche")?);
        let relation = RelationSansFiche {
            type_relation: code.as_deref().map(TypeRelation::depuis_texte),
            nom,
        };
        let mut etat = self.verrou()?;
        etat.referentiel
            .relier(fiche, &relation, liee, Horodatage::maintenant())
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Fiches dont le nom ressemble à celui d'une relation sans fiche, de la
    /// plus ressemblante à la moins.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] pour un identifiant mal formé.
    // [impl->req~relier-une-relation~1]
    pub fn fiches_ressemblantes(
        &self,
        id: String,
        nom: String,
    ) -> Result<Vec<ResumeFicheFfi>, ErreurFfi> {
        let fiche = identifiant(&id, "fiche")?;
        let etat = self.verrou()?;
        Ok(etat
            .referentiel
            .fiches_ressemblantes(fiche, &nom)
            .into_iter()
            .filter_map(|id| etat.referentiel.fiche(id))
            .map(|f| modele::resume(f, etat.noms))
            .collect())
    }

    /// Désigne la fiche du propriétaire, ou retire la désignation.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si la fiche est inconnue.
    // [impl->req~fiche-moi~1]
    pub fn designer_moi(&self, id: Option<String>) -> Result<(), ErreurFfi> {
        let fiche = id.map(|id| identifiant(&id, "fiche")).transpose()?;
        let mut etat = self.verrou()?;
        etat.referentiel
            .designer_moi(fiche)
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Résumé de la fiche du propriétaire, si elle est désignée.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'état est inutilisable.
    // [impl->req~fiche-moi~1]
    pub fn moi(&self) -> Result<Option<ResumeFicheFfi>, ErreurFfi> {
        let etat = self.verrou()?;
        Ok(etat
            .referentiel
            .moi()
            .and_then(|id| etat.referentiel.fiche(id))
            .map(|f| modele::resume(f, etat.noms)))
    }

    /// Fiches liées à la fiche « moi », rangées par catégorie de lien.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'état est inutilisable.
    // [impl->req~section-proches~2]
    pub fn proches_par_categorie(&self) -> Result<Vec<ProchesFfi>, ErreurFfi> {
        let etat = self.verrou()?;
        Ok(etat
            .referentiel
            .proches_par_categorie()
            .into_iter()
            .map(|(categorie, fiches)| ProchesFfi {
                categorie: categorie.into(),
                fiches: fiches
                    .into_iter()
                    .filter(|id| !etat.referentiel.suivi(*id).archivee)
                    .filter_map(|id| etat.referentiel.fiche(id))
                    .map(|f| modele::resume(f, etat.noms))
                    .collect(),
            })
            .collect())
    }

    /// Fiches liées à la fiche « moi », toutes catégories réunies.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'état est inutilisable.
    pub fn proches(&self) -> Result<Vec<ResumeFicheFfi>, ErreurFfi> {
        let etat = self.verrou()?;
        Ok(etat
            .referentiel
            .proches()
            .into_iter()
            .filter(|id| !etat.referentiel.suivi(*id).archivee)
            .filter_map(|id| etat.referentiel.fiche(id))
            .map(|f| modele::resume(f, etat.noms))
            .collect())
    }

    /// Fiches favorites, sans ordre : la section « Favoris » les range.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'état est inutilisable.
    // [impl->req~favoris~1]
    pub fn favoris(&self) -> Result<Vec<ResumeFicheFfi>, ErreurFfi> {
        let etat = self.verrou()?;
        Ok(etat
            .referentiel
            .favoris()
            .filter(|id| !etat.referentiel.suivi(*id).archivee)
            .filter_map(|id| etat.referentiel.fiche(id))
            .map(|f| modele::resume(f, etat.noms))
            .collect())
    }

    /// Met une fiche parmi les favoris, ou l'en retire.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si la fiche n'existe pas ;
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    // [impl->req~favoris~1]
    pub fn marquer_favori(&self, id: String, favori: bool) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.referentiel
            .marquer_favori(identifiant(&id, "fiche")?, favori)
            .map_err(|e| ErreurFfi::Introuvable(e.to_string()))?;
        etat.enregistrer()
    }

    /// Range une fiche hors de la liste, ou l'y remet. Ses sources n'en
    /// savent rien.
    ///
    /// # Errors
    ///
    /// Celles de [`Self::marquer_favori`].
    // [impl->req~archives~1]
    pub fn archiver(&self, id: String, archivee: bool) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.referentiel
            .archiver(identifiant(&id, "fiche")?, archivee)
            .map_err(|e| ErreurFfi::Introuvable(e.to_string()))?;
        etat.enregistrer()
    }

    /// Fiches archivées, dans l'ordre de la liste.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'état est inutilisable.
    // [impl->req~archives~1]
    pub fn archives(&self) -> Result<Vec<ResumeFicheFfi>, ErreurFfi> {
        let etat = self.verrou()?;
        let mut fiches: Vec<ResumeFicheFfi> = etat
            .referentiel
            .fiches()
            .filter(|f| etat.referentiel.suivi(f.id()).archivee)
            .map(|f| modele::resume(f, etat.noms))
            .collect();
        fiches.sort_by_key(|f| f.cle_tri.to_lowercase());
        Ok(fiches)
    }

    /// Note qu'une personne est décédée, ou revient sur une erreur.
    ///
    /// # Errors
    ///
    /// Celles de [`Self::marquer_favori`].
    // [impl->req~personne-decedee~1]
    pub fn marquer_decedee(&self, id: String, decedee: bool) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.referentiel
            .marquer_decedee(identifiant(&id, "fiche")?, decedee)
            .map_err(|e| ErreurFfi::Introuvable(e.to_string()))?;
        etat.enregistrer()
    }

    /// Types de relation à proposer.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'état est inutilisable.
    pub fn types_relation(&self) -> Result<Vec<TypeRelationFfi>, ErreurFfi> {
        let etat = self.verrou()?;
        Ok(modele::types_relation(&etat.referentiel))
    }

    /// Déclare deux types de relation inverses l'un de l'autre.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si l'un a un inverse fixé, ou un libellé vide.
    // [impl->req~reciproques-automatiques~2]
    pub fn declarer_inverse(
        &self,
        type_relation: String,
        inverse: String,
    ) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.referentiel
            .inverses_mut()
            .declarer(
                &TypeRelation::depuis_texte(&type_relation),
                &TypeRelation::depuis_texte(&inverse),
            )
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Ajoute une date à une fiche : type par son code (`naissance`,
    /// `mariage`, `fete`) ou son libellé ; une naissance remplace la
    /// précédente.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] pour un identifiant mal formé ;
    /// [`ErreurFfi::Refuse`] : fiche inconnue, date invalide, libellé vide.
    // [impl->req~types-de-dates~1]
    pub fn ajouter_date(&self, id: String, code: String, date: String) -> Result<(), ErreurFfi> {
        let fiche = identifiant(&id, "fiche")?;
        let mut etat = self.verrou()?;
        etat.referentiel
            .ajouter_date(
                fiche,
                TypeDate::depuis_texte(&code),
                &date,
                Horodatage::maintenant(),
            )
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Retire une date d'une fiche.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] pour un identifiant mal formé ;
    /// [`ErreurFfi::Refuse`] : fiche inconnue, date invalide.
    pub fn retirer_date(&self, id: String, code: String, date: String) -> Result<(), ErreurFfi> {
        let fiche = identifiant(&id, "fiche")?;
        let retiree = saisie::date_de_fiche(&code, &date)?;
        let mut etat = self.verrou()?;
        etat.referentiel
            .retirer_date(fiche, &retiree)
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Jours de fête proposés pour une fiche sans fête du prénom, au
    /// format `--MM-JJ`.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] pour un identifiant mal formé.
    // [impl->req~fete-du-prenom-proposee~1]
    pub fn fetes_proposees(&self, id: String) -> Result<Vec<String>, ErreurFfi> {
        let fiche = identifiant(&id, "fiche")?;
        let etat = self.verrou()?;
        Ok(etat
            .referentiel
            .fetes_proposees(fiche)
            .iter()
            .map(Date::texte)
            .collect())
    }

    /// Dates à venir des fiches qui passent le filtre, de la plus proche à
    /// la plus lointaine. `jour` : le jour du téléphone, en jours depuis le
    /// 1er janvier 1970.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'état est inutilisable.
    // [impl->req~vue-a-venir~1]
    pub fn a_venir(&self, filtre: FiltreFfi, jour: i64) -> Result<Vec<DateAVenirFfi>, ErreurFfi> {
        let etat = self.verrou()?;
        let dates = etat.referentiel.a_venir(minuit(jour), &filtre.into());
        Ok(dates.iter().map(|d| a_venir(&etat, d)).collect())
    }

    /// Dates à rappeler ce jour, selon le réglage et les exceptions.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'état est inutilisable.
    // [impl->req~rappels-d-anniversaire~2]
    pub fn rappels(
        &self,
        jour: i64,
        regle: RegleRappelsFfi,
    ) -> Result<Vec<DateAVenirFfi>, ErreurFfi> {
        let etat = self.verrou()?;
        let dates = etat.referentiel.rappels(minuit(jour), &regle.into());
        Ok(dates.iter().map(|d| a_venir(&etat, d)).collect())
    }

    /// Dates des personnes que le réglage et les exceptions retiennent,
    /// quel que soit le jour de leur rappel.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'état est inutilisable.
    // [impl->req~personnes-rappelees-au-choix~1]
    pub fn dates_rappelees(
        &self,
        jour: i64,
        regle: RegleRappelsFfi,
    ) -> Result<Vec<DateAVenirFfi>, ErreurFfi> {
        let etat = self.verrou()?;
        let dates = etat
            .referentiel
            .dates_rappelees(minuit(jour), &regle.into());
        Ok(dates.iter().map(|d| a_venir(&etat, d)).collect())
    }

    /// Ajoute une fiche aux rappels, ou l'en retire, au regard du réglage.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si la fiche n'existe pas ;
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    // [impl->req~personnes-rappelees-au-choix~1]
    pub fn choisir_rappel(
        &self,
        id: String,
        voulu: bool,
        regle: RegleRappelsFfi,
    ) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        let regle = Regle::from(regle);
        etat.referentiel
            .choisir_rappel(identifiant(&id, "fiche")?, voulu, &regle.portee)
            .map_err(|e| ErreurFfi::Introuvable(e.to_string()))?;
        etat.enregistrer()
    }

    /// Personnes suivies, de la plus en retard à la plus lointaine. `jour` :
    /// le jour du téléphone, en jours depuis le 1er janvier 1970.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'état est inutilisable.
    // [impl->req~qui-recontacter~1]
    pub fn relances(&self, jour: i64) -> Result<Vec<RelanceFfi>, ErreurFfi> {
        let etat = self.verrou()?;
        let relances = etat.referentiel.relances(jour);
        Ok(relances
            .iter()
            .map(|r| RelanceFfi {
                fiche_id: r.fiche.to_string(),
                nom: etat
                    .referentiel
                    .fiche(r.fiche)
                    .map(|f| modele::nom(f, etat.noms.affichage))
                    .unwrap_or_default(),
                rythme: r.rythme,
                dernier_echange: r.dernier,
                dans_jours: r.dans_jours,
            })
            .collect())
    }

    /// Fixe le rythme des échanges avec une personne, ou cesse de la suivre.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si la fiche n'existe pas ;
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    // [impl->req~qui-recontacter~1]
    pub fn regler_rythme(&self, id: String, rythme: Option<u32>) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.referentiel
            .regler_rythme(identifiant(&id, "fiche")?, rythme)
            .map_err(|e| ErreurFfi::Introuvable(e.to_string()))?;
        etat.enregistrer()
    }

    /// Note le jour du dernier échange avec une personne suivie, ou l'oublie.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si la fiche n'existe pas ;
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    // [impl->req~qui-recontacter~1]
    pub fn noter_echange(&self, id: String, jour: Option<i64>) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.referentiel
            .noter_echange(identifiant(&id, "fiche")?, jour)
            .map_err(|e| ErreurFfi::Introuvable(e.to_string()))?;
        etat.enregistrer()
    }

    /// Ne plus proposer une personne suivie avant ce jour.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si la fiche n'existe pas ;
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    // [impl->req~qui-recontacter~1]
    pub fn differer(&self, id: String, jour: i64) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.referentiel
            .differer(identifiant(&id, "fiche")?, jour)
            .map_err(|e| ErreurFfi::Introuvable(e.to_string()))?;
        etat.enregistrer()
    }

    /// Photos candidates d'une fiche, sans leurs images.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si l'identifiant est mal formé.
    // [impl->req~photos-candidates~1]
    pub fn photos(&self, id: String) -> Result<Vec<PhotoFfi>, ErreurFfi> {
        let etat = self.verrou()?;
        let Some(album) = etat.referentiel.album(identifiant(&id, "fiche")?) else {
            return Ok(Vec::new());
        };
        let retenue = album.retenue().map(|p| p.id);
        Ok(album
            .candidates()
            .iter()
            .map(|p| PhotoFfi {
                id: p.id.to_string(),
                provenance: p.provenance.clone(),
                date: p.date.millis(),
                retenue: retenue == Some(p.id),
            })
            .collect())
    }

    /// Photo retenue de chaque fiche qui en a une.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'état est inutilisable.
    pub fn photos_retenues(&self) -> Result<HashMap<String, String>, ErreurFfi> {
        let etat = self.verrou()?;
        Ok(etat
            .referentiel
            .fiches()
            .filter_map(|f| {
                let photo = etat.referentiel.album(f.id())?.retenue()?;
                Some((f.id().to_string(), photo.id.to_string()))
            })
            .collect())
    }

    /// Image d'une photo candidate, en JPEG ; rien si elle n'existe plus.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si un identifiant est mal formé.
    pub fn image_photo(&self, id: String, photo: String) -> Result<Option<Vec<u8>>, ErreurFfi> {
        let (id, photo) = (identifiant(&id, "fiche")?, identifiant(&photo, "photo")?);
        let etat = self.verrou()?;
        Ok(etat.referentiel.album(id).and_then(|album| {
            let trouvee = album.candidates().iter().find(|p| p.id == photo)?;
            Some(trouvee.octets.to_vec())
        }))
    }

    /// Ajoute une photo candidate, en JPEG, et la retient si c'est voulu ;
    /// rend son identifiant.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si la fiche n'existe pas ou si l'image est
    /// refusée ; [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    // [impl->req~photos-candidates~1]
    pub fn ajouter_photo(
        &self,
        id: String,
        octets: Vec<u8>,
        provenance: String,
        retenir: bool,
    ) -> Result<String, ErreurFfi> {
        let id = identifiant(&id, "fiche")?;
        let mut etat = self.verrou()?;
        let photo = etat
            .referentiel
            .proposer_photo(id, octets, &provenance, Horodatage::maintenant())
            .map_err(ErreurFfi::refuse)?;
        if retenir {
            etat.referentiel
                .retenir_photo(id, Some(photo))
                .map_err(ErreurFfi::refuse)?;
        }
        etat.enregistrer()?;
        Ok(photo.to_string())
    }

    /// Retient une photo candidate, ou aucune.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si la fiche ne porte pas cette photo ;
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    // [impl->req~photos-candidates~1]
    pub fn retenir_photo(&self, id: String, photo: Option<String>) -> Result<(), ErreurFfi> {
        let photo = photo.map(|p| identifiant(&p, "photo")).transpose()?;
        let mut etat = self.verrou()?;
        etat.referentiel
            .retenir_photo(identifiant(&id, "fiche")?, photo)
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Oublie une photo candidate.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si la fiche ne porte pas cette photo ;
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    pub fn retirer_photo(&self, id: String, photo: String) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.referentiel
            .retirer_photo(identifiant(&id, "fiche")?, identifiant(&photo, "photo")?)
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Demandes qu'une récupération ferait à ces services pour ces fiches.
    /// Aucune ne part.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] pour un identifiant ou un service inconnu.
    // [impl->req~lancement-recuperation~1]
    pub fn demandes_photos(
        &self,
        ids: Vec<String>,
        fournisseurs: Vec<String>,
    ) -> Result<DemandesFfi, ErreurFfi> {
        let fournisseurs = fournisseurs
            .iter()
            .map(|f| fournisseur(f))
            .collect::<Result<Vec<_>, _>>()?;
        let etat = self.verrou()?;
        let mut nombre = 0;
        let mut hotes = BTreeSet::new();
        for id in ids {
            let id = identifiant(&id, "fiche")?;
            for f in &fournisseurs {
                let identites = identites_photos(&etat.referentiel, id, *f);
                nombre += identites.len() * f.demandes();
                hotes.extend(identites.iter().map(|i| f.hote(i).to_owned()));
            }
        }
        Ok(DemandesFfi {
            nombre: u32::try_from(nombre).unwrap_or(u32::MAX),
            hotes: hotes.into_iter().collect(),
        })
    }

    /// Photos publiques qu'un service donne pour une fiche. Une fiche sans
    /// adresse ni profil pour ce service n'y est pas cherchée. Le référentiel
    /// reste libre pendant les demandes.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] pour un identifiant ou un service inconnu.
    // [impl->req~recuperation-a-la-demande~1]
    pub fn chercher_photos(
        &self,
        id: String,
        fournisseur: String,
    ) -> Result<RechercheFfi, ErreurFfi> {
        let service = self::fournisseur(&fournisseur)?;
        let id = identifiant(&id, "fiche")?;
        let identites = identites_photos(&self.verrou()?.referentiel, id, service);
        let recherche = service.chercher(&self.reseau, &identites);
        Ok(RechercheFfi {
            images: recherche.images,
            interroge: !identites.is_empty(),
            limite: recherche.echec == Some(ErreurFournisseur::Limite),
            echec: recherche.echec.map(|e| e.to_string()),
        })
    }

    /// Clés publiques d'une fiche.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si l'identifiant est mal formé.
    // [impl->req~cles-publiques-openpgp~1]
    pub fn cles_publiques(&self, id: String) -> Result<Vec<CleFfi>, ErreurFfi> {
        let id = identifiant(&id, "fiche")?;
        let etat = self.verrou()?;
        Ok(etat
            .referentiel
            .cles_publiques(id)
            .iter()
            .filter_map(|c| {
                let lue = openpgp::lire(&c.octets).ok()?.into_iter().next()?;
                Some(CleFfi {
                    empreinte: c.empreinte.clone(),
                    expiree: expiree(&lue),
                    identites: lue.identites,
                    creation: i64::from(lue.creation) * 1000,
                    revoquee: lue.revoquee,
                    expiration: lue.expiration.map(|e| e * 1000),
                    provenance: c.provenance.clone(),
                    verifiee: c.verifiee,
                    texte: openpgp::armer(&c.octets),
                })
            })
            .collect())
    }

    /// État des clés publiques des fiches qui en ont une non révoquée.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'état est inutilisable.
    // [impl->req~icone-de-cle~1]
    // [impl->req~cles-expirees~1]
    pub fn fiches_avec_cle(&self) -> Result<HashMap<String, EtatCleFfi>, ErreurFfi> {
        let etat = self.verrou()?;
        Ok(etat
            .referentiel
            .fiches()
            .filter_map(|f| {
                // Une clé révoquée ne sert plus : elle ne se signale pas.
                let siennes = etat.referentiel.cles_publiques(f.id()).iter();
                let etats = siennes.filter_map(|c| {
                    let lue = openpgp::lire(&c.octets).ok()?.into_iter().next()?;
                    (!lue.revoquee).then(|| match (expiree(&lue), c.verifiee) {
                        (true, _) => EtatCleFfi::Expiree,
                        (false, true) => EtatCleFfi::Verifiee,
                        (false, false) => EtatCleFfi::AVerifier,
                    })
                });
                Some((f.id().to_string(), etats.max()?))
            })
            .collect())
    }

    /// Ajoute les clés publiques d'un texte ou d'un fichier ; rend leur nombre.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si le contenu n'est pas une clé publique ;
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    pub fn ajouter_cles(
        &self,
        id: String,
        contenu: Vec<u8>,
        provenance: String,
    ) -> Result<u32, ErreurFfi> {
        let id = identifiant(&id, "fiche")?;
        let cles = openpgp::lire(&contenu).map_err(ErreurFfi::refuse)?;
        let (trouvees, _) = self.verrou()?.retenir_cles(id, cles, &provenance)?;
        Ok(trouvees)
    }

    /// Hôtes à qui partirait la recherche de clés d'une fiche ; aucun si
    /// elle n'a ni adresse ni compte pour cet annuaire.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] pour un identifiant ou un annuaire inconnu.
    // [impl->req~recherche-de-cles~1]
    pub fn hotes_des_cles(&self, id: String, annuaire: String) -> Result<Vec<String>, ErreurFfi> {
        let annuaire = self::annuaire(&annuaire)?;
        let id = identifiant(&id, "fiche")?;
        let demandes = demandes_de_cles(&self.verrou()?.referentiel, id, annuaire);
        let mut hotes: Vec<String> = Vec::new();
        for demande in demandes {
            if !hotes.contains(&demande.hote) {
                hotes.push(demande.hote);
            }
        }
        Ok(hotes)
    }

    /// Cherche les clés d'une fiche dans un annuaire et ajoute celles qu'il
    /// donne. Le référentiel reste libre pendant les demandes.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] pour un identifiant ou un annuaire inconnu ;
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    // [impl->req~recherche-de-cles~1]
    pub fn chercher_cles(
        &self,
        id: String,
        annuaire: String,
    ) -> Result<RechercheClesFfi, ErreurFfi> {
        let annuaire = self::annuaire(&annuaire)?;
        let id = identifiant(&id, "fiche")?;
        let demandes = demandes_de_cles(&self.verrou()?.referentiel, id, annuaire);
        let recherche = annuaire.chercher(&self.reseau, &demandes);
        let (trouvees, nouvelles) = if recherche.cles.is_empty() {
            (0, 0)
        } else {
            self.verrou()?
                .retenir_cles(id, recherche.cles, annuaire.nom())?
        };
        Ok(RechercheClesFfi {
            trouvees,
            nouvelles,
            echec: recherche.echec.map(|e| e.to_string()),
        })
    }

    /// Note que l'utilisateur a vérifié une clé, ou s'en dédit.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si la fiche ne porte pas cette clé ;
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    pub fn verifier_cle(
        &self,
        id: String,
        empreinte: String,
        verifiee: bool,
    ) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.referentiel
            .verifier_cle_publique(identifiant(&id, "fiche")?, &empreinte, verifiee)
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Oublie une clé.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si la fiche ne porte pas cette clé ;
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    pub fn retirer_cle(&self, id: String, empreinte: String) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.referentiel
            .retirer_cle_publique(identifiant(&id, "fiche")?, &empreinte)
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Règle l'exception d'une fiche aux rappels.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si la fiche n'existe pas ;
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    // [impl->req~exception-de-rappel~1]
    pub fn regler_rappel(&self, id: String, rappel: RappelFfi) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.referentiel
            .regler_rappel(identifiant(&id, "fiche")?, rappel.into())
            .map_err(|e| ErreurFfi::Introuvable(e.to_string()))?;
        etat.enregistrer()
    }

    /// Déclare une messagerie pour une fiche (code ou nom), rattachée à un
    /// de ses numéros, une de ses adresses, ou un pseudonyme.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] pour un identifiant de fiche mal formé ;
    /// [`ErreurFfi::Refuse`] : fiche inconnue, identifiant vide ou absent de
    /// la fiche.
    // [impl->req~canaux-par-identifiant~1]
    // [impl->req~detection-assistee-canaux~2]
    pub fn declarer_canal(
        &self,
        id: String,
        code: String,
        identifiant_canal: String,
    ) -> Result<(), ErreurFfi> {
        let fiche = identifiant(&id, "fiche")?;
        let mut etat = self.verrou()?;
        etat.referentiel
            .declarer_canal(fiche, TypeCanal::depuis_texte(&code), &identifiant_canal)
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Déclare un même service pour plusieurs fiches, chacune avec son compte,
    /// en un seul enregistrement ; rend leur nombre.
    ///
    /// # Errors
    ///
    /// Comme [`Self::declarer_canal`] ; rien n'est alors enregistré.
    // [impl->req~relations-de-linkedin~1]
    pub fn declarer_comptes(
        &self,
        code: String,
        comptes: HashMap<String, String>,
    ) -> Result<u32, ErreurFfi> {
        let mut etat = self.verrou()?;
        let mut modifie = etat.referentiel.clone();
        let mut nombre = 0;
        for (id, compte) in comptes {
            modifie
                .declarer_canal(
                    identifiant(&id, "fiche")?,
                    TypeCanal::depuis_texte(&code),
                    &compte,
                )
                .map_err(ErreurFfi::refuse)?;
            nombre += 1;
        }
        etat.referentiel = modifie;
        etat.enregistrer()?;
        Ok(nombre)
    }

    /// Retire une messagerie déclarée, par sa clé.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] pour un identifiant mal formé.
    pub fn retirer_canal(&self, id: String, cle: String) -> Result<(), ErreurFfi> {
        let fiche = identifiant(&id, "fiche")?;
        let mut etat = self.verrou()?;
        etat.referentiel.retirer_canal(fiche, &cle);
        etat.enregistrer()
    }

    /// Attache une note à un canal ; une note vide la retire.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] pour un identifiant mal formé ;
    /// [`ErreurFfi::Refuse`] si la fiche est inconnue.
    // [impl->req~note-par-canal~1]
    pub fn annoter_canal(&self, id: String, cle: String, note: String) -> Result<(), ErreurFfi> {
        let fiche = identifiant(&id, "fiche")?;
        let mut etat = self.verrou()?;
        etat.referentiel
            .annoter_canal(fiche, &cle, &note)
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Fixe le classement pro (`pro` vrai) ou perso d'une fiche, par clés
    /// de canal, du préféré au moins préféré.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] pour un identifiant mal formé ;
    /// [`ErreurFfi::Refuse`] si la fiche est inconnue.
    // [impl->req~classements-pro-perso~2]
    pub fn classer_canaux(
        &self,
        id: String,
        pro: bool,
        cles: Vec<String>,
    ) -> Result<(), ErreurFfi> {
        let fiche = identifiant(&id, "fiche")?;
        let contexte = if pro { Contexte::Pro } else { Contexte::Perso };
        let mut etat = self.verrou()?;
        etat.referentiel
            .classer_canaux(fiche, contexte, cles)
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Tous les groupes, par ordre de chemin.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'état est inutilisable.
    pub fn groupes(&self) -> Result<Vec<String>, ErreurFfi> {
        Ok(self.verrou()?.referentiel.groupes())
    }

    /// Groupes d'un export vCard, avec le nombre de contacts reconnus ; rien
    /// ne change.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si le texte n'est pas une suite de vCard.
    // [impl->req~reprise-des-groupes~1]
    pub fn groupes_d_un_export(&self, texte: &str) -> Result<Vec<GroupeLuFfi>, ErreurFfi> {
        let contacts = contacts_d_un_export(texte)?;
        Ok(groupes_lus(
            self.verrou()?.referentiel.groupes_des_contacts(&contacts),
        ))
    }

    /// Groupes que porte un service, avec le nombre de contacts reconnus ;
    /// rien ne change.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Autorisation`] si le service refuse l'accès ;
    /// [`ErreurFfi::Carnet`] s'il ne se lit pas en entier.
    // [impl->req~groupes-suivis~1]
    pub fn groupes_du_service(
        &self,
        acces: AccesGroupesFfi,
    ) -> Result<Vec<GroupeLuFfi>, ErreurFfi> {
        let contacts = contacts_du_service(acces)?;
        Ok(groupes_lus(
            self.verrou()?.referentiel.groupes_des_contacts(&contacts),
        ))
    }

    /// Reporte ici ce qui a changé dans les groupes d'un service depuis sa
    /// dernière relecture ; ceux d'`ecartes` sont laissés.
    ///
    /// # Errors
    ///
    /// Comme [`Self::groupes_du_service`] : rien n'est alors modifié.
    // [impl->req~groupes-suivis~1]
    pub fn suivre_groupes(
        &self,
        service: &str,
        acces: AccesGroupesFfi,
        ecartes: Vec<String>,
    ) -> Result<BilanGroupesFfi, ErreurFfi> {
        // La lecture se fait hors du verrou.
        let contacts = contacts_du_service(acces)?;
        let mut etat = self.verrou()?;
        let bilan = etat
            .referentiel
            .suivre_groupes(
                service,
                &contacts,
                &ecartes.into_iter().collect(),
                Horodatage::maintenant(),
            )
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()?;
        Ok(BilanGroupesFfi {
            ajoutes: modele::compte(bilan.ajoutes),
            retires: modele::compte(bilan.retires),
        })
    }

    /// Cesse de suivre un service : les contacts gardent leurs groupes.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    // [impl->req~groupes-suivis~1]
    pub fn oublier_groupes(&self, service: &str) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.referentiel.oublier_groupes(service);
        etat.enregistrer()
    }

    /// Range les contacts reconnus dans les groupes choisis de l'export ;
    /// rend le nombre d'appartenances ajoutées.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si le texte n'est pas une suite de vCard.
    // [impl->req~reprise-des-groupes~1]
    pub fn reprendre_groupes(&self, texte: &str, choisis: Vec<String>) -> Result<u32, ErreurFfi> {
        let contacts = contacts_d_un_export(texte)?;
        let mut etat = self.verrou()?;
        let date = Horodatage::maintenant();
        let mut ajoutees = 0;
        for (chemin, lu) in etat.referentiel.groupes_des_contacts(&contacts) {
            if choisis.contains(&chemin) {
                ajoutees += etat
                    .referentiel
                    .joindre_au_groupe(&chemin, &lu.fiches, date)
                    .map_err(ErreurFfi::refuse)?;
            }
        }
        etat.enregistrer()?;
        Ok(u32::try_from(ajoutees).unwrap_or(u32::MAX))
    }

    /// Crée un groupe vide, par son chemin, et rend le chemin normalisé.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] pour un chemin vide ou déjà pris.
    // [impl->req~groupes-hierarchiques~1]
    pub fn creer_groupe(&self, chemin: String) -> Result<String, ErreurFfi> {
        let mut etat = self.verrou()?;
        let chemin = etat
            .referentiel
            .creer_groupe(&chemin)
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()?;
        Ok(chemin)
    }

    /// Range une fiche dans les groupes donnés, à la place des précédents.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] pour un identifiant mal formé ;
    /// [`ErreurFfi::Refuse`] si la fiche est inconnue.
    // [impl->req~appartenance-multiple~1]
    pub fn ranger(&self, id: String, groupes: Vec<String>) -> Result<(), ErreurFfi> {
        let fiche = identifiant(&id, "fiche")?;
        let mut etat = self.verrou()?;
        let groupes: Vec<&str> = groupes.iter().map(String::as_str).collect();
        etat.referentiel
            .ranger(fiche, &groupes, Horodatage::maintenant())
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Renomme un groupe, ou le déplace par un nouveau chemin, sous-groupes
    /// et fiches compris, en une seule opération.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] : groupe inconnu, chemin pris ou vide, cycle.
    // [impl->req~renommage-groupe-operation-unique~1]
    pub fn renommer_groupe(&self, ancien: String, nouveau: String) -> Result<String, ErreurFfi> {
        let mut etat = self.verrou()?;
        let chemin = etat
            .referentiel
            .renommer_groupe(&ancien, &nouveau, Horodatage::maintenant())
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()?;
        Ok(chemin)
    }

    /// Donne à un groupe un autre parent, ou aucun.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] : groupe inconnu, chemin pris, cycle.
    // [impl->req~groupes-hierarchiques~1]
    pub fn deplacer_groupe(
        &self,
        groupe: String,
        parent: Option<String>,
    ) -> Result<String, ErreurFfi> {
        let mut etat = self.verrou()?;
        let chemin = etat
            .referentiel
            .deplacer_groupe(&groupe, parent.as_deref(), Horodatage::maintenant())
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()?;
        Ok(chemin)
    }

    /// Supprime un groupe et ses sous-groupes ; les fiches demeurent.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    pub fn supprimer_groupe(&self, groupe: String) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.referentiel.supprimer_groupe(&groupe);
        etat.enregistrer()
    }

    /// Fiches qui passent le filtre, triées par nom.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'état est inutilisable.
    // [impl->req~filtre-par-groupes~2]
    pub fn fiches_filtrees(&self, filtre: FiltreFfi) -> Result<Vec<ResumeFicheFfi>, ErreurFfi> {
        let etat = self.verrou()?;
        let mut fiches: Vec<ResumeFicheFfi> = etat
            .referentiel
            .filtrer(&filtre.into())
            .into_iter()
            .filter_map(|id| etat.referentiel.fiche(id))
            .map(|f| modele::resume(f, etat.noms))
            .collect();
        fiches.sort_by_key(|f| f.cle_tri.to_lowercase());
        Ok(fiches)
    }

    /// Sources où la suppression d'une fiche peut s'appliquer.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si la fiche n'existe pas.
    pub fn sources_de_suppression(&self, id: String) -> Result<Vec<SourceFfi>, ErreurFfi> {
        let etat = self.verrou()?;
        let ids = etat
            .referentiel
            .sources_de_suppression(identifiant(&id, "fiche")?)
            .map_err(|e| ErreurFfi::Introuvable(e.to_string()))?;
        let sources = etat.referentiel.sources();
        Ok(ids
            .into_iter()
            .filter_map(|s| sources.source(s))
            .map(|s| modele::source(sources, s))
            .collect())
    }

    /// Supprime une fiche, et des sources choisies à leur prochaine
    /// synchronisation.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si une source choisie n'est pas proposée.
    pub fn supprimer_fiche(&self, id: String, sources: Vec<String>) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        let choisies = sources
            .iter()
            .map(|s| identifiant::<SourceId>(s, "source"))
            .collect::<Result<Vec<_>, _>>()?;
        etat.referentiel
            .supprimer_fiche(
                identifiant(&id, "fiche")?,
                &choisies,
                Horodatage::maintenant(),
            )
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Sources configurées.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'état est inutilisable.
    pub fn sources(&self) -> Result<Vec<SourceFfi>, ErreurFfi> {
        let etat = self.verrou()?;
        let sources = etat.referentiel.sources();
        Ok(sources
            .toutes()
            .map(|s| modele::source(sources, s))
            .collect())
    }

    /// Change les réglages d'une source et les champs pour lesquels elle fait
    /// foi, d'un seul geste : un refus ne change rien.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si une autre source, que le message nomme, fait
    /// déjà foi au même niveau ; [`ErreurFfi::Stockage`] si
    /// l'enregistrement échoue.
    // [impl->req~reglages-par-source~1]
    // [impl->req~autorite-par-champ~1]
    pub fn regler_source(
        &self,
        id: String,
        reglages: ReglagesFfi,
        champs: Vec<ChampFfi>,
    ) -> Result<(), ErreurFfi> {
        let id: SourceId = identifiant(&id, "source")?;
        let champs: Vec<Champ> = champs.into_iter().map(Champ::from).collect();
        let mut etat = self.verrou()?;
        etat.referentiel
            .sources_mut()
            .regler_avec_champs(id, reglages.into(), &champs)
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Ajoute une source, aux réglages par défaut, et rend son identifiant.
    /// Les paramètres de connexion (URL, identifiant, mot de passe) restent
    /// côté Android : le cœur ne les garde pas. En lecture seule, la source
    /// l'est dès son enregistrement : aucun tour ne peut y écrire avant.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si le réglage ne s'applique pas ;
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    // [impl->req~ajout-en-lecture-seule~1]
    pub fn ajouter_source(
        &self,
        nom: String,
        vcard4: bool,
        lecture_seule: bool,
    ) -> Result<String, ErreurFfi> {
        let mut etat = self.verrou()?;
        let version = if vcard4 { Version::V4 } else { Version::V3 };
        let sources = etat.referentiel.sources_mut();
        let id = sources.ajouter(nom, version);
        if lecture_seule {
            let reglages = Reglages {
                direction: Direction::LectureSeule,
                ..Reglages::default()
            };
            sources.regler(id, reglages).map_err(ErreurFfi::refuse)?;
        }
        etat.enregistrer()?;
        Ok(id.to_string())
    }

    /// Ajoute une source d'import (stockage local) : lecture seule,
    /// suppressions ignorées (ADR-0015). Rend son identifiant.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si les réglages ne s'appliquent pas ;
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    // [impl->req~import-stockage-local~1]
    pub fn ajouter_source_import(&self, nom: String) -> Result<String, ErreurFfi> {
        let mut etat = self.verrou()?;
        let id = etat
            .referentiel
            .ajouter_source_import(&nom)
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()?;
        Ok(id.to_string())
    }

    /// Ce qu'emporterait le retrait d'une source, sans rien changer.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si la source n'est pas configurée.
    // [impl->req~retrait-d-une-source~1]
    pub fn apercu_retrait(&self, id: String) -> Result<ApercuRetraitFfi, ErreurFfi> {
        let id: SourceId = identifiant(&id, "source")?;
        let etat = self.verrou()?;
        let apercu = etat
            .referentiel
            .apercu_retrait(id)
            .map_err(ErreurFfi::refuse)?;
        let mut contacts: Vec<ResumeFicheFfi> = apercu
            .seules
            .iter()
            .filter_map(|id| etat.referentiel.fiche(*id))
            .map(|f| modele::resume(f, etat.noms))
            .collect();
        contacts.sort_by_key(|f| f.cle_tri.to_lowercase());
        let sources = etat.referentiel.sources();
        Ok(ApercuRetraitFfi {
            contacts,
            partages: modele::compte(apercu.partagees),
            decisions: modele::compte(apercu.decisions),
            arrivees: apercu
                .arrivees
                .iter()
                .filter_map(|id| sources.source(*id))
                .map(|s| modele::source(sources, s))
                .collect(),
        })
    }

    /// Retire une source ; `sorts` donne le sort de chaque contact venu
    /// d'elle seule, par identifiant de fiche. Rien n'est écrit ni supprimé
    /// sur son serveur.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si la source est inconnue, si une arrivée ne
    /// convient pas ou si un contact n'a pas de sort : rien n'est alors
    /// changé ; [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    // [impl->req~retrait-d-une-source~1]
    pub fn retirer_source(
        &self,
        id: String,
        sorts: HashMap<String, SortFfi>,
    ) -> Result<(), ErreurFfi> {
        let id: SourceId = identifiant(&id, "source")?;
        let sorts: BTreeMap<FicheId, Sort> = sorts
            .into_iter()
            .map(|(fiche, sort)| {
                let sort = match sort {
                    SortFfi::Garder => Sort::Garder,
                    SortFfi::Retirer => Sort::Retirer,
                    SortFfi::Affecter { source } => Sort::Affecter(identifiant(&source, "source")?),
                };
                Ok((identifiant(&fiche, "fiche")?, sort))
            })
            .collect::<Result<_, ErreurFfi>>()?;
        let mut etat = self.verrou()?;
        etat.referentiel
            .retirer_source(id, &sorts, Horodatage::maintenant())
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Importe la liste complète des contacts lus d'une source d'import :
    /// détection des doublons pour un contact inconnu, fusion pour un
    /// contact déjà importé, détachement pour un contact disparu.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si la source n'est pas configurée ;
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    // [impl->req~import-stockage-local~1]
    pub fn importer(
        &self,
        source: String,
        contacts: Vec<ContactLuFfi>,
    ) -> Result<ImportFfi, ErreurFfi> {
        let source: SourceId = identifiant(&source, "source")?;
        let contacts: Vec<_> = contacts.into_iter().map(modele::contact_lu).collect();
        let mut etat = self.verrou()?;
        let fiches_avant = etat.referentiel.fiches().count();
        let liees_avant = etat.referentiel.copies_liees(source).len();
        let import = etat
            .referentiel
            .importer_contacts(source, &contacts, Horodatage::maintenant())
            .map_err(|e| ErreurFfi::Introuvable(e.to_string()))?;
        let creees = etat
            .referentiel
            .fiches()
            .count()
            .saturating_sub(fiches_avant);
        let liees = etat
            .referentiel
            .copies_liees(source)
            .len()
            .saturating_sub(liees_avant);
        etat.enregistrer()?;
        Ok(ImportFfi {
            creees: modele::compte(creees),
            rattachees: modele::compte(liees.saturating_sub(creees)),
            decisions: modele::compte(import.rapport.decisions.len()),
            illisibles: modele::compte(
                import.rapport.illisibles.len() + import.dates_illisibles.len(),
            ),
        })
    }

    /// Texte vCard de ces fiches, entières : `complet` pour la 4.0, qui ne perd
    /// rien, sinon la 3.0, que lisent plus d'applications. `portraits` donne la
    /// photo que le téléphone montre de celles qui n'en ont pas de retenue.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si un identifiant est invalide.
    // [impl->req~export-vcard-complet~1]
    pub fn exporter_vcard(
        &self,
        ids: Vec<String>,
        complet: bool,
        portraits: HashMap<String, Vec<u8>>,
    ) -> Result<String, ErreurFfi> {
        let ids: Vec<FicheId> = ids
            .iter()
            .map(|id| identifiant(id, "fiche"))
            .collect::<Result<_, _>>()?;
        let portraits: BTreeMap<FicheId, Vec<u8>> = portraits
            .into_iter()
            .map(|(id, octets)| Ok((identifiant(&id, "fiche")?, octets)))
            .collect::<Result<_, ErreurFfi>>()?;
        let version = if complet { Version::V4 } else { Version::V3 };
        Ok(self
            .verrou()?
            .referentiel
            .exporter(&ids, version, &portraits))
    }

    /// Ce que donnerait l'import de ce fichier ; rien ne change.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si aucun contact ne s'y lit.
    // [impl->req~import-d-un-fichier-vcard~1]
    pub fn apercu_vcard(&self, nom: &str, texte: &str) -> Result<ImportFfi, ErreurFfi> {
        let mut essai = self.verrou()?.referentiel.clone();
        essai
            .importer_fichier(nom, texte, Horodatage::maintenant())
            .map(|import| modele::import_fichier(&import))
            .map_err(ErreurFfi::refuse)
    }

    /// Importe un fichier vCard, avec ses clés publiques.
    ///
    /// # Errors
    ///
    /// Celle de [`Self::apercu_vcard`] ; [`ErreurFfi::Stockage`] si
    /// l'enregistrement échoue.
    // [impl->req~import-d-un-fichier-vcard~1]
    pub fn importer_vcard(&self, nom: &str, texte: &str) -> Result<ImportFfi, ErreurFfi> {
        let mut etat = self.verrou()?;
        let import = etat
            .referentiel
            .importer_fichier(nom, texte, Horodatage::maintenant())
            .map_err(ErreurFfi::refuse)?;
        etat.reprendre_cles(&import.cles, nom);
        etat.enregistrer()?;
        Ok(modele::import_fichier(&import))
    }

    /// Allume ou éteint l'écriture vers un compte du téléphone. Allumée,
    /// elle ne vaut encore pour aucun contact.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si la source n'est pas configurée ;
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    // [impl->req~ecriture-vers-les-comptes~1]
    pub fn ecrire_vers_le_compte(&self, source: String, allumee: bool) -> Result<(), ErreurFfi> {
        let source: SourceId = identifiant(&source, "source")?;
        let mut etat = self.verrou()?;
        etat.referentiel
            .ecrire_vers_le_compte(source, allumee)
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Règle ce qu'une source reçoit des fiches qui n'ont pas leur propre
    /// partage.
    ///
    /// # Errors
    ///
    /// Celles de [`Self::ecrire_vers_le_compte`].
    // [impl->req~partage-par-contact~1]
    pub fn regler_partage(&self, source: String, partage: PartageFfi) -> Result<(), ErreurFfi> {
        let source: SourceId = identifiant(&source, "source")?;
        let mut etat = self.verrou()?;
        etat.referentiel
            .sources_mut()
            .partager(source, partage.into())
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Place d'une fiche dans chaque source.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si la fiche n'existe pas.
    // [impl->req~partage-par-contact~1]
    pub fn places(&self, fiche: String) -> Result<Vec<PlaceFfi>, ErreurFfi> {
        let id: FicheId = identifiant(&fiche, "fiche")?;
        let etat = self.verrou()?;
        let lue = etat
            .referentiel
            .fiche(id)
            .ok_or_else(|| ErreurFfi::Introuvable(format!("fiche inconnue : {id}")))?;
        let sources = etat.referentiel.sources();
        Ok(sources
            .toutes()
            .map(|s| {
                let lien = lue.lien(s.id);
                PlaceFfi {
                    source: modele::source(sources, s),
                    liee: lien.is_some(),
                    ecrite: sources.ecrit_vers(s.id),
                    partage: lien.and_then(|l| l.partage.as_ref()).map(PartageFfi::from),
                }
            })
            .collect())
    }

    /// Règle ce qu'une source reçoit d'une fiche ; nul : le partage de la
    /// source.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si la fiche n'est pas liée à la source.
    // [impl->req~partage-par-contact~1]
    pub fn partager_fiche(
        &self,
        fiche: String,
        source: String,
        partage: Option<PartageFfi>,
    ) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.referentiel
            .partager_fiche(
                identifiant(&fiche, "fiche")?,
                identifiant(&source, "source")?,
                partage.map(Partage::from),
            )
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Ajoute une fiche à une source écrite.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si la fiche y est déjà, ou si la source est en
    /// lecture seule.
    // [impl->req~partage-par-contact~1]
    pub fn ajouter_a_la_source(&self, fiche: String, source: String) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.referentiel
            .ajouter_a_la_source(
                identifiant(&fiche, "fiche")?,
                identifiant(&source, "source")?,
            )
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Sources écrites où copier ces fiches, avec ce que la copie y ferait.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si un identifiant est illisible.
    // [impl->req~copie-en-masse~1]
    pub fn destinations_de_copie(
        &self,
        fiches: Vec<String>,
    ) -> Result<Vec<DestinationFfi>, ErreurFfi> {
        let ids = identifiants(&fiches)?;
        let etat = self.verrou()?;
        let compte = |n: usize| u32::try_from(n).unwrap_or(u32::MAX);
        let sources = etat.referentiel.sources();
        Ok(sources
            .toutes()
            .filter(|s| sources.ecrit_vers(s.id))
            .map(|s| {
                let (presentes, absentes): (Vec<_>, Vec<_>) = ids
                    .iter()
                    .filter_map(|id| etat.referentiel.fiche(*id))
                    .partition(|f| f.lien(s.id).is_some());
                DestinationFfi {
                    source_id: s.id.to_string(),
                    nom: s.nom.clone(),
                    a_ajouter: compte(absentes.len()),
                    presentes: compte(presentes.len()),
                }
            })
            .collect())
    }

    /// Copie dans une source écrite celles de ces fiches qui n'y sont pas,
    /// en un seul enregistrement, et rend leur nombre.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si la source est en lecture seule.
    // [impl->req~copie-en-masse~1]
    pub fn copier_vers_la_source(
        &self,
        fiches: Vec<String>,
        source: String,
    ) -> Result<u32, ErreurFfi> {
        let ids = identifiants(&fiches)?;
        let mut etat = self.verrou()?;
        let ajoutees = etat
            .referentiel
            .copier_vers_la_source(&ids, identifiant(&source, "source")?)
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()?;
        Ok(u32::try_from(ajoutees).unwrap_or(u32::MAX))
    }

    /// Fiches qu'aucune autre source ne porte.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si l'identifiant est illisible.
    // [impl->req~copie-en-masse~1]
    pub fn fiches_seulement_dans(&self, source: String) -> Result<Vec<String>, ErreurFfi> {
        let source = identifiant(&source, "source")?;
        let etat = self.verrou()?;
        Ok(etat
            .referentiel
            .seulement_dans(source)
            .map(|id| id.to_string())
            .collect())
    }

    /// Retire une fiche d'une source écrite : sa copie y sera supprimée.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si la fiche n'y est pas, ou si la source est en
    /// lecture seule.
    // [impl->req~partage-par-contact~1]
    pub fn retirer_de_la_source(&self, fiche: String, source: String) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.referentiel
            .retirer_de_la_source(
                identifiant(&fiche, "fiche")?,
                identifiant(&source, "source")?,
            )
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Ce que ferait l'écriture d'un compte avec ce partage pour toutes ses
    /// fiches, sans rien changer.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si la source n'est pas configurée.
    // [impl->req~ecriture-vers-les-comptes~1]
    pub fn apercu_envoi(
        &self,
        source: String,
        contacts: Vec<ContactLuFfi>,
        partage: PartageFfi,
    ) -> Result<ApercuEnvoiFfi, ErreurFfi> {
        let source: SourceId = identifiant(&source, "source")?;
        let contacts: Vec<_> = contacts.into_iter().map(modele::contact_lu).collect();
        let etat = self.verrou()?;
        let apercu = etat
            .referentiel
            .apercu_envoi(source, &contacts, partage.into(), Horodatage::maintenant())
            .map_err(|e| ErreurFfi::Introuvable(e.to_string()))?;
        Ok(ApercuEnvoiFfi {
            crees: modele::compte(apercu.crees),
            supprimes: modele::compte(apercu.supprimes),
            modifies: apercu
                .modifies
                .iter()
                .filter_map(|id| etat.referentiel.fiche(*id))
                .map(|f| modele::resume(f, etat.noms))
                .collect(),
            champs: apercu
                .champs
                .into_iter()
                .map(|(champ, n)| (champ.into(), modele::compte(n)))
                .collect(),
        })
    }

    /// Relit un compte du téléphone et lui envoie ce qu'il doit recevoir,
    /// contact par contact, par l'écrivain. Le verrou n'est pas tenu pendant
    /// les écritures ; un contact refusé repart au tour suivant.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] si la source n'est pas configurée ;
    /// [`ErreurFfi::Stockage`] si l'enregistrement échoue.
    // [impl->req~ecriture-vers-les-comptes~1]
    pub fn synchroniser_compte(
        &self,
        source: String,
        contacts: Vec<ContactLuFfi>,
        ecrivain: Arc<dyn EcrivainDeCompte>,
    ) -> Result<BilanFfi, ErreurFfi> {
        let source: SourceId = identifiant(&source, "source")?;
        let contacts: Vec<_> = contacts.into_iter().map(modele::contact_lu).collect();
        let (rapport, ecritures) = self
            .verrou()?
            .referentiel
            .preparer_envoi(source, &contacts, Horodatage::maintenant())
            .map_err(|e| ErreurFfi::Introuvable(e.to_string()))?;
        let issues: Vec<Option<String>> = ecritures
            .iter()
            .map(|e| ecrivain.ecrire(modele::ecriture_contact(e)))
            .collect();
        let mut etat = self.verrou()?;
        for (ecriture, issue) in ecritures.iter().zip(&issues) {
            etat.referentiel
                .reporter_envoi(source, &rapport, ecriture, issue.as_deref());
        }
        etat.enregistrer()?;
        let refusees = issues.iter().filter(|i| i.is_none()).count();
        let supprimees = ecritures
            .iter()
            .zip(&issues)
            .filter(|(e, issue)| e.geste == Geste::Supprimer && issue.is_some())
            .count();
        Ok(BilanFfi {
            ecrites: modele::compte(issues.len() - refusees - supprimees),
            supprimees: modele::compte(supprimees),
            refusees: modele::compte(refusees),
            decisions: modele::compte(rapport.decisions.len()),
            illisibles: modele::compte(rapport.illisibles.len()),
        })
    }

    /// Identifiants des contacts d'une source déjà versés au référentiel.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Introuvable`] pour un identifiant mal formé.
    // [impl->req~import-stockage-local~1]
    pub fn copies_liees(&self, source: String) -> Result<Vec<String>, ErreurFfi> {
        let source: SourceId = identifiant(&source, "source")?;
        let etat = self.verrou()?;
        Ok(etat.referentiel.copies_liees(source))
    }

    /// Nombre de décisions en attente ou reportées.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'état est inutilisable.
    // [impl->req~boite-de-decisions~1]
    pub fn nombre_decisions(&self) -> Result<u32, ErreurFfi> {
        let etat = self.verrou()?;
        Ok(u32::try_from(etat.referentiel.ouvertes().count()).unwrap_or(u32::MAX))
    }

    /// Décisions en attente ou reportées, les plus anciennes d'abord, avec
    /// pour chaque champ les valeurs en présence, leur source et leur date.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'état est inutilisable.
    // [impl->req~boite-de-decisions~1]
    // [impl->req~vue-comparee~1]
    pub fn decisions(&self) -> Result<Vec<DecisionFfi>, ErreurFfi> {
        let etat = self.verrou()?;
        Ok(etat
            .referentiel
            .ouvertes()
            .map(|d| modele::decision(d, &etat.referentiel, etat.noms.affichage))
            .collect())
    }

    /// Reporte une décision.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si la décision est inconnue ou résolue.
    pub fn reporter(&self, id: String) -> Result<(), ErreurFfi> {
        let mut etat = self.verrou()?;
        etat.referentiel
            .reporter(identifiant::<DecisionId>(&id, "décision")?)
            .map_err(ErreurFfi::refuse)?;
        etat.enregistrer()
    }

    /// Nombre de cas similaires en attente, à annoncer avant une résolution
    /// en lot.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si la décision est inconnue ou résolue.
    pub fn cas_similaires(&self, id: String) -> Result<u32, ErreurFfi> {
        let etat = self.verrou()?;
        let cas = etat
            .referentiel
            .cas_similaires(identifiant(&id, "décision")?)
            .map_err(ErreurFfi::refuse)?;
        Ok(u32::try_from(cas.len()).unwrap_or(u32::MAX))
    }

    /// Résout une décision, et ses cas similaires si demandé ; rend le
    /// nombre de décisions résolues.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Refuse`] si la résolution ne convient pas.
    pub fn resoudre(
        &self,
        id: String,
        resolution: ResolutionFfi,
        cas_similaires: bool,
    ) -> Result<u32, ErreurFfi> {
        let mut etat = self.verrou()?;
        let id: DecisionId = identifiant(&id, "décision")?;
        let resolution = resolution.into();
        let date = Horodatage::maintenant();
        let resolues = if cas_similaires {
            etat.referentiel
                .resoudre_avec_cas_similaires(id, &resolution, date)
                .map_err(ErreurFfi::refuse)?
        } else {
            etat.referentiel
                .resoudre(id, resolution, date)
                .map_err(ErreurFfi::refuse)?;
            1
        };
        etat.enregistrer()?;
        Ok(u32::try_from(resolues).unwrap_or(u32::MAX))
    }

    /// Synchronise une source CardDAV, directement avec son serveur.
    ///
    /// Le référentiel n'est verrouillé qu'à la fusion et au report ; la
    /// lecture du carnet et les écritures se font hors verrou, et la base
    /// s'enregistre à la fin, en une transaction.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Autorisation`] si le serveur refuse les identifiants ;
    /// [`ErreurFfi::Carnet`] si le carnet ne peut être lu ;
    /// [`ErreurFfi::Introuvable`] si la source n'est pas configurée.
    // [impl->req~synchronisation-directe~1]
    pub fn synchroniser_carddav(
        &self,
        source: String,
        carnet: String,
        utilisateur: String,
        mot_de_passe: String,
    ) -> Result<BilanFfi, ErreurFfi> {
        let source: SourceId = identifiant(&source, "source")?;
        let client = ClientCardDav::new(&Compte {
            carnet,
            utilisateur,
            mot_de_passe: MotDePasse::new(mot_de_passe),
        })
        .map_err(|e| ErreurFfi::Carnet(e.to_string()))?;
        self.synchroniser_client(source, &client)
    }

    /// Demande d'autorisation d'un compte Google (ADR-0017) : la page à
    /// ouvrir dans le navigateur, qui reviendra à `retour` (ADR-0028), et le vérificateur et l'état à garder
    /// jusqu'au retour.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Interne`] si l'aléa du système fait défaut.
    // [impl->req~source-google~1]
    pub fn google_demande(
        &self,
        client: ClientGoogleFfi,
        retour: String,
        adresse: String,
        portee: PorteeGoogleFfi,
    ) -> Result<DemandeGoogleFfi, ErreurFfi> {
        let portee = match portee {
            PorteeGoogleFfi::Contacts => Portee::Contacts,
            PorteeGoogleFfi::Libelles => Portee::Libelles,
        };
        let demande = client_google(client, retour)
            .demander(portee, Some(&adresse))
            .map_err(|_| ErreurFfi::Interne)?;
        Ok(DemandeGoogleFfi {
            url: demande.url,
            verificateur: demande.verificateur.valeur().to_owned(),
            etat: demande.etat,
        })
    }

    /// Échange le code reçu au retour de l'autorisation contre le jeton de
    /// renouvellement, que l'appelant garde chiffré.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Autorisation`] si Google refuse, ou ne rend pas de jeton
    /// de renouvellement ; [`ErreurFfi::Carnet`] si l'échange échoue.
    // [impl->req~source-google~1]
    pub fn google_echanger(
        &self,
        client: ClientGoogleFfi,
        retour: String,
        code: String,
        verificateur: String,
    ) -> Result<String, ErreurFfi> {
        let jetons = client_google(client, retour)
            .echanger(&code, &Jeton::new(verificateur))
            .map_err(erreur_oauth)?;
        jetons
            .renouvellement
            .map(|j| j.valeur().to_owned())
            .ok_or_else(|| {
                ErreurFfi::Autorisation("aucun jeton de renouvellement rendu".to_owned())
            })
    }

    /// Synchronise une source Google : jeton d'accès neuf d'après le jeton
    /// de renouvellement, puis carnet par défaut du compte, en vCard 3.0.
    ///
    /// # Errors
    ///
    /// [`ErreurFfi::Autorisation`] si le jeton est révoqué ou expiré : rien
    /// n'est alors modifié ; [`ErreurFfi::Carnet`] si le carnet ne peut être
    /// lu ; [`ErreurFfi::Introuvable`] si la source n'est pas configurée.
    // [impl->req~source-google~1]
    pub fn synchroniser_google(
        &self,
        source: String,
        adresse: String,
        client: ClientGoogleFfi,
        renouvellement: String,
    ) -> Result<BilanFfi, ErreurFfi> {
        let source: SourceId = identifiant(&source, "source")?;
        let carnet =
            ClientCardDav::carnet_google(&adresse).map_err(|e| ErreurFfi::Carnet(e.to_string()))?;
        let acces = client_google(client, String::new())
            .renouveler(&Jeton::new(renouvellement))
            .map_err(erreur_oauth)?;
        let client = ClientCardDav::avec_jeton(&carnet, &acces)
            .map_err(|e| ErreurFfi::Carnet(e.to_string()))?;
        self.synchroniser_client(source, &client)
    }
}

/// Écrit un contact dans un compte du téléphone.
// [impl->req~ecriture-vers-les-comptes~1]
#[uniffi::export(with_foreign)]
pub trait EcrivainDeCompte: Send + Sync {
    /// Fait ce geste ; rend l'identifiant du contact dans la source, ou nul
    /// si le compte l'a refusé. Ne lève aucune erreur.
    fn ecrire(&self, ecriture: EcritureContactFfi) -> Option<String>;
}

/// Champs que les contacts d'un compte du téléphone peuvent recevoir.
// [impl->req~partage-par-contact~1]
#[uniffi::export]
#[must_use]
pub fn champs_des_comptes() -> Vec<ChampFfi> {
    match PartageFfi::from(&Partage::des_comptes()) {
        PartageFfi::Champs { champs } => champs,
        PartageFfi::Tout => Vec::new(),
    }
}

/// Vrai si la clé annonce une fin de validité passée.
// [impl->req~cles-expirees~1]
fn expiree(cle: &openpgp::Cle) -> bool {
    cle.expiration
        .is_some_and(|fin| fin * 1000 <= Horodatage::maintenant().millis())
}

/// Groupes lus, pour l'interface.
fn groupes_lus(lus: BTreeMap<String, GroupeLu>) -> Vec<GroupeLuFfi> {
    lus.into_iter()
        .map(|(chemin, lu)| GroupeLuFfi {
            chemin,
            contacts: modele::compte(lu.fiches.len()),
            introuvables: modele::compte(lu.introuvables),
        })
        .collect()
}

/// Contacts d'un service, réduits à leurs groupes ; rien n'y est écrit.
// [impl->req~groupes-suivis~1]
fn contacts_du_service(acces: AccesGroupesFfi) -> Result<Vec<ContactRange>, ErreurFfi> {
    match acces {
        AccesGroupesFfi::Google {
            client,
            renouvellement,
        } => {
            let acces = client_google(client, String::new())
                .renouveler(&Jeton::new(renouvellement))
                .map_err(erreur_oauth)?;
            Libelles::nouveau(acces).contacts().map_err(erreur_lecture)
        }
        AccesGroupesFfi::Carnet {
            adresse,
            utilisateur,
            mot_de_passe,
        } => {
            let client = ClientCardDav::new(&Compte {
                carnet: adresse,
                utilisateur,
                mot_de_passe: MotDePasse::new(mot_de_passe),
            })
            .map_err(erreur_lecture)?;
            // Une carte illisible n'est pas reconnue : ses groupes demeurent.
            Ok(client
                .lister()
                .map_err(erreur_lecture)?
                .iter()
                .filter_map(|r| omnicontacts_core::vcard::lire(&r.contenu).ok())
                .flatten()
                .map(|carte| ContactRange::from(&carte))
                .collect())
        }
    }
}

/// Contacts d'un export vCard, réduits à leurs groupes.
fn contacts_d_un_export(texte: &str) -> Result<Vec<ContactRange>, ErreurFfi> {
    let cartes = omnicontacts_core::vcard::lire(texte).map_err(ErreurFfi::refuse)?;
    Ok(cartes.iter().map(ContactRange::from).collect())
}

/// Client OAuth de l'utilisateur ; un renouvellement se passe de retour.
fn client_google(client: ClientGoogleFfi, retour: String) -> ClientOAuth {
    let secret = client.secret.map(|s| s.trim().to_owned());
    ClientOAuth {
        identifiant: client.identifiant.trim().to_owned(),
        secret: secret.filter(|s| !s.is_empty()).map(Jeton::new),
        retour,
        points: Points::google(),
    }
}

/// Échec de lecture traduit : un 401 dit que le serveur refuse les
/// identifiants, que seul l'utilisateur peut renouveler.
fn erreur_lecture(erreur: ErreurCardDav) -> ErreurFfi {
    if matches!(erreur, ErreurCardDav::Statut { code: 401, .. }) {
        ErreurFfi::Autorisation(erreur.to_string())
    } else {
        ErreurFfi::Carnet(erreur.to_string())
    }
}

/// Erreur d'autorisation traduite : un refus demande une nouvelle
/// autorisation, le reste est un échec d'échange.
fn erreur_oauth(erreur: ErreurOAuth) -> ErreurFfi {
    if matches!(erreur, ErreurOAuth::Refus { .. }) {
        ErreurFfi::Autorisation(erreur.to_string())
    } else {
        ErreurFfi::Carnet(erreur.to_string())
    }
}

impl Coeur {
    /// Lit le carnet d'un client, synchronise le référentiel, écrit vers le
    /// carnet, puis enregistre : le verrou n'est jamais tenu pendant un
    /// échange réseau.
    fn synchroniser_client(
        &self,
        source: SourceId,
        client: &ClientCardDav,
    ) -> Result<BilanFfi, ErreurFfi> {
        let lecture = lire_carnet(client).map_err(erreur_lecture)?;
        let rapport = {
            let mut etat = self.verrou()?;
            etat.referentiel
                .synchroniser(source, &lecture.copies, Horodatage::maintenant())
                .map_err(|e| ErreurFfi::Introuvable(e.to_string()))?
        };
        let issues = envoyer(client, &lecture, &rapport);
        let cles = rapport.cles.clone();
        let mut etat = self.verrou()?;
        let bilan = reporter(&mut etat.referentiel, source, rapport, issues);
        let nom = etat
            .referentiel
            .sources()
            .source(source)
            .map(|s| s.nom.clone());
        etat.reprendre_cles(&cles, &nom.unwrap_or_default());
        etat.enregistrer()?;
        Ok(modele::bilan(&bilan))
    }
}

impl Coeur {
    fn verrou(&self) -> Result<MutexGuard<'_, Etat>, ErreurFfi> {
        self.etat.lock().map_err(|_| ErreurFfi::Interne)
    }
}

/// Services de photos en ligne, dans l'ordre de présentation.
// [impl->req~fournisseurs-desactives-par-defaut~1]
#[uniffi::export]
#[must_use]
pub fn fournisseurs_photos() -> Vec<FournisseurFfi> {
    Fournisseur::TOUS
        .into_iter()
        .map(|f| FournisseurFfi {
            code: f.code().to_owned(),
            nom: f.nom().to_owned(),
        })
        .collect()
}

fn fournisseur(code: &str) -> Result<Fournisseur, ErreurFfi> {
    Fournisseur::depuis_code(code).ok_or_else(|| ErreurFfi::Introuvable(format!("service {code}")))
}

/// Personnes nommées dans la photothèque Immich de l'utilisateur.
///
/// # Errors
///
/// [`ErreurFfi::Autorisation`] si la clé est refusée ; [`ErreurFfi::Refuse`]
/// si l'adresse ne convient pas ou si le serveur ne répond pas.
// [impl->req~visages-d-immich~1]
#[uniffi::export]
pub fn personnes_immich(adresse: &str, cle: &str) -> Result<Vec<PersonneFfi>, ErreurFfi> {
    let personnes = Immich::nouveau(adresse, cle)
        .and_then(|i| i.personnes())
        .map_err(erreur_immich)?;
    Ok(personnes
        .into_iter()
        .map(|p| PersonneFfi {
            id: p.id,
            nom: p.nom,
        })
        .collect())
}

/// Visage d'une personne de la photothèque, dans son format d'origine.
///
/// # Errors
///
/// Comme [`personnes_immich`].
// [impl->req~visages-d-immich~1]
#[uniffi::export]
pub fn visage_immich(adresse: &str, cle: &str, personne: &str) -> Result<Vec<u8>, ErreurFfi> {
    Immich::nouveau(adresse, cle)
        .and_then(|i| i.visage(personne))
        .map_err(erreur_immich)
}

fn erreur_immich(erreur: ErreurImmich) -> ErreurFfi {
    match erreur {
        ErreurImmich::Cle => ErreurFfi::Autorisation(erreur.to_string()),
        _ => ErreurFfi::refuse(erreur),
    }
}

/// Annuaires de clés, dans l'ordre de présentation.
// [impl->req~recherche-de-cles~1]
#[uniffi::export]
#[must_use]
pub fn annuaires_de_cles() -> Vec<FournisseurFfi> {
    Annuaire::TOUS
        .into_iter()
        .map(|a| FournisseurFfi {
            code: a.code().to_owned(),
            nom: a.nom().to_owned(),
        })
        .collect()
}

fn annuaire(code: &str) -> Result<Annuaire, ErreurFfi> {
    Annuaire::depuis_code(code).ok_or_else(|| ErreurFfi::Introuvable(format!("annuaire {code}")))
}

/// Recherches de clés possibles pour une fiche : son compte GitHub vient de
/// ses sites ou de ses comptes enregistrés.
fn demandes_de_cles(referentiel: &Referentiel, id: FicheId, annuaire: Annuaire) -> Vec<DemandeCle> {
    referentiel.fiche(id).map_or_else(Vec::new, |f| {
        let mut sites = f.textes(Champ::Url);
        let comptes = referentiel.canaux_de(id).map(|c| c.declares.iter());
        sites.extend(
            comptes
                .into_iter()
                .flatten()
                .filter(|c| c.type_canal.libelle() == "GitHub")
                .map(|c| format!("https://github.com/{}", c.identifiant)),
        );
        annuaire.demandes(&f.textes(Champ::Email), &sites)
    })
}

/// Ce qui désigne une fiche auprès d'un service ; rien si elle n'existe plus.
fn identites_photos(
    referentiel: &Referentiel,
    id: FicheId,
    fournisseur: Fournisseur,
) -> Vec<Identite> {
    referentiel.fiche(id).map_or_else(Vec::new, |f| {
        fournisseur.identites(&f.textes(Champ::Email), &f.textes(Champ::Url))
    })
}

#[cfg(test)]
mod tests {
    use std::collections::BTreeSet;

    use super::*;

    /// Compte qui retient ce qu'on lui écrit, ou refuse tout.
    struct FauxCompte {
        recus: Mutex<Vec<EcritureContactFfi>>,
        refuse: bool,
    }

    impl EcrivainDeCompte for FauxCompte {
        fn ecrire(&self, ecriture: EcritureContactFfi) -> Option<String> {
            let uid = ecriture.uid.clone();
            if let Ok(mut recus) = self.recus.lock() {
                recus.push(ecriture);
            }
            (!self.refuse).then_some(uid)
        }
    }

    // [utest->req~annuler-une-modification~1]
    #[test]
    fn une_modification_annulee_rend_l_avant_et_garde_le_reste() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let id = coeur.creer_fiche()?;
        let modifier =
            |champ, texte: &str| coeur.modifier_fiche(id.clone(), champ, vec![texte.to_owned()]);
        modifier(ChampFfi::NomAffiche, "Essai")?;
        modifier(ChampFfi::Telephone, "0639980000")?;
        modifier(ChampFfi::Telephone, "0639980001")?;
        modifier(ChampFfi::Note, "vue au salon")?;

        let numeros = |id| -> Result<Vec<i64>, ErreurFfi> {
            Ok(coeur.modifications(id)?.iter().map(|m| m.numero).collect())
        };
        let du_numero = *numeros(Some(id.clone()))?.get(1).ok_or("numéro")?;
        coeur.annuler_modification(du_numero)?;

        let fiche = coeur.verrou()?.referentiel.fiches().next().cloned();
        let fiche = fiche.ok_or("fiche")?;
        assert_eq!(fiche.textes(Champ::Telephone), ["0639980000"]);
        assert_eq!(fiche.textes(Champ::Note), ["vue au salon"]);
        // L'annulation se défait à son tour.
        coeur.annuler_modification(*numeros(None)?.first().ok_or("annulation")?)?;
        let fiche = coeur.verrou()?.referentiel.fiches().next().cloned();
        assert_eq!(
            fiche.ok_or("fiche")?.textes(Champ::Telephone),
            ["0639980001"]
        );
        Ok(())
    }

    // [utest->req~annuler-une-modification~1]
    #[test]
    fn une_modification_inconnue_se_refuse() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let refus = coeur.annuler_modification(7);
        assert!(matches!(refus, Err(ErreurFfi::Introuvable(_))));
        Ok(())
    }

    // [utest->req~ecriture-vers-les-comptes~1]
    #[test]
    fn un_compte_qui_refuse_recoit_de_nouveau_la_meme_ecriture() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let source = coeur.ajouter_source_import("Google".to_owned())?;
        let contact = ContactLuFfi {
            uid: "local-1".to_owned(),
            valeurs: vec![ValeurLueFfi {
                champ: ChampFfi::NomAffiche,
                texte: "Alice Martin".to_owned(),
                types: Vec::new(),
            }],
            dates: Vec::new(),
            relations: Vec::new(),
        };
        coeur.importer(source.clone(), vec![contact.clone()])?;
        coeur.ecrire_vers_le_compte(source.clone(), true)?;
        coeur.regler_partage(
            source.clone(),
            PartageFfi::Champs {
                champs: champs_des_comptes(),
            },
        )?;
        let id = coeur.fiches()?.remove(0).id;
        coeur.ajouter_date(id, "fete".to_owned(), "--01-13".to_owned())?;
        let compte = |refuse| {
            Arc::new(FauxCompte {
                recus: Mutex::default(),
                refuse,
            })
        };
        let (sourd, ouvert) = (compte(true), compte(false));

        let refus =
            coeur.synchroniser_compte(source.clone(), vec![contact.clone()], sourd.clone())?;
        let accord = coeur.synchroniser_compte(source, vec![contact], ouvert.clone())?;

        assert_eq!((refus.refusees, accord.ecrites), (1, 1));
        let recus = ouvert.recus.lock().map_err(|_| "verrou")?;
        let apres = recus
            .first()
            .and_then(|e| e.changements.first())
            .and_then(|c| c.apres.clone())
            .ok_or("ajout")?;
        assert_eq!(
            (apres.champ, apres.texte.as_str(), &apres.types[..]),
            (
                ChampFfi::Dates,
                "--01-13",
                &["Fête du prénom".to_owned()][..]
            )
        );
        Ok(())
    }

    // [utest->req~relations-de-linkedin~1]
    #[test]
    fn des_comptes_s_enregistrent_ensemble_ou_pas_du_tout() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let (alix, zoe) = (coeur.creer_fiche()?, coeur.creer_fiche()?);
        let comptes = |a: &str, z: &str| {
            HashMap::from([(alix.clone(), a.to_owned()), (zoe.clone(), z.to_owned())])
        };

        let refus = coeur.declarer_comptes("LinkedIn".to_owned(), comptes("alix", " "));
        let apres_refus = coeur.fiche(alix.clone())?.canaux.len();
        let nombre = coeur.declarer_comptes("LinkedIn".to_owned(), comptes("alix", "zoe"))?;

        assert_eq!((refus.is_err(), apres_refus, nombre), (true, 0, 2));
        Ok(())
    }

    // [utest->req~cles-expirees~1]
    #[test]
    fn une_cle_n_expire_qu_une_fois_sa_fin_passee() -> Essai {
        let octets = include_bytes!("../../fournisseurs/src/essais/alix.asc");
        let mut cle = openpgp::lire(octets)?.pop().ok_or("aucune clé")?;

        let etats = [None, Some(1), Some(i64::from(u32::MAX))].map(|fin| {
            cle.expiration = fin;
            expiree(&cle)
        });

        assert_eq!(etats, [false, true, false]);
        Ok(())
    }

    // [utest->req~icone-de-cle~1]
    #[test]
    fn une_cle_marque_la_fiche_puis_dit_si_elle_est_verifiee() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let id = coeur.creer_fiche()?;
        let cle = include_bytes!("../../fournisseurs/src/essais/alix.asc").to_vec();
        coeur.ajouter_cles(id.clone(), cle, "Collage".to_owned())?;
        let trouvee = coeur.fiches_avec_cle()?;
        let empreinte = "41A381B2CB74ACE051968DCCF0181E419F3F338D".to_owned();

        coeur.verifier_cle(id.clone(), empreinte, true)?;

        assert_eq!(
            (trouvee.get(&id), coeur.fiches_avec_cle()?.get(&id)),
            (Some(&EtatCleFfi::AVerifier), Some(&EtatCleFfi::Verifiee))
        );
        Ok(())
    }

    type Essai = Result<(), Box<dyn std::error::Error>>;

    /// Base jetable, retirée à la fin de l'essai.
    struct Base(PathBuf);

    impl Base {
        fn new() -> Self {
            Self(std::env::temp_dir().join(format!(
                "omnicontacts-ffi-{}.sqlite",
                omnicontacts_core::FicheId::nouveau()
            )))
        }

        fn chemin(&self) -> String {
            self.0.to_string_lossy().into_owned()
        }
    }

    impl Drop for Base {
        fn drop(&mut self) {
            for suffixe in ["", "-wal", "-shm"] {
                let mut chemin = self.0.clone().into_os_string();
                chemin.push(suffixe);
                // Nettoyage d'essai : un fichier déjà absent n'est pas une erreur.
                let _ = std::fs::remove_file(chemin);
            }
        }
    }

    /// Fiche nommée, créée dans le cœur.
    fn fiche_nommee(coeur: &Coeur, nom: &str) -> Result<String, ErreurFfi> {
        let id = coeur.creer_fiche()?;
        coeur.modifier_fiche(id.clone(), ChampFfi::NomAffiche, vec![nom.to_owned()])?;
        Ok(id)
    }

    // [utest->req~croisement-des-signes~1]
    #[test]
    fn seule_une_naissance_recoit_une_formule() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let id = fiche_nommee(&coeur, "Alix")?;
        for (code, jour) in [("naissance", "1970-04-01"), ("mariage", "2001-06-02")] {
            coeur.ajouter_date(id.clone(), code.to_owned(), jour.to_owned())?;
        }

        let avec_formule: Vec<_> = coeur
            .fiche(id)?
            .dates
            .into_iter()
            .map(|date| (date.code, date.croisement.is_some()))
            .collect();

        assert_eq!(
            avec_formule,
            [
                ("naissance".to_owned(), true),
                ("mariage".to_owned(), false)
            ]
        );
        Ok(())
    }

    // [utest->req~section-proches~2]
    // [utest->req~categories-de-liens~1]
    #[test]
    fn les_proches_se_rangent_par_categorie_de_lien() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let moi = fiche_nommee(&coeur, "Alix")?;
        coeur.designer_moi(Some(moi.clone()))?;
        for (nom, lien) in [
            ("Basile", "Dentiste"),
            ("Camille", "Nièce"),
            ("Dominique", "conjoint"),
            ("Eden", "Témoin"),
        ] {
            let autre = fiche_nommee(&coeur, nom)?;
            coeur.lier(moi.clone(), lien.to_owned(), autre)?;
        }

        let ranges: Vec<(CategorieFfi, Vec<String>)> = coeur
            .proches_par_categorie()?
            .into_iter()
            .map(|p| (p.categorie, p.fiches.into_iter().map(|f| f.nom).collect()))
            .collect();

        let noms = |n: &[&str]| n.iter().map(|&n| n.to_owned()).collect::<Vec<_>>();
        assert_eq!(
            ranges,
            [
                (CategorieFfi::Famille, noms(&["Camille", "Dominique"])),
                (CategorieFfi::Sante, noms(&["Basile"])),
                (CategorieFfi::Autres, noms(&["Eden"])),
            ]
        );
        Ok(())
    }

    // [utest->req~liens-types~1]
    // [utest->req~saisie-homogene~1]
    #[test]
    fn les_liens_usuels_se_proposent_et_deux_ecritures_d_un_type_une_fois() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let alix = fiche_nommee(&coeur, "Alix")?;
        let basile = fiche_nommee(&coeur, "Basile")?;
        let camille = fiche_nommee(&coeur, "Camille")?;
        coeur.lier(alix.clone(), "DOMESTIC_PARTNER".to_owned(), basile)?;
        coeur.lier(alix, "Domestic Partner".to_owned(), camille)?;

        let libelles: Vec<String> = coeur
            .types_relation()?
            .into_iter()
            .map(|t| t.libelle)
            .collect();

        assert_eq!(libelles.iter().filter(|l| *l == "Partenaire").count(), 1);
        assert!(libelles.iter().any(|l| l == "Nièce"));
        Ok(())
    }

    #[test]
    fn un_code_de_relation_s_affiche_traduit_et_garde_son_code() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let (alix, basile) = (
            fiche_nommee(&coeur, "Alix")?,
            fiche_nommee(&coeur, "Basile")?,
        );

        coeur.lier(alix.clone(), "DOMESTIC_PARTNER".to_owned(), basile)?;

        let relations: Vec<(String, String)> = coeur
            .fiche(alix)?
            .relations
            .into_iter()
            .map(|r| (r.code, r.libelle))
            .collect();
        assert_eq!(
            relations,
            [("DOMESTIC_PARTNER".to_owned(), "Partenaire".to_owned())]
        );
        Ok(())
    }

    // [utest->req~restauration-complete~1]
    #[test]
    fn une_restauration_remplace_tout_et_survit_a_la_reouverture() -> Essai {
        let (base, copie) = (Base::new(), Base::new());
        let coeur = Coeur::ouvrir(base.chemin())?;
        fiche_nommee(&coeur, "Alix")?;
        coeur.copier_base(copie.chemin())?;
        fiche_nommee(&coeur, "Basile")?;

        assert_eq!(apercu_base(copie.chemin())?.fiches, 1);
        coeur.restaurer_base(copie.chemin(), Vec::new())?;

        let noms = |c: &Coeur| -> Result<Vec<String>, ErreurFfi> {
            Ok(c.fiches()?.into_iter().map(|f| f.nom).collect())
        };
        assert_eq!(noms(&coeur)?, ["Alix"]);
        drop(coeur);
        assert_eq!(noms(&*Coeur::ouvrir(base.chemin())?)?, ["Alix"]);
        Ok(())
    }

    // [utest->req~restauration-sur-un-autre-appareil~1]
    #[test]
    fn une_sim_lue_sur_un_autre_telephone_ne_change_aucune_fiche_restauree() -> Essai {
        let entree = |nom: &str, numero: &str| ContactLuFfi {
            uid: "sim-1-3".to_owned(),
            valeurs: [(ChampFfi::NomAffiche, nom), (ChampFfi::Telephone, numero)]
                .map(|(champ, texte)| ValeurLueFfi {
                    champ,
                    texte: texte.to_owned(),
                    types: Vec::new(),
                })
                .into(),
            dates: Vec::new(),
            relations: Vec::new(),
        };
        let (base, copie) = (Base::new(), Base::new());
        let coeur = Coeur::ouvrir(base.chemin())?;
        let sim = coeur.ajouter_source_import("SIM".to_owned())?;
        coeur.importer(sim.clone(), vec![entree("Alix", "+33600000001")])?;
        coeur.copier_base(copie.chemin())?;

        coeur.restaurer_base(copie.chemin(), vec![sim.clone()])?;
        coeur.importer(sim, vec![entree("Basile", "+33600000002")])?;

        let mut noms: Vec<String> = coeur.fiches()?.into_iter().map(|f| f.nom).collect();
        noms.sort();
        assert_eq!(noms, ["Alix", "Basile"]);
        Ok(())
    }

    // [utest->req~restauration-complete~1]
    #[test]
    fn une_copie_refusee_laisse_le_referentiel_tel_quel() -> Essai {
        let (base, copie) = (Base::new(), Base::new());
        let coeur = Coeur::ouvrir(base.chemin())?;
        fiche_nommee(&coeur, "Alix")?;
        std::fs::write(&copie.0, b"pas une base")?;

        assert!(coeur.restaurer_base(copie.chemin(), Vec::new()).is_err());

        assert_eq!(coeur.fiches()?.len(), 1);
        Ok(())
    }

    #[test]
    fn une_relation_se_presente_par_le_nom_de_la_fiche_liee_et_survit_a_la_reouverture() -> Essai {
        let base = Base::new();
        let (eric, camille) = {
            let coeur = Coeur::ouvrir(base.chemin())?;
            let (eric, camille) = (
                fiche_nommee(&coeur, "Eric")?,
                fiche_nommee(&coeur, "Camille")?,
            );
            coeur.designer_moi(Some(eric.clone()))?;
            coeur.lier(eric.clone(), "Conjoint".to_owned(), camille.clone())?;
            (eric, camille)
        };

        let coeur = Coeur::ouvrir(base.chemin())?;

        let fiche = coeur.fiche(eric)?;
        let relations: Vec<(String, String)> = fiche
            .relations
            .into_iter()
            .map(|r| (r.code, r.nom))
            .collect();
        let proches: Vec<String> = coeur.proches()?.into_iter().map(|p| p.id).collect();
        assert_eq!(
            (relations, fiche.est_moi, proches),
            (
                vec![("conjoint".to_owned(), "Camille".to_owned())],
                true,
                vec![camille]
            )
        );
        Ok(())
    }

    // [utest->req~fiche-moi~1]
    #[test]
    fn la_fiche_moi_se_resume_tant_qu_elle_est_designee() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let eric = fiche_nommee(&coeur, "Eric")?;
        let avant = coeur.moi()?;
        coeur.designer_moi(Some(eric))?;
        let designee = coeur.moi()?.map(|f| f.nom);
        coeur.designer_moi(None)?;

        assert_eq!(
            (avant, designee, coeur.moi()?),
            (None, Some("Eric".to_owned()), None)
        );
        Ok(())
    }

    // [utest->req~ajout-en-lecture-seule~1]
    #[test]
    fn une_source_s_ajoute_en_lecture_seule_ou_dans_les_deux_sens_au_choix() -> Essai {
        let base = Base::new();
        {
            let coeur = Coeur::ouvrir(base.chemin())?;
            coeur.ajouter_source("Murena".to_owned(), false, true)?;
            coeur.ajouter_source("Nextcloud".to_owned(), false, false)?;
        }

        let relues: BTreeMap<_, _> = Coeur::ouvrir(base.chemin())?
            .sources()?
            .into_iter()
            .map(|s| (s.nom, s.reglages.direction))
            .collect();

        let attendues = [
            ("Murena".to_owned(), DirectionFfi::LectureSeule),
            ("Nextcloud".to_owned(), DirectionFfi::Bidirectionnelle),
        ];
        assert_eq!(relues, BTreeMap::from(attendues));
        Ok(())
    }

    // [utest->req~reglages-par-source~1]
    #[test]
    fn les_reglages_d_une_source_survivent_a_la_reouverture() -> Essai {
        let base = Base::new();
        let reglages = ReglagesFfi {
            direction: DirectionFfi::LectureSeule,
            fait_foi: true,
            suppressions: SuppressionsFfi::Ignorer,
            conflits: ConflitsFfi::AutoriteGagne,
        };
        {
            let coeur = Coeur::ouvrir(base.chemin())?;
            let id = coeur.ajouter_source("Nextcloud".to_owned(), false, false)?;
            coeur.regler_source(id, reglages, vec![ChampFfi::Telephone])?;
        }

        let relus: Vec<_> = Coeur::ouvrir(base.chemin())?
            .sources()?
            .into_iter()
            .map(|s| (s.reglages, s.champs_autorite))
            .collect();

        assert_eq!(relus, [(reglages, vec![ChampFfi::Telephone])]);
        Ok(())
    }

    // [utest->req~source-de-reference-unique~2]
    #[test]
    fn une_seconde_source_de_reference_est_refusee_en_nommant_la_premiere() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let a = coeur.ajouter_source("Murena".to_owned(), false, false)?;
        let b = coeur.ajouter_source("Nextcloud".to_owned(), false, false)?;
        let reference = ReglagesFfi {
            direction: DirectionFfi::Bidirectionnelle,
            fait_foi: true,
            suppressions: SuppressionsFfi::Demander,
            conflits: ConflitsFfi::Demander,
        };
        coeur.regler_source(a, reference, Vec::new())?;

        let refus = coeur.regler_source(b, reference, Vec::new());

        assert!(matches!(refus, Err(ErreurFfi::Refuse(m)) if m.contains("Murena")));
        Ok(())
    }

    #[test]
    fn le_filtre_retient_les_fiches_rangees_dans_un_sous_groupe() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let (alix, basile) = (
            fiche_nommee(&coeur, "Alix")?,
            fiche_nommee(&coeur, "Basile")?,
        );
        coeur.ranger(alix.clone(), vec!["Famille/Cousins".to_owned()])?;
        coeur.ranger(basile, vec!["Voisins".to_owned()])?;

        let retenues: Vec<String> = coeur
            .fiches_filtrees(FiltreFfi {
                groupes: vec!["Famille".to_owned()],
                intersection: false,
                sous_groupes: true,
                recherche: String::new(),
                canal: None,
            })?
            .into_iter()
            .map(|f| f.id)
            .collect();

        assert_eq!(retenues, [alix]);
        Ok(())
    }

    #[test]
    fn une_fete_proposee_puis_acceptee_n_est_plus_proposee() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let eric = fiche_nommee(&coeur, "Éric")?;
        let proposee = coeur.fetes_proposees(eric.clone())?;

        for jour in &proposee {
            coeur.ajouter_date(eric.clone(), "fete".to_owned(), jour.clone())?;
        }

        let fetes: Vec<String> = coeur
            .fiche(eric.clone())?
            .dates
            .into_iter()
            .map(|d| d.texte)
            .collect();
        assert_eq!(
            (proposee, fetes, coeur.fetes_proposees(eric)?),
            (
                vec!["--05-18".to_owned()],
                vec!["--05-18".to_owned()],
                Vec::new()
            )
        );
        Ok(())
    }

    #[test]
    fn le_canal_prefere_perso_vaut_pour_le_pro_et_se_marque_sur_la_fiche() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let camille = fiche_nommee(&coeur, "Camille")?;
        coeur.modifier_fiche(
            camille.clone(),
            ChampFfi::Telephone,
            vec!["+33639980000".to_owned()],
        )?;
        coeur.declarer_canal(
            camille.clone(),
            "Signal".to_owned(),
            "+33639980000".to_owned(),
        )?;
        coeur.classer_canaux(
            camille.clone(),
            false,
            vec!["signal:+33639980000".to_owned()],
        )?;

        let fiche = coeur.fiche(camille)?;
        // Le classement pro reste vide : emprunté au perso, il ne s'y fige pas.
        assert_eq!(
            (fiche.classement_pro.len(), fiche.classement_perso.len()),
            (0, 1)
        );
        let preferes: Vec<(String, bool, bool)> = fiche
            .canaux
            .into_iter()
            .filter(|c| c.prefere_pro || c.prefere_perso)
            .map(|c| (c.cle, c.prefere_pro, c.prefere_perso))
            .collect();

        assert_eq!(preferes, [("signal:+33639980000".to_owned(), true, true)]);
        Ok(())
    }

    // [utest->req~recuperation-a-la-demande~1]
    // [utest->req~lancement-recuperation~1]
    #[test]
    fn les_demandes_se_comptent_par_adresse_et_par_profil() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let id = fiche_nommee(&coeur, "Alix")?;
        coeur.modifier_fiche(
            id.clone(),
            ChampFfi::Email,
            vec!["alix@exemple.org".to_owned(), "a@exemple.org".to_owned()],
        )?;
        coeur.modifier_fiche(
            id.clone(),
            ChampFfi::Url,
            vec!["https://github.com/alix".to_owned()],
        )?;
        let demandes = |services: &[&str]| {
            let services = services.iter().map(|s| (*s).to_owned()).collect();
            coeur.demandes_photos(vec![id.clone()], services)
        };

        assert_eq!(demandes(&[])?.nombre, 0);
        assert_eq!(
            demandes(&["gravatar", "github", "gitlab"])?,
            DemandesFfi {
                // Une par adresse électronique, le profil puis l'image pour le compte.
                nombre: 4,
                hotes: vec!["github.com".to_owned(), "gravatar.com".to_owned()],
            }
        );
        Ok(())
    }

    // [utest->req~photos-candidates~1]
    #[test]
    fn la_photo_retenue_se_retrouve_a_la_reouverture() -> Essai {
        let base = Base::new();
        let jpeg = vec![0xFF, 0xD8, 0xFF, 1];
        let coeur = Coeur::ouvrir(base.chemin())?;
        let id = coeur.enregistrer_fiche(None, saisie_complete())?;
        let photo = coeur.ajouter_photo(id.clone(), jpeg.clone(), "Galerie".to_owned(), true)?;
        drop(coeur);

        let relu = Coeur::ouvrir(base.chemin())?;

        assert_eq!(relu.fiche(id.clone())?.photo, Some(photo.clone()));
        assert_eq!(relu.photos_retenues()?.get(&id), Some(&photo));
        assert_eq!(relu.image_photo(id, photo)?, Some(jpeg));
        Ok(())
    }

    /// Saisie d'un nom, d'un numéro professionnel et d'un groupe.
    fn saisie_complete() -> SaisieFicheFfi {
        let champ = |champ, texte: &str, types: &[&str]| ChampSaisiFfi {
            champ,
            initiales: Vec::new(),
            valeurs: vec![ValeurSaisieFfi {
                texte: texte.to_owned(),
                types: types.iter().map(|t| (*t).to_owned()).collect(),
            }],
        };
        SaisieFicheFfi {
            champs: vec![
                champ(ChampFfi::NomAffiche, "Camille Exemple", &[]),
                champ(ChampFfi::Telephone, "+33639980000", &["work"]),
            ],
            groupes_ajoutes: vec!["Travail".to_owned()],
            ..SaisieFicheFfi::default()
        }
    }

    // [utest->req~edition-par-blocs~1]
    #[test]
    fn une_saisie_cree_une_fiche_avec_ses_types_et_ses_groupes() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;

        let id = coeur.enregistrer_fiche(None, saisie_complete())?;

        let fiche = Coeur::ouvrir(base.chemin())?.fiche(id)?;
        let types: Vec<String> = fiche
            .champs
            .into_iter()
            .filter(|c| c.champ == ChampFfi::Telephone)
            .flat_map(|c| c.valeurs)
            .flat_map(|v| v.types)
            .collect();
        assert_eq!(
            (fiche.nom.as_str(), types, fiche.groupes),
            (
                "Camille Exemple",
                vec!["work".to_owned()],
                vec!["Travail".to_owned()]
            )
        );
        Ok(())
    }

    // [utest->req~edition-par-blocs~1]
    #[test]
    fn une_saisie_garde_ce_qu_une_synchronisation_a_ajoute_entre_temps() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let id = coeur.enregistrer_fiche(None, saisie_complete())?;
        let valeur = |texte: &str, types: &[&str]| ValeurSaisieFfi {
            texte: texte.to_owned(),
            types: types.iter().map(|t| (*t).to_owned()).collect(),
        };
        let ouverte = vec![valeur("+33639980000", &["work"])];
        coeur.modifier_fiche(
            id.clone(),
            ChampFfi::Telephone,
            vec!["+33639980000".to_owned(), "+33639980001".to_owned()],
        )?;

        coeur.enregistrer_fiche(
            Some(id.clone()),
            SaisieFicheFfi {
                champs: vec![ChampSaisiFfi {
                    champ: ChampFfi::Telephone,
                    initiales: ouverte,
                    valeurs: vec![valeur("+33639980000", &["cell"])],
                }],
                ..SaisieFicheFfi::default()
            },
        )?;

        let telephones: Vec<(String, Vec<String>)> = coeur
            .fiche(id)?
            .champs
            .into_iter()
            .filter(|c| c.champ == ChampFfi::Telephone)
            .flat_map(|c| c.valeurs)
            .map(|v| (v.texte, v.types))
            .collect();
        assert_eq!(
            telephones,
            [
                ("+33639980000".to_owned(), vec!["cell".to_owned()]),
                ("+33639980001".to_owned(), Vec::new())
            ]
        );
        Ok(())
    }

    // [utest->req~tri-sur-plusieurs-champs~1]
    #[test]
    fn une_fiche_dit_ses_reperes_de_tri() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let id = fiche_nommee(&coeur, "Alix Zola")?;
        for (champ, valeur) in [
            (ChampFfi::NomStructure, "Zola;Alix;;;"),
            (ChampFfi::Organisation, "Garage du Port;Atelier"),
        ] {
            coeur.modifier_fiche(id.clone(), champ, vec![valeur.to_owned()])?;
        }
        coeur.ranger(id.clone(), vec!["Club/Chorale".to_owned()])?;

        assert_eq!(
            coeur.reperes_de_tri()?,
            [RepereTriFfi {
                fiche_id: id,
                famille: "Zola".to_owned(),
                prenom: "Alix".to_owned(),
                societe: "Garage du Port".to_owned(),
                groupes: vec!["Club/Chorale".to_owned()],
                categories: Vec::new(),
            }]
        );
        Ok(())
    }

    // [utest->req~ordre-des-noms~1]
    #[test]
    fn l_affichage_et_le_tri_des_noms_se_reglent_separement() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        for (prenom, famille) in [("Alix", "Zola"), ("Basile", "Aubry")] {
            let id = fiche_nommee(&coeur, &format!("{prenom} {famille}"))?;
            let structure = format!("{famille};{prenom};;;");
            coeur.modifier_fiche(id, ChampFfi::NomStructure, vec![structure])?;
        }
        let noms = |affichage, tri, casse| -> Result<Vec<String>, ErreurFfi> {
            coeur.regler_noms(affichage, tri, casse)?;
            Ok(coeur.fiches()?.into_iter().map(|f| f.nom).collect())
        };

        assert_eq!(
            noms(
                OrdreNomFfi::PrenomNom,
                OrdreNomFfi::NomPrenom,
                CasseNomFfi::Saisie
            )?,
            ["Basile Aubry", "Alix Zola"]
        );
        assert_eq!(
            noms(
                OrdreNomFfi::NomPrenom,
                OrdreNomFfi::PrenomNom,
                CasseNomFfi::Majuscules
            )?,
            ["ZOLA ALIX", "AUBRY BASILE"]
        );
        let publies: Vec<String> = coeur
            .fiches_completes()?
            .into_iter()
            .map(|f| f.nom)
            .collect();
        assert!(publies.contains(&"Alix Zola".to_owned()));
        Ok(())
    }

    // [utest->req~choix-des-champs-partages~1]
    #[test]
    fn une_carte_partagee_ne_porte_que_les_valeurs_retenues() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let id = fiche_nommee(&coeur, "Alix")?;
        let numeros = ["+33639980000", "+33639980001"].map(str::to_owned);
        coeur.modifier_fiche(id.clone(), ChampFfi::Telephone, numeros.to_vec())?;
        for (code, date) in [("naissance", "1970-04-01"), ("mariage", "2001-06-02")] {
            coeur.ajouter_date(id.clone(), code.to_owned(), date.to_owned())?;
        }
        let retenu = ValeurRetenueFfi {
            champ: ChampFfi::Telephone,
            texte: numeros[1].clone(),
        };
        let dates: Vec<DateRetenueFfi> = coeur
            .fiche(id.clone())?
            .dates
            .into_iter()
            .map(|d| DateRetenueFfi {
                code: d.code,
                texte: d.texte,
            })
            .collect();
        let porte = |dates: &[DateRetenueFfi]| -> Result<[bool; 4], ErreurFfi> {
            let carte = coeur.carte_a_partager(id.clone(), vec![retenu.clone()], dates.to_vec())?;
            Ok([&numeros[0], &numeros[1], "04-01", "06-02"]
                .map(|v: &str| carte.contains(v) || carte.contains(&v.replace('-', ""))))
        };

        assert_eq!(porte(&[])?, [false, true, false, false]);
        let mariage: Vec<_> = dates.iter().skip(1).cloned().collect();
        assert_eq!(porte(&mariage)?, [false, true, false, true]);
        assert_eq!(porte(&dates)?, [false, true, true, true]);
        assert_eq!(
            coeur
                .fiche(id)?
                .champs
                .iter()
                .map(|c| c.valeurs.len())
                .max(),
            Some(2)
        );
        Ok(())
    }

    // [utest->req~partage-d-un-contact~1]
    // [utest->req~code-qr-d-un-contact~1]
    #[test]
    fn une_carte_partagee_tait_ce_qui_est_au_proprietaire() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let id = fiche_nommee(&coeur, "Alix")?;
        let amie = fiche_nommee(&coeur, "Basile")?;
        coeur.modifier_fiche(
            id.clone(),
            ChampFfi::Telephone,
            vec!["+33639980000".to_owned()],
        )?;
        coeur.modifier_fiche(id.clone(), ChampFfi::Note, vec!["code 1234".to_owned()])?;
        coeur.ranger(id.clone(), vec!["Travail".to_owned()])?;
        coeur.lier(id.clone(), "ami".to_owned(), amie)?;

        let numero = ValeurRetenueFfi {
            champ: ChampFfi::Telephone,
            texte: "+33639980000".to_owned(),
        };
        let carte = coeur.carte_a_partager(id, vec![numero], Vec::new())?;

        assert_eq!(
            carte,
            "BEGIN:VCARD\r\nVERSION:3.0\r\nFN:Alix\r\nTEL:+33639980000\r\nN:;Alix;;;\r\nEND:VCARD\r\n"
        );
        Ok(())
    }

    // [utest->req~edition-par-blocs~1]
    #[test]
    fn une_saisie_refusee_en_chemin_ne_laisse_aucune_trace() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let saisie = SaisieFicheFfi {
            dates_ajoutees: vec![DateSaisieFfi {
                code: "naissance".to_owned(),
                texte: "31/02/1980".to_owned(),
            }],
            ..saisie_complete()
        };

        let refus = coeur.enregistrer_fiche(None, saisie);

        assert!(matches!(refus, Err(ErreurFfi::Refuse(_))), "{refus:?}");
        assert_eq!(coeur.fiches()?, []);
        Ok(())
    }

    #[test]
    fn une_relation_ne_se_saisit_pas_comme_un_champ() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let id = coeur.creer_fiche()?;

        let refus = coeur.modifier_fiche(id, ChampFfi::Relation, vec!["ami;x".to_owned()]);

        assert!(matches!(refus, Err(ErreurFfi::Refuse(_))), "{refus:?}");
        Ok(())
    }

    #[test]
    fn les_types_proposes_comptent_un_personnalise_avec_son_inverse() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        coeur.declarer_inverse("Parrain".to_owned(), "Filleul".to_owned())?;

        let parrain = coeur
            .types_relation()?
            .into_iter()
            .find(|t| t.libelle == "Parrain")
            .ok_or("type Parrain attendu")?;

        assert_eq!(
            (parrain.inverse.as_deref(), parrain.predefini),
            (Some("Filleul"), false)
        );
        Ok(())
    }

    #[test]
    fn une_fiche_modifiee_se_retrouve_a_la_reouverture() -> Essai {
        let base = Base::new();
        let id = {
            let coeur = Coeur::ouvrir(base.chemin())?;
            let id = coeur.creer_fiche()?;
            coeur.modifier_fiche(
                id.clone(),
                ChampFfi::NomAffiche,
                vec!["Camille Exemple".to_owned()],
            )?;
            id
        };

        let relue = Coeur::ouvrir(base.chemin())?.fiche(id)?;

        assert_eq!(relue.nom, "Camille Exemple");
        Ok(())
    }

    #[test]
    fn une_valeur_saisie_vient_de_omnicontacts() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let id = coeur.creer_fiche()?;
        coeur.modifier_fiche(
            id.clone(),
            ChampFfi::Email,
            vec!["a@example.org".to_owned()],
        )?;

        let origines: Vec<String> = coeur
            .fiche(id)?
            .champs
            .into_iter()
            .flat_map(|c| c.valeurs)
            .map(|v| v.origine)
            .collect();

        assert_eq!(origines, ["OmniContacts"]);
        Ok(())
    }

    #[test]
    fn deux_valeurs_pour_un_champ_unique_sont_refusees() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let id = coeur.creer_fiche()?;

        let refus = coeur.modifier_fiche(
            id,
            ChampFfi::NomAffiche,
            vec!["Un".to_owned(), "Deux".to_owned()],
        );

        assert!(matches!(refus, Err(ErreurFfi::Refuse(_))), "{refus:?}");
        Ok(())
    }

    #[test]
    fn une_fiche_inconnue_est_introuvable() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;

        let refus = coeur.fiche("pas-un-identifiant".to_owned());

        assert!(matches!(refus, Err(ErreurFfi::Introuvable(_))), "{refus:?}");
        Ok(())
    }

    /// Source d'un contact importé ; rend le cœur et les identifiants de la
    /// source et de la fiche.
    fn source_d_un_contact(
        base: &Base,
    ) -> Result<(Arc<Coeur>, String, String), Box<dyn std::error::Error>> {
        let coeur = Coeur::ouvrir(base.chemin())?;
        let source = coeur.ajouter_source_import("Stockage local".to_owned())?;
        coeur.importer(
            source.clone(),
            vec![contact_local("l1", "Camille Exemple", "0639980001")],
        )?;
        let fiche = coeur
            .apercu_retrait(source.clone())?
            .contacts
            .first()
            .map(|c| c.id.clone())
            .ok_or("aucun contact annoncé")?;
        Ok((coeur, source, fiche))
    }

    // [utest->req~origines-en-icones~2]
    #[test]
    fn une_valeur_nomme_toutes_les_sources_qui_la_portent() -> Essai {
        let base = Base::new();
        let (coeur, _, fiche) = source_d_un_contact(&base)?;
        let autre = coeur.ajouter_source_import("Second compte".to_owned())?;
        coeur.importer(
            autre,
            vec![contact_local("s1", "Camille Exemple", "+33 6 39 98 00 01")],
        )?;

        let telephones: Vec<BTreeSet<String>> = coeur
            .fiche(fiche)?
            .champs
            .into_iter()
            .filter(|c| c.champ == ChampFfi::Telephone)
            .flat_map(|c| c.valeurs)
            .map(|v| v.sources.into_iter().collect())
            .collect();

        let attendues = ["Second compte", "Stockage local"].map(str::to_owned);
        assert_eq!(telephones, [BTreeSet::from(attendues)]);
        Ok(())
    }

    #[test]
    fn un_retrait_de_source_est_enregistre() -> Essai {
        let base = Base::new();
        let (coeur, source, fiche) = source_d_un_contact(&base)?;

        coeur.retirer_source(source, HashMap::from([(fiche, SortFfi::Garder)]))?;
        drop(coeur);

        let rouvert = Coeur::ouvrir(base.chemin())?;
        assert_eq!((rouvert.sources()?.len(), rouvert.fiches()?.len()), (0, 1));
        Ok(())
    }

    #[test]
    fn une_valeur_venue_d_une_source_retiree_le_dit() -> Essai {
        let base = Base::new();
        let (coeur, source, fiche) = source_d_un_contact(&base)?;

        coeur.retirer_source(source, HashMap::from([(fiche, SortFfi::Garder)]))?;

        let origines: BTreeSet<String> = coeur
            .fiches_completes()?
            .into_iter()
            .flat_map(|f| f.champs)
            .flat_map(|c| c.valeurs)
            .map(|v| v.origine)
            .collect();
        assert_eq!(origines, BTreeSet::from(["source retirée".to_owned()]));
        Ok(())
    }

    #[test]
    fn un_statut_401_demande_de_nouveaux_identifiants() {
        let erreur = erreur_lecture(ErreurCardDav::Statut {
            methode: "REPORT",
            code: 401,
        });

        assert!(matches!(erreur, ErreurFfi::Autorisation(_)), "{erreur:?}");
    }

    #[test]
    fn un_autre_statut_reste_un_echec_du_carnet() {
        let erreur = erreur_lecture(ErreurCardDav::Statut {
            methode: "REPORT",
            code: 503,
        });

        assert!(matches!(erreur, ErreurFfi::Carnet(_)), "{erreur:?}");
    }

    #[test]
    fn une_source_ajoutee_est_listee() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;

        let id = coeur.ajouter_source("Murena".to_owned(), false, false)?;

        assert_eq!(
            coeur.sources()?,
            [SourceFfi {
                id,
                nom: "Murena".to_owned(),
                vcard4: false,
                reglages: ReglagesFfi {
                    direction: DirectionFfi::Bidirectionnelle,
                    fait_foi: false,
                    suppressions: SuppressionsFfi::Demander,
                    conflits: ConflitsFfi::Demander,
                },
                champs_autorite: Vec::new(),
                partage: PartageFfi::Tout,
            }]
        );
        Ok(())
    }

    /// Contact local au nom et au téléphone donnés.
    fn contact_local(uid: &str, nom: &str, telephone: &str) -> ContactLuFfi {
        let valeur = |champ, texte: &str| ValeurLueFfi {
            champ,
            texte: texte.to_owned(),
            types: Vec::new(),
        };
        ContactLuFfi {
            uid: uid.to_owned(),
            valeurs: vec![
                valeur(ChampFfi::NomAffiche, nom),
                valeur(ChampFfi::Telephone, telephone),
            ],
            dates: vec![DateLueFfi {
                code: "naissance".to_owned(),
                texte: "--02-30".to_owned(),
            }],
            relations: Vec::new(),
        }
    }

    // [utest->req~import-stockage-local~1]
    #[test]
    fn un_import_rejoue_apres_reouverture_ne_cree_ni_ne_rattache_rien() -> Essai {
        let base = Base::new();
        let contacts = vec![
            contact_local("local-1", "Alice Martin", "0612345678"),
            contact_local("local-2", "Bruno Petit", "0698765432"),
        ];
        let premier = {
            let coeur = Coeur::ouvrir(base.chemin())?;
            let source = coeur.ajouter_source_import("Stockage local".to_owned())?;
            (source.clone(), coeur.importer(source, contacts.clone())?)
        };
        let coeur = Coeur::ouvrir(base.chemin())?;
        let second = coeur.importer(premier.0.clone(), contacts)?;
        assert_eq!(
            (premier.1, second, coeur.copies_liees(premier.0)?.len()),
            (
                ImportFfi {
                    creees: 2,
                    rattachees: 0,
                    decisions: 0,
                    illisibles: 2
                },
                ImportFfi {
                    creees: 0,
                    rattachees: 0,
                    decisions: 0,
                    illisibles: 2
                },
                2
            )
        );
        Ok(())
    }

    fn client_d_essai() -> ClientGoogleFfi {
        ClientGoogleFfi {
            identifiant: "123-abc".to_owned(),
            secret: None,
        }
    }

    // [utest->req~source-google~1]
    #[test]
    fn une_demande_google_revient_a_l_application_sans_montrer_son_verificateur() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let demande = coeur.google_demande(
            client_d_essai(),
            "http://127.0.0.1:9004".to_owned(),
            "alice@gmail.com".to_owned(),
            PorteeGoogleFfi::Contacts,
        )?;
        let debug = format!("{demande:?}");
        assert_eq!(
            (
                demande
                    .url
                    .contains("redirect_uri=http%3A%2F%2F127.0.0.1%3A9004"),
                debug.contains(&demande.verificateur)
            ),
            (true, false)
        );
        Ok(())
    }

    // [utest->req~source-google~1]
    #[test]
    fn une_adresse_google_invalide_laisse_le_referentiel_intact() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let source = coeur.ajouter_source("Google".to_owned(), false, false)?;
        let resultat = coeur.synchroniser_google(
            source,
            "pas-une-adresse".to_owned(),
            client_d_essai(),
            "1//renouv".to_owned(),
        );
        assert!(matches!(resultat, Err(ErreurFfi::Carnet(_))));
        assert!(coeur.fiches()?.is_empty());
        Ok(())
    }

    #[test]
    fn un_carnet_injoignable_laisse_le_referentiel_intact() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;
        let source = coeur.ajouter_source("Murena".to_owned(), false, false)?;

        let refus = coeur.synchroniser_carddav(
            source,
            "http://127.0.0.1:9/carnet/".to_owned(),
            "u".to_owned(),
            "p".to_owned(),
        );

        assert_eq!(
            (
                matches!(refus, Err(ErreurFfi::Carnet(_))),
                coeur.fiches()?.len()
            ),
            (true, 0)
        );
        Ok(())
    }

    #[test]
    fn un_referentiel_neuf_n_a_aucune_decision() -> Essai {
        let base = Base::new();
        let coeur = Coeur::ouvrir(base.chemin())?;

        assert_eq!(coeur.nombre_decisions()?, 0);
        Ok(())
    }
}
