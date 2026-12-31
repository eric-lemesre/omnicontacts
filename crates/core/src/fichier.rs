//! Export de tous les contacts dans un fichier vCard, et import d'un tel
//! fichier (ADR-0030).

use std::collections::{BTreeMap, BTreeSet};

use crate::canaux::{Contexte, TypeCanal};
use crate::champ::Champ;
use crate::identifiants::{FicheId, SourceId};
use crate::notes::NoteDatee;
use crate::rappels::Rappel;
use crate::recontacter::Cadence;
use crate::referentiel::Referentiel;
use crate::reglages::ErreurReglage;
use crate::suivi::Suivi;
use crate::synchronisation::{CopieDistante, ErreurSynchronisation};
use crate::temps::Horodatage;
use crate::vcard::{Annuaire, Carte, Copie, Version, lire, lire_fichier};

/// Résultat d'un import de fichier.
#[derive(Debug, Clone, PartialEq, Eq, Default)]
pub struct ImportFichier {
    /// Fiches créées.
    pub creees: usize,
    /// Fiches déjà présentes, complétées.
    pub rattachees: usize,
    /// Doublons et divergences soumis à l'utilisateur.
    pub decisions: usize,
    /// Cartes illisibles ou vides.
    pub illisibles: usize,
    /// Clés publiques trouvées, et leur fiche.
    pub cles: Vec<(FicheId, Vec<u8>)>,
}

/// Erreur d'un import de fichier.
#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
pub enum ErreurFichier {
    /// Rien ne s'y lit comme un contact.
    #[error("aucun contact dans ce fichier")]
    Vide,
    /// La source du fichier n'a pu être réglée.
    #[error(transparent)]
    Reglage(#[from] ErreurReglage),
    /// Le moteur a refusé une copie.
    #[error(transparent)]
    Synchronisation(#[from] ErreurSynchronisation),
}

/// Ce que l'application ajoute à une carte pour ses propres fichiers.
#[derive(Default)]
struct Annexes {
    canaux: Vec<(TypeCanal, String)>,
    notes: Vec<(String, String)>,
    pro: Vec<String>,
    perso: Vec<String>,
    suivi: Option<Suivi>,
    journal: Vec<NoteDatee>,
    photo: Option<Vec<u8>>,
}

impl Annexes {
    /// Retire d'une carte ce qui se range à part.
    fn retirer(carte: &mut Carte) -> Self {
        let mut annexes = Self::default();
        for (nom, composantes) in carte.retirer_propres() {
            match (nom.as_str(), composantes.as_slice()) {
                ("CANAL", [code, identifiant]) => annexes
                    .canaux
                    .push((TypeCanal::depuis_texte(code), identifiant.clone())),
                ("NOTE", [cle, note]) => annexes.notes.push((cle.clone(), note.clone())),
                ("PRO", cles) => annexes.pro = cles.to_vec(),
                ("PERSO", cles) => annexes.perso = cles.to_vec(),
                ("SUIVI", [favori, rappel, rythme, dernier, reporte_au]) => {
                    let suivi = annexes.suivi.get_or_insert_default();
                    suivi.favori = favori == "1";
                    suivi.rappel = Rappel::depuis_code(rappel).unwrap_or_default();
                    suivi.cadence = Cadence {
                        rythme: rythme.parse().ok().filter(|r| *r > 0),
                        dernier: dernier.parse().ok(),
                        reporte_au: reporte_au.parse().ok(),
                    };
                }
                ("JOURNAL", [jour, texte]) => {
                    annexes
                        .journal
                        .extend(jour.parse().ok().map(|jour| NoteDatee {
                            jour,
                            texte: texte.clone(),
                        }));
                }
                ("REPOS", [archivee, decedee]) => {
                    let suivi = annexes.suivi.get_or_insert_default();
                    suivi.archivee = archivee == "1";
                    suivi.decedee = decedee == "1";
                }
                _ => {}
            }
        }
        annexes.photo = carte.photo();
        annexes
    }
}

impl Referentiel {
    /// Texte vCard de ces fiches, entières. Les fiches absentes sont
    /// passées. `portraits` donne la photo que le téléphone montre d'une
    /// fiche, pour celles dont le référentiel n'en a pas.
    ///
    /// En 4.0, rien ne se perd à la relecture par l'application ; en 3.0, que
    /// lisent plus d'applications, un lien ne s'écrit que par un nom unique.
    // [impl->req~export-vcard-complet~1]
    #[must_use]
    pub fn exporter(
        &self,
        fiches: &[FicheId],
        version: Version,
        portraits: &BTreeMap<FicheId, Vec<u8>>,
    ) -> String {
        let mut annuaire = Annuaire::new();
        for fiche in self.fiches() {
            let nom = fiche.valeurs(Champ::NomAffiche).first();
            let uid = uid(fiche.id());
            annuaire.ajouter(fiche.id(), nom.map(|v| v.texte.as_str()), Some(&uid));
        }
        let mut annuaires: BTreeMap<SourceId, Annuaire> = BTreeMap::new();
        let mut texte = String::new();
        for id in fiches {
            let Some(fiche) = self.fiche(*id) else {
                continue;
            };
            let mut cartes = Vec::new();
            for lien in fiche.liens() {
                annuaires
                    .entry(lien.source)
                    .or_insert_with(|| self.annuaire(lien.source));
                let lue = lien.carte.as_deref().and_then(|c| lire(c).ok());
                if let Some(carte) = lue.and_then(|c| c.into_iter().next()) {
                    cartes.push((lien, carte));
                }
            }
            let copies: Vec<Copie<'_>> = cartes
                .iter()
                .filter_map(|(lien, carte)| {
                    Some(Copie {
                        carte,
                        annuaire: annuaires.get(&lien.source)?,
                        memoire: &lien.memoire,
                    })
                })
                .collect();
            let mut carte = Carte::complete(version, &uid(*id), fiche, &annuaire, &copies);
            let retenue = self.album(*id).and_then(|a| a.retenue());
            let portrait = match retenue {
                Some(photo) => Some(&*photo.octets),
                None if carte.photo().is_none() => portraits.get(id).map(Vec::as_slice),
                None => None,
            };
            carte = carte.avec_photo(portrait);
            for cle in self.cles_publiques(*id) {
                carte.ajouter_cle(&cle.octets);
            }
            self.ajouter_annexes(*id, &mut carte);
            texte.push_str(&carte.ecrire());
        }
        texte
    }

    /// Écrit ce que la vCard ne sait pas dire : messageries, notes et
    /// classements des moyens de contact, favori, rappels et rythme.
    fn ajouter_annexes(&self, id: FicheId, carte: &mut Carte) {
        if let Some(canaux) = self.canaux_de(id) {
            for canal in &canaux.declares {
                carte.ajouter_propre("CANAL", &[canal.type_canal.code(), &canal.identifiant]);
            }
            for (cle, note) in &canaux.notes {
                carte.ajouter_propre("NOTE", &[cle, note]);
            }
            for (nom, cles) in [("PRO", &canaux.pro), ("PERSO", &canaux.perso)] {
                if !cles.is_empty() {
                    let cles: Vec<&str> = cles.iter().map(String::as_str).collect();
                    carte.ajouter_propre(nom, &cles);
                }
            }
        }
        let suivi = self.suivi(id);
        if suivi != Suivi::default() {
            let nombre = |n: Option<i64>| n.map(|n| n.to_string()).unwrap_or_default();
            carte.ajouter_propre(
                "SUIVI",
                &[
                    if suivi.favori { "1" } else { "0" },
                    suivi.rappel.code(),
                    &nombre(suivi.cadence.rythme.map(i64::from)),
                    &nombre(suivi.cadence.dernier),
                    &nombre(suivi.cadence.reporte_au),
                ],
            );
        }
        if suivi.au_repos() {
            let oui = |vrai: bool| if vrai { "1" } else { "0" };
            carte.ajouter_propre("REPOS", &[oui(suivi.archivee), oui(suivi.decedee)]);
        }
        for note in self.notes_datees(id) {
            carte.ajouter_propre("JOURNAL", &[&note.jour.to_string(), &note.texte]);
        }
    }

    /// Importe un fichier vCard : ses contacts entrent comme ceux d'une source
    /// en lecture seule du nom du fichier, par la détection des doublons. Ce
    /// que les fiches portent déjà demeure.
    ///
    /// # Errors
    ///
    /// [`ErreurFichier::Vide`] si rien ne s'y lit ; les autres ne tiennent pas
    /// au fichier.
    // [impl->req~import-d-un-fichier-vcard~1]
    pub fn importer_fichier(
        &mut self,
        nom: &str,
        texte: &str,
        date: Horodatage,
    ) -> Result<ImportFichier, ErreurFichier> {
        let (cartes, mut illisibles) = lire_fichier(texte);
        let mut copies: Vec<CopieDistante> = Vec::new();
        let mut annexes: BTreeMap<String, Annexes> = BTreeMap::new();
        let mut relations = false;
        for mut carte in cartes {
            let siennes = Annexes::retirer(&mut carte);
            let uid = uid_de(&carte, &annexes);
            if carte.valeurs(SourceId::nouveau(), date).is_empty() {
                illisibles += 1;
                continue;
            }
            relations |= carte
                .proprietes
                .iter()
                .any(|p| matches!(p.nom.as_str(), "RELATED" | "X-ABRELATEDNAMES"));
            copies.push(CopieDistante {
                uid: uid.clone(),
                etag: None,
                contenu: carte.ecrire(),
            });
            annexes.insert(uid, siennes);
        }
        if copies.is_empty() {
            return Err(ErreurFichier::Vide);
        }
        let avant: BTreeSet<FicheId> = self.fiches().map(|f| f.id()).collect();
        let source = self.source_du_fichier(nom, &annexes)?;
        let mut rapport = self.relire(source, &copies, date)?;
        // Un lien ne mène qu'à une fiche déjà connue : une relecture relie les
        // contacts du même fichier.
        if relations {
            let relecture = self.relire(source, &copies, date)?;
            rapport.decisions.extend(relecture.decisions);
        }
        let liees: Vec<(FicheId, String)> = self
            .fiches()
            .filter_map(|f| Some((f.id(), f.lien(source)?.uid.clone())))
            .collect();
        let mut import = ImportFichier {
            decisions: rapport.decisions.len(),
            illisibles: illisibles + rapport.illisibles.len(),
            cles: rapport.cles,
            ..ImportFichier::default()
        };
        for (fiche, uid) in liees {
            let Some(siennes) = annexes.remove(&uid) else {
                continue;
            };
            let neuve = !avant.contains(&fiche);
            if neuve {
                import.creees += 1;
            } else {
                import.rattachees += 1;
            }
            self.reprendre_annexes(fiche, siennes, nom, neuve, date);
        }
        Ok(import)
    }

    /// Source d'un fichier : celle d'un import précédent du même fichier, sinon
    /// une nouvelle, au nom libre.
    fn source_du_fichier(
        &mut self,
        nom: &str,
        uids: &BTreeMap<String, Annexes>,
    ) -> Result<SourceId, ErreurReglage> {
        for rang in 1_u32.. {
            let nom = if rang == 1 {
                nom.to_owned()
            } else {
                format!("{nom} ({rang})")
            };
            let Some(source) = self.sources().toutes().find(|s| s.nom == nom).map(|s| s.id) else {
                return self.ajouter_source_import(&nom);
            };
            let connus = self.copies_liees(source);
            if connus.iter().any(|uid| uids.contains_key(uid)) {
                return Ok(source);
            }
        }
        self.ajouter_source_import(nom)
    }

    /// Ajoute à une fiche ce que sa carte portait à part, sans remplacer ce
    /// qu'elle a déjà.
    fn reprendre_annexes(
        &mut self,
        fiche: FicheId,
        annexes: Annexes,
        provenance: &str,
        neuve: bool,
        date: Horodatage,
    ) {
        // Un numéro ou une adresse que la fiche ne porte plus n'a plus de
        // messagerie : ces refus-là n'ont rien à signaler.
        for (type_canal, identifiant) in annexes.canaux {
            let _ = self.declarer_canal(fiche, type_canal, &identifiant);
        }
        let (notes, pro, perso) = self
            .canaux_de(fiche)
            .map(|c| (c.notes.clone(), c.pro.is_empty(), c.perso.is_empty()))
            .unwrap_or((BTreeMap::new(), true, true));
        for (cle, note) in annexes.notes {
            if !notes.contains_key(&cle) {
                let _ = self.annoter_canal(fiche, &cle, &note);
            }
        }
        for (contexte, libre, cles) in [
            (Contexte::Pro, pro, annexes.pro),
            (Contexte::Perso, perso, annexes.perso),
        ] {
            if libre && !cles.is_empty() {
                let _ = self.classer_canaux(fiche, contexte, cles);
            }
        }
        if let Some(suivi) = annexes.suivi {
            let reuni = if neuve {
                suivi
            } else {
                self.suivi(fiche).reuni(suivi)
            };
            if reuni != Suivi::default() {
                self.suivis.insert(fiche, reuni);
            }
        }
        self.reunir_notes(fiche, annexes.journal);
        // Une image refusée (format, taille) reste dans la copie du fichier.
        if let Some(photo) = annexes.photo
            && let Ok(photo) = self.proposer_photo(fiche, photo, provenance, date)
            && neuve
        {
            let _ = self.retenir_photo(fiche, Some(photo));
        }
    }
}

/// Identifiant d'une fiche dans un fichier.
fn uid(fiche: FicheId) -> String {
    format!("urn:uuid:{fiche}")
}

/// Identifiant d'une carte, distinct de ceux déjà pris ; sans `UID`, il se tire
/// de son contenu, pour que le même fichier relu retrouve ses contacts.
fn uid_de(carte: &Carte, pris: &BTreeMap<String, Annexes>) -> String {
    let base = carte.uid().filter(|u| !u.is_empty()).unwrap_or_else(|| {
        let premiere = |nom: &str| {
            let trouvee = carte.proprietes.iter().find(|p| p.nom == nom);
            trouvee.map_or("", |p| p.valeur.trim())
        };
        format!(
            "sans-uid:{}|{}|{}|{}",
            premiere("FN"),
            premiere("N"),
            premiere("TEL"),
            premiere("EMAIL")
        )
    });
    let libre = |uid: &String| !pris.contains_key(uid);
    if libre(&base) {
        return base;
    }
    (2_u32..)
        .map(|rang| format!("{base}#{rang}"))
        .find(libre)
        .unwrap_or(base)
}

#[cfg(test)]
mod tests;
