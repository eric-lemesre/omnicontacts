//! Synchronisation du référentiel avec une source.
//!
//! Le moteur reçoit la liste complète des copies que porte la source, la
//! confronte au référentiel et rend les écritures à faire vers la source.
//! Il ne fait aucun appel réseau : le connecteur de la source lit les
//! copies avant, et applique les écritures après (lot 2). Tout ce qui ne se
//! tranche pas seul devient une décision, et le reste se poursuit : une
//! décision en attente ne suspend ni les autres champs, ni les autres
//! fiches.

use std::borrow::Cow;
use std::collections::{BTreeMap, BTreeSet};

use crate::champ::{Champ, Origine, Valeur};
use crate::cles;
use crate::decisions::{Nature, Versions};
use crate::doublons::{self, Certitude, Doublon};
use crate::fiche::{ErreurFiche, Fiche, Lien};
use crate::fusion::{Fusion, fusionner, fusionner_types};
use crate::identifiants::{DecisionId, FicheId, SourceId};
use crate::normalisation::{cle, cle_d_unicite};
use crate::photos::Album;
use crate::referentiel::Referentiel;
use crate::reglages::{Gagnant, Partage, Source, Suppressions};
use crate::temps::Horodatage;
use crate::vcard::{Annuaire, Carte, Memoire, lire};

/// Copie d'une fiche telle que la source la sert.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct CopieDistante {
    /// Identifiant de la copie dans la source (UID).
    pub uid: String,
    /// Étiquette de version de la copie, si la source en fournit (ETag).
    pub etag: Option<String>,
    /// Texte de la vCard.
    pub contenu: String,
}

/// Écriture à faire vers la source.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Ecriture {
    /// Créer ou remplacer la copie.
    Carte {
        /// Identifiant de la copie.
        uid: String,
        /// Texte de la vCard à écrire.
        contenu: String,
    },
    /// Supprimer la copie.
    Suppression {
        /// Identifiant de la copie.
        uid: String,
    },
}

/// Compte rendu d'une synchronisation.
#[derive(Debug, Clone, PartialEq, Eq, Default)]
pub struct Rapport {
    /// Écritures à faire vers la source, dans l'ordre.
    pub ecritures: Vec<Ecriture>,
    /// Décisions créées ou mises à jour.
    pub decisions: Vec<DecisionId>,
    /// Copies illisibles, laissées en l'état : identifiant et motif. Elles
    /// ne valent pas suppression.
    pub illisibles: Vec<(String, String)>,
    /// Clés publiques que la source porte et que leur fiche n'a pas, à lire par
    /// l'appelant : le cœur n'en connaît pas le format.
    pub cles: Vec<(FicheId, Vec<u8>)>,
    /// Lien de chaque copie écrite tel qu'il était avant l'écriture, pour
    /// l'annuler si la source la refuse.
    avant_ecriture: BTreeMap<String, (FicheId, Lien)>,
}

/// Erreur de synchronisation.
#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
pub enum ErreurSynchronisation {
    /// La source n'est pas configurée.
    #[error("source inconnue : {0}")]
    SourceInconnue(SourceId),
    /// Une fiche n'a pu recevoir les valeurs fusionnées.
    #[error(transparent)]
    Fiche(#[from] ErreurFiche),
}

/// Contexte d'une synchronisation : la source et ce que ses réglages
/// permettent.
struct Contexte {
    source: Source,
    lit: bool,
    ecrit: bool,
    gagnants: BTreeMap<Champ, Gagnant>,
    date: Horodatage,
    /// Désignation des fiches dans la source, pour les relations.
    annuaire: Annuaire,
    /// Pour une source d'import, les copies qu'elle porte aujourd'hui : une
    /// fiche liée à une autre peut se rattacher à une copie nouvelle.
    presentes: Option<BTreeSet<String>>,
}

impl Contexte {
    /// Vrai si la copie de ce lien a quitté une source d'import.
    fn a_quitte(&self, lien: &Lien) -> bool {
        !lien.a_restaurer
            && self
                .presentes
                .as_ref()
                .is_some_and(|p| !p.contains(&lien.uid))
    }

    /// Ce que la source reçoit de la fiche de ce lien.
    fn partage<'a>(&'a self, lien: &'a Lien) -> &'a Partage {
        lien.partage.as_ref().unwrap_or(&self.source.partage)
    }
}

impl Referentiel {
    /// Synchronise le référentiel avec une source, d'après la liste complète
    /// des copies qu'elle porte.
    ///
    /// Une copie liée à une fiche se fusionne champ par champ ; une copie
    /// inconnue s'importe, en passant par la détection des doublons ; une
    /// fiche dont la copie a disparu est traitée selon le réglage des
    /// suppressions de la source. Une copie illisible est laissée en l'état
    /// et signalée.
    ///
    /// # Errors
    ///
    /// [`ErreurSynchronisation::SourceInconnue`] si la source n'est pas
    /// configurée.
    // [impl->req~synchronisation-non-bloquante~1]
    pub fn synchroniser(
        &mut self,
        source: SourceId,
        copies: &[CopieDistante],
        date: Horodatage,
    ) -> Result<Rapport, ErreurSynchronisation> {
        let contexte = self.contexte(source, date)?;
        self.synchroniser_en(contexte, copies)
    }

    /// Lit la source sans rien préparer pour elle, même si ses réglages
    /// permettent d'y écrire : ce que la fiche a de neuf reste à envoyer.
    pub(crate) fn relire(
        &mut self,
        source: SourceId,
        copies: &[CopieDistante],
        date: Horodatage,
    ) -> Result<Rapport, ErreurSynchronisation> {
        let mut contexte = self.contexte(source, date)?;
        contexte.ecrit = false;
        self.synchroniser_en(contexte, copies)
    }

    fn synchroniser_en(
        &mut self,
        mut contexte: Contexte,
        copies: &[CopieDistante],
    ) -> Result<Rapport, ErreurSynchronisation> {
        let source = contexte.source.id;
        if contexte.source.reglages.suppressions == Suppressions::Ignorer {
            contexte.presentes = Some(copies.iter().map(|c| c.uid.clone()).collect());
        }
        let mut rapport = Rapport::default();

        let programmees: Vec<String> = self
            .suppressions_en_attente(source)
            .map(str::to_owned)
            .collect();
        if contexte.ecrit {
            for uid in &programmees {
                self.a_supprimer.remove(&(source, uid.clone()));
                rapport
                    .ecritures
                    .push(Ecriture::Suppression { uid: uid.clone() });
            }
        }

        let liees: BTreeMap<String, FicheId> = self
            .fiches
            .values()
            .filter_map(|f| f.lien(source).map(|l| (l.uid.clone(), f.id())))
            .collect();
        let mut vues = BTreeSet::new();
        for copie in copies {
            vues.insert(copie.uid.clone());
            if programmees.contains(&copie.uid)
                || self.ignorees.contains(&(source, copie.uid.clone()))
            {
                continue;
            }
            let carte = match lire(&copie.contenu)
                .map(Vec::into_iter)
                .map(|mut c| c.next())
            {
                Ok(Some(carte)) => carte,
                Ok(None) => {
                    rapport
                        .illisibles
                        .push((copie.uid.clone(), "aucune vCard".to_owned()));
                    continue;
                }
                Err(erreur) => {
                    rapport
                        .illisibles
                        .push((copie.uid.clone(), erreur.to_string()));
                    continue;
                }
            };
            match liees.get(&copie.uid) {
                Some(fiche) => {
                    self.fusionner_copie(*fiche, copie, &carte, &contexte, &mut rapport)?
                }
                None if contexte.lit => self.importer(copie, &carte, &contexte, &mut rapport)?,
                None => {}
            }
        }

        for (uid, fiche) in liees {
            // Une fiche à créer a pu se rattacher, pendant l'import, à son
            // doublon déjà présent : son ancienne copie n'a rien à écrire.
            let encore_liee = self
                .fiche(fiche)
                .and_then(|f| f.lien(source))
                .is_some_and(|l| l.uid == uid);
            // Une fiche affectée à la source y a peut-être déjà sa copie : la
            // créer avant la décision laisserait un doublon sur le serveur.
            let en_doute =
                self.fiche(fiche)
                    .and_then(|f| f.lien(source))
                    .is_some_and(Lien::est_a_creer) && self.ouvertes().any(|d| {
                    d.source == source
                        && matches!(d.nature, Nature::DoublonProbable { autre } if autre == fiche)
                });
            if encore_liee && !en_doute && !vues.contains(&uid) {
                self.traiter_disparition(fiche, &contexte, &mut rapport);
            }
        }
        Ok(rapport)
    }

    /// Enregistre l'étiquette de version qu'a rendue la source après une
    /// écriture.
    pub fn confirmer_ecriture(&mut self, source: SourceId, uid: &str, etag: Option<String>) {
        if let Some(lien) = self
            .fiches
            .values_mut()
            .filter_map(|f| f.lien_mut(source))
            .find(|l| l.uid == uid)
        {
            lien.etag = etag;
        }
    }

    /// Retient l'identifiant que la source a donné à une copie qu'elle vient
    /// de créer.
    // [impl->req~ecriture-vers-les-comptes~1]
    pub fn renommer_copie(&mut self, source: SourceId, ancien: &str, nouveau: &str) {
        if let Some(lien) = self
            .toutes_mut()
            .filter_map(|f| f.lien_mut(source))
            .find(|l| l.uid == ancien)
        {
            nouveau.clone_into(&mut lien.uid);
        }
    }

    /// Annule une écriture que la source a refusée ou n'a pu recevoir : le
    /// lien de la copie redevient ce qu'il était avant la synchronisation.
    /// Le référentiel garde ses valeurs ; la synchronisation suivante
    /// retrouvera l'écart et le fusionnera de nouveau, sans rien perdre.
    /// Sans effet si la source a été retirée entre-temps.
    pub fn annuler_ecriture(&mut self, rapport: &Rapport, uid: &str) {
        if let Some((fiche, lien)) = rapport.avant_ecriture.get(uid)
            && self.sources.source(lien.source).is_some()
            && let Some(fiche) = self.toutes_mut().find(|f| f.id() == *fiche)
        {
            fiche.lier(lien.clone());
        }
    }

    /// Reprogramme une suppression que la source n'a pu recevoir : elle
    /// repartira à la synchronisation suivante. Sans effet si la source a été
    /// retirée ou la fiche restaurée entre-temps.
    pub fn reprogrammer_suppression(&mut self, source: SourceId, uid: &str) {
        let vivante = self
            .fiches
            .values()
            .any(|f| f.lien(source).is_some_and(|l| l.uid == uid));
        if self.sources.source(source).is_some() && !vivante {
            self.a_supprimer.insert((source, uid.to_owned()));
        }
    }

    fn contexte(
        &self,
        source: SourceId,
        date: Horodatage,
    ) -> Result<Contexte, ErreurSynchronisation> {
        let reglee = self
            .sources
            .source(source)
            .cloned()
            .ok_or(ErreurSynchronisation::SourceInconnue(source))?;
        Ok(Contexte {
            source: reglee,
            lit: self.sources.lit_depuis(source),
            ecrit: self.sources.ecrit_vers(source),
            gagnants: Champ::TOUS
                .into_iter()
                .map(|champ| (champ, self.sources.gagnant(source, champ)))
                .collect(),
            date,
            annuaire: self.annuaire(source),
            presentes: None,
        })
    }

    /// Annuaire des fiches pour une source : nom affiché de chacune, et UID
    /// de sa copie dans la source.
    pub(crate) fn annuaire(&self, source: SourceId) -> Annuaire {
        let mut annuaire = Annuaire::new();
        for fiche in self.fiches.values() {
            annuaire.ajouter(
                fiche.id(),
                fiche
                    .valeurs(Champ::NomAffiche)
                    .first()
                    .map(|v| v.texte.as_str()),
                fiche.lien(source).map(|l| l.uid.as_str()),
            );
        }
        annuaire
    }

    /// Fusionne la copie d'une fiche liée, champ par champ.
    // [impl->req~divergence-soumise-a-decision~1]
    // [impl->req~reglages-par-source~1]
    fn fusionner_copie(
        &mut self,
        id: FicheId,
        copie: &CopieDistante,
        carte: &Carte,
        contexte: &Contexte,
        rapport: &mut Rapport,
    ) -> Result<(), ErreurSynchronisation> {
        let source = contexte.source.id;
        let Some(fiche) = self.fiches.get_mut(&id) else {
            return Ok(());
        };
        let Some(lien) = fiche.lien(source).cloned() else {
            return Ok(());
        };
        let recues = carte.valeurs_avec(source, contexte.date, &contexte.annuaire, &lien.memoire);
        // [impl->req~partage-par-contact~1]
        let partage = contexte.partage(&lien);
        let ecrit = contexte.ecrit && !partage.est_vide();
        // [impl->req~photo-poussee-redimensionnee~1]
        let photo = self
            .albums
            .get(&id)
            .and_then(Album::retenue)
            .filter(|p| *partage == Partage::Tout && lien.photo != Some(p.id));
        let cles = cles::accorder(
            self.cles.get(&id).map_or(&[], Vec::as_slice),
            if contexte.lit {
                carte.cles()
            } else {
                Vec::new()
            },
            &lien.cles,
            ecrit && *partage == Partage::Tout,
        );
        let mut a_ecrire = lien.a_restaurer
            || photo.is_some()
            || !(cles.a_ajouter.is_empty() && cles.a_retirer.is_empty());
        // Dernière carte connue de la source, relue au premier besoin.
        let mut connues = None;
        let mut base = BTreeMap::new();
        let mut divergences = Vec::new();
        let mut en_attente = Vec::new();
        let mut accords = Vec::new();
        for champ in Champ::TOUS {
            let portees_par_elle = recues.get(&champ).map_or(&[][..], Vec::as_slice);
            let precedente = lien.base.get(&champ).map_or(&[][..], Vec::as_slice);
            let accord = accorder(
                champ,
                fiche.valeurs(champ),
                portees_par_elle,
                precedente,
                source,
            );
            let (recu, precedente) = accord
                .as_ref()
                .map_or((portees_par_elle, precedente), |(r, p)| (&**r, &**p));
            let (referentiel, hors_source) = portees(champ, fiche.valeurs(champ), recu, contexte);
            let gagnant = contexte
                .gagnants
                .get(&champ)
                .copied()
                .unwrap_or(Gagnant::Personne);
            let fusion = if contexte.lit {
                fusionner(champ, &referentiel, recu, precedente, gagnant)
            } else {
                recouvrir(champ, &referentiel, recu)
            };
            let envoye = ecrit && partage.contient(champ);
            let mut nouvelle_base = fusion.base;
            if fusion.ecrire_source {
                if envoye {
                    a_ecrire = true;
                } else {
                    // Rien n'est écrit vers la source : la base retient ce
                    // qu'elle porte, pour ne pas confondre la valeur du
                    // référentiel avec une modification de la source.
                    nouvelle_base = textes(recu);
                }
            }
            if accord.is_some() && !fusion.ecrire_source {
                // Seule la répartition des mots diffère : la source garde la
                // sienne, même si un autre champ s'y écrit.
                nouvelle_base = textes(portees_par_elle);
                en_attente.push((champ, portees_par_elle.to_vec()));
            }
            if fusion.divergence {
                if envoye {
                    en_attente.push((champ, [recu, &hors_source].concat()));
                }
                divergences.push((
                    champ,
                    Versions {
                        referentiel: textes(&referentiel),
                        source: textes(recu),
                        base: precedente.to_vec(),
                    },
                ));
            } else {
                accords.push(champ);
            }
            if !envoye {
                // Un champ que la source ne reçoit pas s'y écrit tel qu'elle
                // le porte.
                en_attente.push((champ, recu.to_vec()));
            }
            let mut valeurs = fusion.referentiel;
            if !fusion.divergence && champ.porte_des_types() {
                let connues = connues.get_or_insert_with(|| {
                    // Sans base, la copie n'a jamais été synchronisée : sa
                    // carte vient d'être reçue et ne prouve aucun changement.
                    let carte = lien.carte.as_deref().filter(|_| !lien.base.is_empty());
                    valeurs_de(carte, contexte, &lien.memoire)
                });
                let connues = connues.get(&champ).map_or(&[][..], Vec::as_slice);
                let types_a_ecrire =
                    fusionner_types(champ, &mut valeurs, recu, connues, gagnant, contexte.lit);
                a_ecrire |= envoye && types_a_ecrire;
            }
            valeurs.extend(hors_source);
            fiche.definir(champ, valeurs)?;
            if !nouvelle_base.is_empty() {
                base.insert(champ, nouvelle_base);
            }
        }
        let mut photo_ecrite = None;
        let contenu = if a_ecrire && ecrit {
            // Un champ qui attend une décision s'écrit tel que la source le
            // porte : la carte part entière, et la valeur du référentiel
            // recouvrirait sinon celle que l'utilisateur peut encore choisir.
            let mut a_rendre = Cow::Borrowed(&*fiche);
            for (champ, valeurs) in en_attente {
                a_rendre.to_mut().definir(champ, valeurs)?;
            }
            let contenu = Carte::reecrire_avec(
                Some(carte),
                contexte.source.version,
                &copie.uid,
                &a_rendre,
                &contexte.annuaire,
                &lien.memoire,
            )
            .avec_photo(photo.map(|p| &*p.octets))
            .avec_cles(&cles.a_ajouter, &cles.a_retirer)
            .ecrire();
            photo_ecrite = photo.map(|p| p.id);
            rapport.ecritures.push(Ecriture::Carte {
                uid: copie.uid.clone(),
                contenu: contenu.clone(),
            });
            rapport
                .avant_ecriture
                .insert(copie.uid.clone(), (id, lien.clone()));
            contenu
        } else {
            copie.contenu.clone()
        };
        let memoire = memoire_de(&contenu, &contexte.annuaire, &lien.memoire);
        if let Some(lien) = fiche.lien_mut(source) {
            lien.base = base;
            lien.memoire = memoire;
            lien.carte = Some(contenu);
            lien.etag.clone_from(&copie.etag);
            lien.a_restaurer = false;
            lien.photo = photo_ecrite.or(lien.photo);
            lien.cles = cles.base;
        }
        rapport
            .cles
            .extend(cles.a_lire.into_iter().map(|c| (id, c)));
        for (champ, versions) in divergences {
            let decision = self.soumettre(
                Nature::Divergence { champ },
                id,
                source,
                versions,
                contexte.date,
            );
            rapport.decisions.push(decision);
        }
        for champ in accords {
            self.clore_sans_objet(Nature::Divergence { champ }, id, source);
        }
        Ok(())
    }

    /// Importe une copie inconnue : nouvelle fiche, ou rattachement à son
    /// doublon certain ; un doublon probable donne une nouvelle fiche et une
    /// décision.
    // [impl->req~traitement-des-doublons~1]
    fn importer(
        &mut self,
        copie: &CopieDistante,
        carte: &Carte,
        contexte: &Contexte,
        rapport: &mut Rapport,
    ) -> Result<(), ErreurSynchronisation> {
        let source = contexte.source.id;
        let mut importee = Fiche::nouvelle();
        for (champ, valeurs) in
            carte.valeurs_avec(source, contexte.date, &contexte.annuaire, &Memoire::new())
        {
            importee.definir(champ, valeurs)?;
        }
        let mut lien = Lien::new(source, copie.uid.clone());
        lien.memoire = carte.memoire(&contexte.annuaire, &Memoire::new());
        lien.etag.clone_from(&copie.etag);
        lien.carte = Some(copie.contenu.clone());
        let doublon = self
            .deja_importee(&importee, contexte)
            .or_else(|| self.designee(&copie.uid, source))
            .map(|fiche| Doublon {
                fiche,
                certitude: Certitude::Certain,
            })
            .or_else(|| {
                doublons::detecter(
                    &importee,
                    self.fiches.values().filter(|f| {
                        f.lien(source)
                            .is_none_or(|l| l.est_a_creer() || contexte.a_quitte(l))
                    }),
                )
            });
        match doublon {
            Some(doublon) if doublon.certitude == Certitude::Certain => {
                // Rattachée sans base : la fusion réunit ce que chacune porte,
                // et soumet ce qui diverge.
                if let Some(existante) = self.fiches.get_mut(&doublon.fiche) {
                    // Le même contact sous un identifiant neuf garde sa base :
                    // seul ce qui a changé depuis se fusionne.
                    if let Some(ancien) = existante.lien(source).filter(|l| contexte.a_quitte(l)) {
                        lien = Lien {
                            uid: lien.uid,
                            ..ancien.clone()
                        };
                    }
                    existante.lier(lien);
                }
                self.fusionner_copie(doublon.fiche, copie, carte, contexte, rapport)?;
            }
            Some(doublon) => {
                lien.base = valeurs_en_textes(&importee);
                importee.lier(lien);
                let versions = Versions {
                    referentiel: self
                        .fiche(doublon.fiche)
                        .map(|f| f.textes(Champ::NomAffiche))
                        .unwrap_or_default(),
                    source: importee.textes(Champ::NomAffiche),
                    base: Vec::new(),
                };
                let id = self.ajouter(importee);
                rapport
                    .cles
                    .extend(carte.cles().into_iter().map(|c| (id, c)));
                let decision = self.soumettre(
                    Nature::DoublonProbable {
                        autre: doublon.fiche,
                    },
                    id,
                    source,
                    versions,
                    contexte.date,
                );
                rapport.decisions.push(decision);
            }
            None => {
                lien.base = valeurs_en_textes(&importee);
                importee.lier(lien);
                let id = self.ajouter(importee);
                rapport
                    .cles
                    .extend(carte.cles().into_iter().map(|c| (id, c)));
            }
        }
        Ok(())
    }

    /// Fiche que l'identifiant de la copie désigne : l'application l'avait
    /// écrite dans un fichier.
    // [impl->req~import-d-un-fichier-vcard~1]
    fn designee(&self, uid: &str, source: SourceId) -> Option<FicheId> {
        let id = uid.strip_prefix("urn:uuid:").unwrap_or(uid).parse().ok()?;
        let fiche = self.fiche(id)?;
        fiche.lien(source).is_none().then_some(id)
    }

    /// Fiche dont la copie a quitté la source et portait exactement ce
    /// contenu : le même contact, à qui la source a donné un identifiant
    /// neuf (compte retiré puis rajouté, resynchronisation complète).
    // [impl->req~comptes-du-telephone~2]
    fn deja_importee(&self, importee: &Fiche, contexte: &Contexte) -> Option<FicheId> {
        contexte.presentes.as_ref()?;
        let contenu = valeurs_en_textes(importee);
        // Une relation se lit selon les fiches connues ce jour-là.
        let hors_relations = |(champ, _): &(&Champ, &Vec<String>)| **champ != Champ::Relation;
        self.fiches
            .values()
            .find(|f| {
                f.lien(contexte.source.id).is_some_and(|l| {
                    contexte.a_quitte(l)
                        && !l.base.is_empty()
                        && l.base
                            .iter()
                            .filter(hors_relations)
                            .eq(contenu.iter().filter(hors_relations))
                })
            })
            .map(Fiche::id)
    }

    /// Traite une fiche liée dont la copie a disparu de la source.
    // [impl->req~suppression-sans-destruction~1]
    // [impl->req~issues-suppression-detectee~1]
    fn traiter_disparition(&mut self, id: FicheId, contexte: &Contexte, rapport: &mut Rapport) {
        let source = contexte.source.id;
        let Some(fiche) = self.fiches.get_mut(&id) else {
            return;
        };
        let Some(lien) = fiche.lien(source).cloned() else {
            return;
        };
        // Restauration demandée, ou source en écriture seule : la copie est
        // réécrite, à partir de la dernière connue pour garder ses
        // propriétés non interprétées.
        if lien.a_restaurer || !contexte.lit {
            let partage = contexte.partage(&lien);
            if contexte.ecrit && !partage.est_vide() {
                let entiere = *partage == Partage::Tout;
                let photo = self
                    .albums
                    .get(&id)
                    .and_then(Album::retenue)
                    .filter(|_| entiere);
                let mut a_rendre = Cow::Borrowed(&*fiche);
                for champ in Champ::TOUS {
                    if !partage.contient(champ) {
                        a_rendre.to_mut().vider(champ);
                    }
                }
                let siennes = self.cles.get(&id).filter(|_| entiere);
                let cles = cles::accorder(
                    siennes.map_or(&[], Vec::as_slice),
                    Vec::new(),
                    &BTreeSet::new(),
                    entiere,
                );
                let precedente = lien
                    .carte
                    .as_deref()
                    // Elle peut porter ce qui n'est pas partagé.
                    .filter(|_| entiere)
                    .and_then(|texte| lire(texte).ok())
                    .and_then(|cartes| cartes.into_iter().next());
                let contenu = Carte::reecrire_avec(
                    precedente.as_ref(),
                    contexte.source.version,
                    &lien.uid,
                    &a_rendre,
                    &contexte.annuaire,
                    &lien.memoire,
                )
                .avec_photo(photo.map(|p| &*p.octets))
                .avec_cles(&cles.a_ajouter, &[])
                .ecrire();
                rapport.ecritures.push(Ecriture::Carte {
                    uid: lien.uid.clone(),
                    contenu: contenu.clone(),
                });
                rapport
                    .avant_ecriture
                    .insert(lien.uid.clone(), (id, lien.clone()));
                let mut base = valeurs_en_textes(&a_rendre);
                let memoire = memoire_de(&contenu, &contexte.annuaire, &lien.memoire);
                retenir_portees(&mut base, &memoire);
                if let Some(lien) = fiche.lien_mut(source) {
                    lien.carte = Some(contenu);
                    lien.memoire = memoire;
                    lien.base = base;
                    lien.etag = None;
                    lien.a_restaurer = false;
                    lien.photo = photo.map(|p| p.id).or(lien.photo);
                    lien.cles = cles.base;
                }
            }
            return;
        }
        match contexte.source.reglages.suppressions {
            Suppressions::Demander => {
                let versions = Versions {
                    referentiel: fiche.textes(Champ::NomAffiche),
                    source: Vec::new(),
                    base: lien
                        .base
                        .get(&Champ::NomAffiche)
                        .cloned()
                        .unwrap_or_default(),
                };
                let decision =
                    self.soumettre(Nature::Suppression, id, source, versions, contexte.date);
                rapport.decisions.push(decision);
            }
            Suppressions::Propager => self.propager_suppression(id, source, contexte.date),
            Suppressions::Ignorer => {
                fiche.detacher(source);
            }
        }
    }
}

/// Source en écriture seule : le référentiel recouvre ce qu'elle porte.
fn recouvrir(champ: Champ, referentiel: &[Valeur], source: &[Valeur]) -> Fusion {
    let cles = |valeurs: &[Valeur]| -> BTreeSet<String> {
        valeurs.iter().map(|v| cle(champ, &v.texte)).collect()
    };
    Fusion {
        referentiel: referentiel.to_vec(),
        ecrire_source: cles(referentiel) != cles(source),
        base: textes(referentiel),
        divergence: false,
    }
}

/// Valeurs du référentiel que la fusion confronte à la source, et celles
/// qu'elle laisse de côté. Seules les relations peuvent être laissées de
/// côté : celles que la source ne peut porter (ADR-0011) restent au seul
/// référentiel, sans que la source soit réputée les avoir retirées.
// [impl->req~synchronisation-relations~1]
fn portees(
    champ: Champ,
    valeurs: &[Valeur],
    recu: &[Valeur],
    contexte: &Contexte,
) -> (Vec<Valeur>, Vec<Valeur>) {
    if champ != Champ::Relation {
        return (valeurs.to_vec(), Vec::new());
    }
    valeurs.iter().cloned().partition(|v| {
        recu.iter().any(|r| r.texte == v.texte)
            || contexte
                .annuaire
                .peut_porter(&v.texte, contexte.source.version)
    })
}

/// Adresses reçues et base, dites comme la fiche les tient d'une autre source
/// quand ce sont les mêmes mots ; rien si toutes s'y lisent déjà ainsi.
///
/// Une adresse saisie dans l'application n'est pas alignée : sa répartition
/// est voulue, et part vers la source.
// [impl->req~adresse-unique-par-fiche~1]
fn accorder(
    champ: Champ,
    tenues: &[Valeur],
    recu: &[Valeur],
    base: &[String],
    source: SourceId,
) -> Option<(Vec<Valeur>, Vec<String>)> {
    if champ != Champ::Adresse {
        return None;
    }
    let d_ailleurs = |texte: &str| {
        let mots = cle_d_unicite(champ, texte);
        tenues
            .iter()
            .filter(|v| matches!(v.provenance.origine, Origine::Source(s) if s != source))
            .find(|v| cle_d_unicite(champ, &v.texte) == mots)
            .filter(|v| cle(champ, &v.texte) != cle(champ, texte))
            .map(|v| v.texte.clone())
    };
    let recu_accorde: Vec<Option<String>> = recu.iter().map(|v| d_ailleurs(&v.texte)).collect();
    let base_accordee: Vec<Option<String>> = base.iter().map(|t| d_ailleurs(t)).collect();
    if recu_accorde
        .iter()
        .chain(&base_accordee)
        .all(Option::is_none)
    {
        return None;
    }
    let recu = recu
        .iter()
        .zip(recu_accorde)
        .map(|(v, texte)| Valeur {
            texte: texte.unwrap_or_else(|| v.texte.clone()),
            ..v.clone()
        })
        .collect();
    let base = base
        .iter()
        .zip(base_accordee)
        .map(|(t, texte)| texte.unwrap_or_else(|| t.clone()))
        .collect();
    Some((recu, base))
}

/// Valeurs d'une carte connue de la source ; aucune si elle manque.
fn valeurs_de(
    carte: Option<&str>,
    contexte: &Contexte,
    memoire: &Memoire,
) -> BTreeMap<Champ, Vec<Valeur>> {
    carte
        .and_then(|texte| lire(texte).ok())
        .and_then(|cartes| cartes.into_iter().next())
        .map(|carte| {
            carte.valeurs_avec(
                contexte.source.id,
                contexte.date,
                &contexte.annuaire,
                memoire,
            )
        })
        .unwrap_or_default()
}

/// Mémoire des relations d'une carte écrite ou reçue.
fn memoire_de(contenu: &str, annuaire: &Annuaire, precedente: &Memoire) -> Memoire {
    lire(contenu)
        .ok()
        .and_then(|cartes| cartes.into_iter().next())
        .map(|carte| carte.memoire(annuaire, precedente))
        .unwrap_or_default()
}

/// Ne garde dans la base que les relations que porte la copie.
fn retenir_portees(base: &mut BTreeMap<Champ, Vec<String>>, memoire: &Memoire) {
    if let Some(relations) = base.get_mut(&Champ::Relation) {
        relations.retain(|texte| memoire.values().any(|m| m == texte));
        if relations.is_empty() {
            base.remove(&Champ::Relation);
        }
    }
}

fn textes(valeurs: &[Valeur]) -> Vec<String> {
    valeurs.iter().map(|v| v.texte.clone()).collect()
}

/// Textes de tous les champs renseignés d'une fiche : la base d'une copie
/// qui porte exactement ces valeurs.
fn valeurs_en_textes(fiche: &Fiche) -> BTreeMap<Champ, Vec<String>> {
    fiche
        .champs()
        .map(|(champ, valeurs)| (champ, textes(valeurs)))
        .collect()
}

#[cfg(test)]
mod tests;
