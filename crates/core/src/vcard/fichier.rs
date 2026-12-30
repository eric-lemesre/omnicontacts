//! Fichiers de contacts : lecture carte par carte, vCard 2.1 comprise, et
//! écriture d'une fiche entière.

use std::collections::BTreeMap;
use std::sync::Arc;

use base64::Engine as _;
use base64::prelude::BASE64_STANDARD;

use super::ecriture::{decoder, encoder};
use super::{Annuaire, Carte, Memoire, Parametre, Propriete, Version, lecture, lire, relations};
use crate::champ::Champ;
use crate::fiche::Fiche;

/// Début du nom des propriétés propres à l'application : elles ne servent
/// qu'à ses fichiers, et ne vont à aucune source.
pub(crate) const PROPRES: &str = "X-OMNICONTACTS-";

/// Cartes d'un fichier, et nombre de celles qui ne se lisent pas : une carte
/// abîmée ne fait pas perdre les autres.
// [impl->req~import-d-un-fichier-vcard~1]
#[must_use]
pub fn lire_fichier(texte: &str) -> (Vec<Carte>, usize) {
    let texte = texte.trim_start_matches('\u{feff}');
    let est = |ligne: &str, attendue: &str| ligne.trim().eq_ignore_ascii_case(attendue);
    let (mut cartes, mut illisibles) = (Vec::new(), 0);
    let mut bloc: Option<Vec<&str>> = None;
    for ligne in texte.split('\n') {
        let ligne = ligne.strip_suffix('\r').unwrap_or(ligne);
        if est(ligne, "BEGIN:VCARD") {
            illisibles += usize::from(bloc.is_some());
            bloc = Some(vec![ligne]);
            continue;
        }
        let Some(lignes) = bloc.as_mut() else {
            continue;
        };
        lignes.push(ligne);
        if est(ligne, "END:VCARD") {
            match lire_bloc(lignes) {
                Some(carte) => cartes.push(carte),
                None => illisibles += 1,
            }
            bloc = None;
        }
    }
    (cartes, illisibles + usize::from(bloc.is_some()))
}

fn lire_bloc(lignes: &[&str]) -> Option<Carte> {
    let ancienne = lignes
        .iter()
        .any(|l| l.trim().eq_ignore_ascii_case("VERSION:2.1"));
    if ancienne {
        return lire_ancienne(lignes);
    }
    lire(&lignes.join("\r\n")).ok()?.into_iter().next()
}

/// Carte 2.1, que des téléphones écrivent encore, traduite en 3.0.
fn lire_ancienne(lignes: &[&str]) -> Option<Carte> {
    let mut logiques: Vec<String> = Vec::new();
    for ligne in lignes {
        if let Some(courante) = logiques.last_mut() {
            let entete = courante.split(':').next().unwrap_or_default();
            let entete = entete.to_ascii_uppercase();
            if entete.contains("QUOTED-PRINTABLE") && courante.ends_with('=') {
                courante.pop();
                courante.push_str(ligne);
                continue;
            }
            if ligne.starts_with([' ', '\t']) || (entete.contains("BASE64") && !ligne.contains(':'))
            {
                courante.push_str(ligne.trim());
                continue;
            }
        }
        if !ligne.trim().is_empty() {
            logiques.push((*ligne).to_owned());
        }
    }
    let mut proprietes = Vec::new();
    for ligne in &logiques {
        let lue = lecture::decouper_ligne(ligne)?;
        if !matches!(lue.nom.as_str(), "BEGIN" | "END" | "VERSION") {
            proprietes.push(moderniser(lue));
        }
    }
    Some(Carte {
        version: Version::V3,
        proprietes,
    })
}

/// Propriété 2.1 écrite comme en 3.0 : octets décodés, texte échappé.
fn moderniser(lue: Propriete) -> Propriete {
    let mut parametres: Vec<Parametre> = Vec::new();
    let (mut imprimable, mut binaire, mut latin) = (false, false, false);
    for mut parametre in lue.parametres {
        if parametre.nom == "CHARSET" {
            latin = parametre.valeurs.iter().any(|v| {
                let v = v.to_ascii_uppercase();
                v.starts_with("ISO-8859-1") || v == "WINDOWS-1252"
            });
            continue;
        }
        parametre.valeurs.retain(|v| {
            let v = v.to_ascii_uppercase();
            imprimable |= v == "QUOTED-PRINTABLE";
            binaire |= v == "BASE64" || v == "B";
            !matches!(
                v.as_str(),
                "QUOTED-PRINTABLE" | "BASE64" | "B" | "8BIT" | "7BIT"
            )
        });
        if !parametre.valeurs.is_empty() {
            parametres.push(parametre);
        }
    }
    let valeur = if binaire {
        parametres.insert(
            0,
            Parametre {
                nom: "ENCODING".to_owned(),
                valeurs: vec!["b".to_owned()],
            },
        );
        lue.valeur.split_whitespace().collect()
    } else {
        let texte = if imprimable {
            decoder_imprimable(&lue.valeur, latin)
        } else {
            lue.valeur
        };
        match lue.nom.as_str() {
            "URL" | "CATEGORIES" => texte,
            "FN" | "TITLE" | "NOTE" | "TEL" | "EMAIL" | "BDAY" => {
                encoder(Champ::Note, &texte.replace("\\;", ";"))
            }
            _ => composantes_anciennes(&texte)
                .iter()
                .map(|c| encoder(Champ::Note, c))
                .collect::<Vec<_>>()
                .join(";"),
        }
    };
    Propriete {
        groupe: lue.groupe,
        ..Propriete::nouvelle(&lue.nom, parametres, valeur)
    }
}

/// Composantes d'une valeur 2.1, où seul `\;` s'échappe.
fn composantes_anciennes(texte: &str) -> Vec<String> {
    let mut composantes = vec![String::new()];
    let mut caracteres = texte.chars().peekable();
    while let Some(c) = caracteres.next() {
        let echappe = c == '\\' && caracteres.next_if_eq(&';').is_some();
        if c == ';' {
            composantes.push(String::new());
        } else if let Some(derniere) = composantes.last_mut() {
            derniere.push(if echappe { ';' } else { c });
        }
    }
    composantes
}

fn decoder_imprimable(texte: &str, latin: bool) -> String {
    let mut octets = Vec::with_capacity(texte.len());
    let mut reste = texte.as_bytes();
    while let Some((&premier, suite)) = reste.split_first() {
        let code = suite
            .get(..2)
            .filter(|_| premier == b'=')
            .and_then(|c| std::str::from_utf8(c).ok())
            .and_then(|c| u8::from_str_radix(c, 16).ok());
        octets.push(code.unwrap_or(premier));
        reste = if code.is_some() {
            suite.get(2..).unwrap_or_default()
        } else {
            suite
        };
    }
    let texte = if latin {
        octets.iter().map(|o| char::from(*o)).collect()
    } else {
        String::from_utf8_lossy(&octets).into_owned()
    };
    texte.replace("\r\n", "\n")
}

/// Copie d'une fiche dans une source, avec de quoi en lire les relations.
pub(crate) struct Copie<'a> {
    pub carte: &'a Carte,
    pub annuaire: &'a Annuaire,
    pub memoire: &'a Memoire,
}

impl Carte {
    /// Carte entière d'une fiche : ce que le référentiel en porte, puis ce que
    /// ses copies portent sans que le cœur l'interprète, une seule fois.
    // [impl->req~export-vcard-complet~1]
    pub(crate) fn complete(
        version: Version,
        uid: &str,
        fiche: &Fiche,
        annuaire: &Annuaire,
        copies: &[Copie<'_>],
    ) -> Self {
        let mut carte = Self::reecrire_avec(None, version, uid, fiche, annuaire, &Memoire::new());
        let mut dernier = relations::dernier_groupe(carte.proprietes.iter());
        let mut vues: Vec<(String, Vec<String>, String, Option<String>)> = Vec::new();
        for copie in copies {
            let gardees: Vec<&Propriete> = copie
                .carte
                .non_interpretees(copie.annuaire, copie.memoire)
                .filter(|p| {
                    !matches!(p.nom.as_str(), "UID" | "REV" | "PRODID")
                        && !p.nom.starts_with(PROPRES)
                })
                .collect();
            let libelle = |p: &Propriete| {
                let groupe = p.groupe.as_deref()?;
                let porteur = gardees.iter().find(|q| {
                    q.nom == "X-ABLABEL"
                        && q.groupe
                            .as_deref()
                            .is_some_and(|g| g.eq_ignore_ascii_case(groupe))
                })?;
                Some(porteur.valeur.clone())
            };
            let mut groupes: BTreeMap<String, String> = BTreeMap::new();
            for propriete in &gardees {
                // Un libellé suit la propriété qu'il qualifie, ou se tait.
                let orphelin = propriete.nom == "X-ABLABEL"
                    && !propriete
                        .groupe
                        .as_ref()
                        .is_some_and(|g| groupes.contains_key(&g.to_ascii_lowercase()));
                if orphelin {
                    continue;
                }
                let mut reprise = propriete.convertie(copie.carte.version, version);
                if propriete.nom != "X-ABLABEL" {
                    let cle = (
                        reprise.nom.clone(),
                        reprise.types(),
                        reprise.valeur.clone(),
                        libelle(propriete),
                    );
                    let seconde_photo =
                        reprise.nom == "PHOTO" && vues.iter().any(|(nom, ..)| nom == "PHOTO");
                    if seconde_photo || vues.contains(&cle) {
                        continue;
                    }
                    vues.push(cle);
                }
                if let Some(groupe) = &propriete.groupe {
                    let nouveau = groupes
                        .entry(groupe.to_ascii_lowercase())
                        .or_insert_with(|| {
                            dernier += 1;
                            format!("item{dernier}")
                        });
                    reprise = Propriete {
                        groupe: Some(nouveau.clone()),
                        ..Propriete::nouvelle(&reprise.nom, reprise.parametres, reprise.valeur)
                    };
                }
                carte.proprietes.push(reprise);
            }
        }
        carte
    }

    /// Ajoute une propriété propre à l'application, de composantes données.
    pub(crate) fn ajouter_propre(&mut self, nom: &str, composantes: &[&str]) {
        let valeur: Vec<String> = composantes
            .iter()
            .map(|c| encoder(Champ::Note, c))
            .collect();
        self.proprietes.push(Propriete::nouvelle(
            &format!("{PROPRES}{nom}"),
            Vec::new(),
            valeur.join(";"),
        ));
    }

    /// Retire les propriétés propres à l'application, et rend leur nom, sans
    /// son début, et leurs composantes.
    pub(crate) fn retirer_propres(&mut self) -> Vec<(String, Vec<String>)> {
        let mut propres = Vec::new();
        self.proprietes.retain(|p| {
            let Some(nom) = p.nom.strip_prefix(PROPRES) else {
                return true;
            };
            propres.push((nom.to_owned(), composantes(&p.valeur)));
            false
        });
        propres
    }

    /// Ajoute une clé publique OpenPGP, sauf si la carte la porte déjà.
    // [impl->req~export-vcard-complet~1]
    pub(crate) fn ajouter_cle(&mut self, octets: &[u8]) {
        if self.cles().iter().any(|c| c == octets) {
            return;
        }
        let donnees = BASE64_STANDARD.encode(octets);
        let parametre = |nom: &str, valeur: &str| Parametre {
            nom: nom.to_owned(),
            valeurs: vec![valeur.to_owned()],
        };
        let (parametres, valeur) = match self.version {
            Version::V3 => (
                vec![parametre("ENCODING", "b"), parametre("TYPE", "PGP")],
                donnees,
            ),
            Version::V4 => (
                Vec::new(),
                format!("data:application/pgp-keys;base64,{donnees}"),
            ),
        };
        self.proprietes
            .push(Propriete::nouvelle("KEY", parametres, valeur));
    }

    /// La carte, ces clés publiques retirées, puis celles-là ajoutées.
    // [impl->req~cles-dans-les-comptes~1]
    pub(crate) fn avec_cles(mut self, ajoutees: &[Arc<[u8]>], retirees: &[Vec<u8>]) -> Self {
        if !retirees.is_empty() {
            self.proprietes.retain(|p| {
                p.nom != "KEY" || embarquee(p).is_none_or(|octets| !retirees.contains(&octets))
            });
        }
        // Une source écrite sans être lue peut déjà porter la clé.
        let portees = self.cles();
        for cle in ajoutees {
            if !portees.iter().any(|p| **p == **cle) {
                self.ajouter_cle(cle);
            }
        }
        self
    }

    /// Clés publiques que la carte embarque.
    #[must_use]
    pub fn cles(&self) -> Vec<Vec<u8>> {
        self.embarquees("KEY").collect()
    }

    /// Photo que la carte embarque.
    #[must_use]
    pub fn photo(&self) -> Option<Vec<u8>> {
        self.embarquees("PHOTO").next()
    }

    fn embarquees<'a>(&'a self, nom: &'a str) -> impl Iterator<Item = Vec<u8>> + 'a {
        self.proprietes
            .iter()
            .filter(move |p| p.nom == nom)
            .filter_map(embarquee)
    }
}

/// Contenu binaire d'une propriété, s'il y est embarqué.
fn embarquee(propriete: &Propriete) -> Option<Vec<u8>> {
    let valeur = propriete.valeur.trim();
    let donnees = match valeur.strip_prefix("data:") {
        Some(uri) => uri.split_once(";base64,")?.1,
        None => valeur,
    };
    BASE64_STANDARD.decode(donnees).ok()
}

/// Composantes d'une valeur, séparées par des `;` non échappés, décodées.
fn composantes(valeur: &str) -> Vec<String> {
    let mut brutes = vec![String::new()];
    let mut echappe = false;
    for c in valeur.chars() {
        if c == ';' && !echappe {
            brutes.push(String::new());
            continue;
        }
        if let Some(derniere) = brutes.last_mut() {
            derniere.push(c);
        }
        echappe = c == '\\' && !echappe;
    }
    brutes.iter().map(|b| decoder(Champ::Note, b)).collect()
}
