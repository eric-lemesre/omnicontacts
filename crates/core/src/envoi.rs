//! Envoi des fiches vers les comptes du téléphone (ADR-0027).
//!
//! Un compte du téléphone ne reçoit pas une vCard entière : ses contacts
//! portent des lignes que le cœur ne connaît pas. Le moteur prépare la carte
//! voulue, et ce module n'en rend que les différences avec le contact lu,
//! valeur par valeur ; tout le reste du contact demeure intact.

use crate::champ::{Champ, Valeur};
use crate::dates::{Date, DateDeFiche, TypeDate};
use crate::fiche::Lien;
use crate::identifiants::{FicheId, SourceId};
use crate::import::{ContactLu, ValeurLue};
use crate::normalisation::cle;
use crate::referentiel::Referentiel;
use crate::reglages::{Direction, ErreurReglage, Partage, Suppressions};
use crate::synchronisation::{CopieDistante, Ecriture, ErreurSynchronisation, Rapport};
use crate::temps::Horodatage;
use crate::vcard::lire;
use std::collections::{BTreeMap, BTreeSet};

/// Changement d'une valeur d'un contact. Une date du champ `Dates` s'écrit
/// `code;date`.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Changement {
    /// Valeur à ajouter.
    Ajouter(ValeurLue),
    /// Valeur à remplacer, telle qu'elle a été lue, et la nouvelle.
    Remplacer {
        /// Valeur lue.
        avant: ValeurLue,
        /// Valeur voulue.
        apres: ValeurLue,
    },
    /// Valeur à retirer, telle qu'elle a été lue.
    Retirer(ValeurLue),
}

/// Geste à faire sur un contact du compte.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Geste {
    /// Créer le contact, avec ces valeurs.
    Creer(Vec<ValeurLue>),
    /// Changer ces seules valeurs.
    Modifier(Vec<Changement>),
    /// Supprimer le contact.
    Supprimer,
}

/// Écriture d'un contact du compte.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct EcritureContact {
    /// Identifiant du contact dans la source.
    pub uid: String,
    /// Geste à faire.
    pub geste: Geste,
}

/// Ce que ferait l'écriture d'un compte, sans rien changer.
#[derive(Debug, Clone, PartialEq, Eq, Default)]
pub struct ApercuEnvoi {
    /// Contacts à créer.
    pub crees: usize,
    /// Contacts à supprimer.
    pub supprimes: usize,
    /// Fiches des contacts à modifier.
    pub modifies: Vec<FicheId>,
    /// Nombre de contacts touchés, par champ.
    pub champs: BTreeMap<Champ, usize>,
}

/// Erreur de réglage d'une fiche dans une source.
#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
pub enum ErreurPartage {
    /// La fiche n'existe pas.
    #[error("fiche inconnue : {0}")]
    FicheInconnue(FicheId),
    /// La fiche n'est pas liée à cette source.
    #[error("cette fiche n'est pas liée à la source {0}")]
    NonLiee(SourceId),
    /// La fiche est déjà liée à cette source.
    #[error("cette fiche est déjà liée à la source {0}")]
    DejaLiee(SourceId),
    /// La source n'est pas écrite.
    #[error("l'écriture n'est pas allumée pour la source {0}")]
    LectureSeule(SourceId),
}

/// Valeurs lisibles d'une carte, par champ.
fn valeurs(contenu: &str, source: SourceId) -> BTreeMap<Champ, Vec<Valeur>> {
    lire(contenu)
        .ok()
        .and_then(|cartes| cartes.into_iter().next())
        .map(|carte| carte.valeurs(source, Horodatage::depuis_millis(0)))
        .unwrap_or_default()
}

fn lue(champ: Champ, valeur: &Valeur) -> ValeurLue {
    ValeurLue {
        champ,
        texte: valeur.texte.clone(),
        types: valeur.types.clone(),
    }
}

/// Valeur telle que le compte l'a donnée, pour qu'il y retrouve sa ligne.
fn d_origine(contact: &ContactLu, champ: Champ, valeur: &Valeur) -> ValeurLue {
    let k = cle(champ, &valeur.texte);
    let mut origine = lue(champ, valeur);
    let texte = match champ {
        Champ::Anniversaire | Champ::Dates => {
            contact.dates.iter().find_map(|(type_date, texte)| {
                let date = Date::lire(texte)?;
                match (champ, type_date) {
                    (Champ::Anniversaire, TypeDate::Naissance) => Some(texte.clone()),
                    (Champ::Dates, TypeDate::Naissance) | (Champ::Anniversaire, _) => None,
                    _ => {
                        let datee = DateDeFiche {
                            type_date: type_date.clone(),
                            date,
                        };
                        let code = &datee.texte()[..datee.texte().rfind(';')? + 1];
                        (cle(champ, &datee.texte()) == k).then(|| format!("{code}{texte}"))
                    }
                }
            })
        }
        _ => {
            let semblables = || {
                contact
                    .valeurs
                    .iter()
                    .filter(|v| v.champ == champ && cle(champ, v.texte.trim()) == k)
            };
            semblables()
                .find(|v| v.texte.trim() == valeur.texte)
                .or_else(|| semblables().next())
                .map(|v| v.texte.clone())
        }
    };
    if let Some(texte) = texte {
        origine.texte = texte;
    }
    origine
}

fn memes_types(a: &Valeur, b: &Valeur) -> bool {
    let ensemble =
        |v: &Valeur| -> BTreeSet<String> { v.types.iter().map(|t| t.to_lowercase()).collect() };
    ensemble(a) == ensemble(b)
}

/// Différences entre le contact lu et la carte voulue. Un numéro que le
/// compte porte sous deux écritures les garde toutes deux.
fn changements(contact: &ContactLu, voulue: &str, source: SourceId) -> Vec<Changement> {
    let avant = valeurs(&contact.copie().0.contenu, source);
    let apres = valeurs(voulue, source);
    let mut changements = Vec::new();
    for champ in Champ::TOUS {
        if champ == Champ::Relation {
            continue;
        }
        let anciennes = avant.get(&champ).map_or(&[][..], Vec::as_slice);
        let nouvelles = apres.get(&champ).map_or(&[][..], Vec::as_slice);
        let k = |v: &Valeur| cle(champ, &v.texte);
        let mut retirees = anciennes
            .iter()
            .filter(|a| nouvelles.iter().all(|n| k(n) != k(a)))
            .map(|a| d_origine(contact, champ, a));
        for nouvelle in nouvelles {
            let connues: Vec<&Valeur> = anciennes.iter().filter(|a| k(a) == k(nouvelle)).collect();
            if connues.is_empty() {
                let apres = lue(champ, nouvelle);
                // Une valeur unique se remplace, sur sa propre ligne.
                let remplacee = if champ.est_multivalue() {
                    None
                } else {
                    retirees.next()
                };
                changements.push(match remplacee {
                    Some(avant) => Changement::Remplacer { avant, apres },
                    None => Changement::Ajouter(apres),
                });
            } else if champ.porte_des_types()
                && connues.iter().all(|a| !memes_types(a, nouvelle))
                && let Some(connue) = connues.first()
            {
                let avant = d_origine(contact, champ, connue);
                let apres = ValeurLue {
                    texte: avant.texte.clone(),
                    ..lue(champ, nouvelle)
                };
                changements.push(Changement::Remplacer { avant, apres });
            }
        }
        changements.extend(retirees.map(Changement::Retirer));
    }
    changements
}

impl Referentiel {
    /// Allume ou éteint l'écriture vers un compte du téléphone. Allumée,
    /// elle ne vaut d'abord pour aucun contact : l'utilisateur les désigne
    /// un à un, ou choisit ensuite les champs partagés pour tous.
    ///
    /// # Errors
    ///
    /// [`ErreurReglage::SourceInconnue`].
    // [impl->req~ecriture-vers-les-comptes~1]
    pub fn ecrire_vers_le_compte(
        &mut self,
        source: SourceId,
        allumee: bool,
    ) -> Result<(), ErreurReglage> {
        let mut reglages = self
            .sources
            .source(source)
            .ok_or(ErreurReglage::SourceInconnue(source))?
            .reglages;
        reglages.direction = if allumee {
            Direction::Bidirectionnelle
        } else {
            Direction::LectureSeule
        };
        reglages.suppressions = Suppressions::Ignorer;
        self.sources.regler(source, reglages)?;
        self.sources.partager(source, Partage::rien())
    }

    /// Ramène le partage d'un compte à ce qu'il sait porter : une relation
    /// tenue pour envoyée, puis absente à la relecture, serait perdue ici.
    fn borner_partages(&mut self, source: SourceId) {
        let borner = |partage: &Partage| match partage {
            Partage::Tout => Partage::des_comptes(),
            Partage::Champs(champs) => Partage::Champs(
                champs
                    .iter()
                    .copied()
                    .filter(|champ| *champ != Champ::Relation)
                    .collect(),
            ),
        };
        if let Some(partage) = self.sources.source(source).map(|s| borner(&s.partage)) {
            // La source vient d'être lue : elle existe.
            let _ = self.sources.partager(source, partage);
        }
        for lien in self.toutes_mut().filter_map(|f| f.lien_mut(source)) {
            lien.partage = lien.partage.as_ref().map(borner);
        }
    }

    /// Relit un compte du téléphone, puis prépare ce qu'il doit recevoir. Le
    /// rapport rendu sert à [`Self::reporter_envoi`] ; tant que celui-ci n'a
    /// pas eu lieu, le référentiel ne s'enregistre pas.
    ///
    /// # Errors
    ///
    /// [`ErreurSynchronisation::SourceInconnue`].
    // [impl->req~ecriture-vers-les-comptes~1]
    pub fn preparer_envoi(
        &mut self,
        source: SourceId,
        contacts: &[ContactLu],
        date: Horodatage,
    ) -> Result<(Rapport, Vec<EcritureContact>), ErreurSynchronisation> {
        self.borner_partages(source);
        let relus = self.importer_contacts(source, contacts, date)?;
        let copies: Vec<CopieDistante> = contacts.iter().map(|c| c.copie().0).collect();
        let mut rapport = self.synchroniser(source, &copies, date)?;
        rapport.decisions.extend(relus.rapport.decisions);
        let par_uid: BTreeMap<&str, &ContactLu> =
            contacts.iter().map(|c| (c.uid.as_str(), c)).collect();
        let ecritures = rapport
            .ecritures
            .iter()
            .filter_map(|ecriture| {
                let (uid, geste) = match ecriture {
                    // Déjà absent du compte : rien à supprimer.
                    Ecriture::Suppression { uid } => {
                        par_uid.get(uid.as_str())?;
                        (uid, Geste::Supprimer)
                    }
                    Ecriture::Carte { uid, contenu } => {
                        let geste = match par_uid.get(uid.as_str()) {
                            Some(contact) => Geste::Modifier(changements(contact, contenu, source)),
                            None => Geste::Creer(
                                valeurs(contenu, source)
                                    .iter()
                                    .filter(|(champ, _)| **champ != Champ::Relation)
                                    .flat_map(|(champ, v)| v.iter().map(|v| lue(*champ, v)))
                                    .collect(),
                            ),
                        };
                        (uid, geste)
                    }
                };
                let vide = matches!(&geste, Geste::Modifier(c) if c.is_empty());
                (!vide).then(|| EcritureContact {
                    uid: uid.clone(),
                    geste,
                })
            })
            .collect();
        Ok((rapport, ecritures))
    }

    /// Reporte l'issue d'une écriture : l'identifiant que le compte donne au
    /// contact, ou `None` s'il l'a refusée. Une écriture refusée repart à la
    /// synchronisation suivante.
    // [impl->req~ecriture-vers-les-comptes~1]
    pub fn reporter_envoi(
        &mut self,
        source: SourceId,
        rapport: &Rapport,
        ecriture: &EcritureContact,
        issue: Option<&str>,
    ) {
        match (&ecriture.geste, issue) {
            (Geste::Creer(_), Some(uid)) => self.renommer_copie(source, &ecriture.uid, uid),
            (_, Some(_)) => {}
            (Geste::Supprimer, None) => self.reprogrammer_suppression(source, &ecriture.uid),
            (_, None) => self.annuler_ecriture(rapport, &ecriture.uid),
        }
    }

    /// Ce que ferait l'écriture d'un compte allumée avec ce partage par
    /// défaut, sans rien changer.
    ///
    /// # Errors
    ///
    /// [`ErreurSynchronisation::SourceInconnue`].
    // [impl->req~ecriture-vers-les-comptes~1]
    pub fn apercu_envoi(
        &self,
        source: SourceId,
        contacts: &[ContactLu],
        partage: Partage,
        date: Horodatage,
    ) -> Result<ApercuEnvoi, ErreurSynchronisation> {
        let mut essai = self.clone();
        essai
            .ecrire_vers_le_compte(source, true)
            .and_then(|()| essai.sources.partager(source, partage))
            .map_err(|_| ErreurSynchronisation::SourceInconnue(source))?;
        let (_, ecritures) = essai.preparer_envoi(source, contacts, date)?;
        let fiches: BTreeMap<&str, FicheId> = essai
            .fiches()
            .filter_map(|f| f.lien(source).map(|l| (l.uid.as_str(), f.id())))
            .collect();
        let mut apercu = ApercuEnvoi::default();
        for ecriture in &ecritures {
            let touches: BTreeSet<Champ> = match &ecriture.geste {
                Geste::Supprimer => {
                    apercu.supprimes += 1;
                    continue;
                }
                Geste::Creer(_) => {
                    apercu.crees += 1;
                    continue;
                }
                Geste::Modifier(changements) => {
                    apercu.modifies.extend(fiches.get(ecriture.uid.as_str()));
                    changements
                        .iter()
                        .map(|c| match c {
                            Changement::Ajouter(v) | Changement::Retirer(v) => v.champ,
                            Changement::Remplacer { apres, .. } => apres.champ,
                        })
                        .collect()
                }
            };
            for champ in touches {
                *apercu.champs.entry(champ).or_default() += 1;
            }
        }
        Ok(apercu)
    }

    /// Règle ce qu'une source reçoit d'une fiche ; `None` : le partage par
    /// défaut de la source.
    ///
    /// # Errors
    ///
    /// [`ErreurPartage`] si la fiche est inconnue, ou n'y est pas liée.
    // [impl->req~partage-par-contact~1]
    pub fn partager_fiche(
        &mut self,
        fiche: FicheId,
        source: SourceId,
        partage: Option<Partage>,
    ) -> Result<(), ErreurPartage> {
        self.fiches
            .get_mut(&fiche)
            .ok_or(ErreurPartage::FicheInconnue(fiche))?
            .lien_mut(source)
            .ok_or(ErreurPartage::NonLiee(source))?
            .partage = partage;
        Ok(())
    }

    /// Ajoute une fiche à une source : elle y sera créée à la prochaine
    /// synchronisation.
    ///
    /// # Errors
    ///
    /// [`ErreurPartage`] si la fiche est inconnue ou déjà liée, ou si la
    /// source n'est pas écrite.
    // [impl->req~partage-par-contact~1]
    pub fn ajouter_a_la_source(
        &mut self,
        fiche: FicheId,
        source: SourceId,
    ) -> Result<(), ErreurPartage> {
        if !self.sources.ecrit_vers(source) {
            return Err(ErreurPartage::LectureSeule(source));
        }
        let partage = self.sources.partage_d_ajout(source);
        let fiche = self
            .fiches
            .get_mut(&fiche)
            .ok_or(ErreurPartage::FicheInconnue(fiche))?;
        if fiche.lien(source).is_some() {
            return Err(ErreurPartage::DejaLiee(source));
        }
        // Un identifiant neuf : l'ancienne copie peut être encore à supprimer.
        let mut lien = Lien::new(source, format!("nouveau-{}", FicheId::nouveau()));
        lien.a_restaurer = true;
        lien.partage = partage;
        fiche.lier(lien);
        Ok(())
    }

    /// Ajoute à une source celles de ces fiches qui n'y sont pas, et rend
    /// leur nombre. Une fiche disparue entre-temps est passée.
    ///
    /// # Errors
    ///
    /// [`ErreurPartage::LectureSeule`] si la source n'est pas écrite ; rien
    /// ne change alors.
    // [impl->req~copie-en-masse~1]
    pub fn copier_vers_la_source(
        &mut self,
        fiches: &BTreeSet<FicheId>,
        source: SourceId,
    ) -> Result<usize, ErreurPartage> {
        if !self.sources.ecrit_vers(source) {
            return Err(ErreurPartage::LectureSeule(source));
        }
        let absentes: Vec<FicheId> = fiches
            .iter()
            .copied()
            .filter(|id| self.fiche(*id).is_some_and(|f| f.lien(source).is_none()))
            .collect();
        for fiche in &absentes {
            self.ajouter_a_la_source(*fiche, source)?;
        }
        Ok(absentes.len())
    }

    /// Fiches qu'aucune autre source ne porte.
    // [impl->req~copie-en-masse~1]
    pub fn seulement_dans(&self, source: SourceId) -> impl Iterator<Item = FicheId> + '_ {
        self.fiches().filter_map(move |f| {
            let mut liens = f.liens();
            let seul = liens.next()?.source == source && liens.next().is_none();
            seul.then(|| f.id())
        })
    }

    /// Retire une fiche d'une source, où sa copie sera supprimée à la
    /// prochaine synchronisation ; la fiche et ses autres copies demeurent.
    ///
    /// # Errors
    ///
    /// [`ErreurPartage`] si la fiche est inconnue ou non liée, ou si la
    /// source n'est pas écrite.
    // [impl->req~partage-par-contact~1]
    pub fn retirer_de_la_source(
        &mut self,
        fiche: FicheId,
        source: SourceId,
    ) -> Result<(), ErreurPartage> {
        if !self.sources.ecrit_vers(source) {
            return Err(ErreurPartage::LectureSeule(source));
        }
        let lien = self
            .fiches
            .get_mut(&fiche)
            .ok_or(ErreurPartage::FicheInconnue(fiche))?
            .detacher(source)
            .ok_or(ErreurPartage::NonLiee(source))?;
        if !lien.est_a_creer() {
            self.a_supprimer.insert((source, lien.uid));
        }
        for decision in self
            .decisions
            .iter_mut()
            .filter(|d| d.est_ouverte() && d.source == source && d.fiche == fiche)
        {
            decision.statut = crate::decisions::Statut::Resolue;
        }
        Ok(())
    }
}

#[cfg(test)]
mod tests;
