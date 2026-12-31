//! Écriture des vCard : réécriture fidèle vers une source.

use std::collections::{BTreeMap, BTreeSet};

use base64::Engine as _;
use base64::prelude::BASE64_STANDARD;

use super::{
    Annuaire, Carte, Interpretee, Memoire, Parametre, Propriete, Version, dates, relations,
};
use crate::champ::{Champ, Origine, Valeur, libelle_personnalise};
use crate::fiche::Fiche;
use crate::normalisation::{cle, composantes};

/// Longueur maximale d'une ligne physique, en octets, fin de ligne exclue
/// (RFC 6350, § 3.2).
const LONGUEUR_MAX: usize = 75;

/// Vrai si la valeur du champ est du texte à échapper ; les champs
/// structurés gardent leurs échappements, et une URL n'en porte pas.
const fn est_texte(champ: Champ) -> bool {
    !matches!(
        champ,
        Champ::NomStructure
            | Champ::Adresse
            | Champ::Organisation
            | Champ::Url
            | Champ::Relation
            | Champ::Groupes
            | Champ::Dates
    )
}

/// Valeur décodée d'une propriété interprétée.
pub(crate) fn decoder(champ: Champ, valeur: &str) -> String {
    if !est_texte(champ) {
        return valeur.to_owned();
    }
    let mut decodee = String::with_capacity(valeur.len());
    let mut caracteres = valeur.chars();
    while let Some(c) = caracteres.next() {
        if c != '\\' {
            decodee.push(c);
            continue;
        }
        match caracteres.next() {
            Some('n' | 'N') => decodee.push('\n'),
            Some(autre) => decodee.push(autre),
            None => decodee.push('\\'),
        }
    }
    decodee
}

/// Valeur encodée pour une propriété.
pub(super) fn encoder(champ: Champ, texte: &str) -> String {
    if !est_texte(champ) {
        return texte.to_owned();
    }
    let mut encodee = String::with_capacity(texte.len());
    for c in texte.chars() {
        match c {
            '\\' => encodee.push_str("\\\\"),
            ',' => encodee.push_str("\\,"),
            ';' => encodee.push_str("\\;"),
            '\n' => encodee.push_str("\\n"),
            '\r' => {}
            autre => encodee.push(autre),
        }
    }
    encodee
}

impl Propriete {
    /// Propriété produite par le cœur pour une valeur de champ, suivie de
    /// celle qui porte son libellé si son type est personnalisé. `groupe` est
    /// le dernier numéro de groupe `itemN` employé.
    // [impl->req~type-personnalise~1]
    fn produites(champ: Champ, valeur: &Valeur, groupe: &mut u32) -> Vec<Self> {
        let types: Vec<String> = valeur
            .types
            .iter()
            .filter(|t| libelle_personnalise(t).is_none())
            .cloned()
            .collect();
        let parametres = if types.is_empty() {
            Vec::new()
        } else {
            vec![Parametre {
                nom: "TYPE".to_owned(),
                valeurs: types,
            }]
        };
        let mut propriete = Self::nouvelle(
            champ.propriete_vcard(),
            parametres,
            encoder(champ, &valeur.texte),
        );
        let Some(libelle) = valeur.types.iter().find_map(|t| libelle_personnalise(t)) else {
            return vec![propriete];
        };
        *groupe += 1;
        let item = format!("item{groupe}");
        let mut etiquette = Self::nouvelle("X-ABLABEL", Vec::new(), encoder(Champ::Note, libelle));
        etiquette.groupe = Some(item.clone());
        propriete.groupe = Some(item);
        vec![propriete, etiquette]
    }

    /// Propriété produite par le cœur.
    pub(super) fn nouvelle(nom: &str, parametres: Vec<Parametre>, valeur: String) -> Self {
        Self {
            groupe: None,
            nom: nom.to_owned(),
            parametres,
            valeur,
            brut: None,
        }
    }

    /// La propriété pour une carte d'une autre version : une image embarquée
    /// change d'écriture entre 3.0 (`ENCODING=b`) et 4.0 (URI `data:`) ;
    /// toute autre propriété reste telle quelle.
    pub(super) fn convertie(&self, de: Version, vers: Version) -> Self {
        if de == vers || !matches!(self.nom.as_str(), "PHOTO" | "LOGO") {
            return self.clone();
        }
        let (parametres, valeur) = match vers {
            Version::V4 => {
                let embarquee = self.parametres.iter().any(|p| {
                    p.nom == "ENCODING"
                        && p.valeurs.iter().any(|v| {
                            v.eq_ignore_ascii_case("b") || v.eq_ignore_ascii_case("base64")
                        })
                });
                if !embarquee {
                    return self.clone();
                }
                let types = self.types();
                let format = types.first().map_or("jpeg", String::as_str);
                (
                    Vec::new(),
                    format!("data:image/{format};base64,{}", self.valeur.trim()),
                )
            }
            Version::V3 => {
                let Some((format, donnees)) = self
                    .valeur
                    .trim()
                    .strip_prefix("data:image/")
                    .and_then(|reste| reste.split_once(";base64,"))
                else {
                    return self.clone();
                };
                let parametre = |nom: &str, valeur: String| Parametre {
                    nom: nom.to_owned(),
                    valeurs: vec![valeur],
                };
                (
                    vec![
                        parametre("ENCODING", "b".to_owned()),
                        parametre("TYPE", format.to_ascii_uppercase()),
                    ],
                    donnees.to_owned(),
                )
            }
        };
        Self {
            groupe: self.groupe.clone(),
            ..Self::nouvelle(&self.nom, parametres, valeur)
        }
    }

    /// Lignes physiques de la propriété, séparées par CRLF : celles
    /// d'origine si elle a été lue, sinon sa ligne logique repliée.
    fn lignes(&self) -> String {
        if let Some(brut) = &self.brut {
            return brut.clone();
        }
        let mut ligne = String::new();
        if let Some(groupe) = &self.groupe {
            ligne.push_str(groupe);
            ligne.push('.');
        }
        ligne.push_str(&self.nom);
        for parametre in &self.parametres {
            ligne.push(';');
            ligne.push_str(&parametre.nom);
            ligne.push('=');
            let valeurs: Vec<String> = parametre
                .valeurs
                .iter()
                .map(|v| {
                    if v.contains([':', ';', ',']) {
                        format!("\"{v}\"")
                    } else {
                        v.clone()
                    }
                })
                .collect();
            ligne.push_str(&valeurs.join(","));
        }
        ligne.push(':');
        ligne.push_str(&self.valeur);
        replier(&ligne)
    }
}

/// Replie une ligne logique en lignes d'au plus 75 octets, sans couper un
/// caractère : chaque suite commence par une espace.
fn replier(ligne: &str) -> String {
    let mut resultat = String::with_capacity(ligne.len() + ligne.len() / LONGUEUR_MAX * 3);
    let mut longueur = 0;
    for c in ligne.chars() {
        if longueur + c.len_utf8() > LONGUEUR_MAX {
            resultat.push_str("\r\n ");
            longueur = 1;
        }
        resultat.push(c);
        longueur += c.len_utf8();
    }
    resultat
}

impl Carte {
    /// Texte de la carte, lignes terminées par CRLF.
    // [impl->req~vcard-3-et-4~1]
    #[must_use]
    pub fn ecrire(&self) -> String {
        let mut texte = format!("BEGIN:VCARD\r\nVERSION:{}\r\n", self.version.texte());
        for propriete in &self.proprietes {
            texte.push_str(&propriete.lignes());
            texte.push_str("\r\n");
        }
        texte.push_str("END:VCARD\r\n");
        texte
    }

    /// Carte à écrire vers une source pour une fiche.
    ///
    /// `precedente` est la dernière carte connue de cette source pour la
    /// fiche, s'il y en a une. Ses propriétés non interprétées sont reprises
    /// telles quelles, à leur place ; ses propriétés interprétées dont la
    /// valeur (normalisée) et les types n'ont pas changé aussi. Les autres
    /// disparaissent, et les valeurs nouvelles de la fiche s'ajoutent à la
    /// fin. Une carte neuve reçoit l'UID donné.
    ///
    /// La carte est écrite dans la `version` de la source. Elle porte `FN`,
    /// et `N` en 3.0, que ces versions exigent — sauf si la carte précédente
    /// s'en passait : la source l'acceptait ainsi, et le cœur ne lui ajoute
    /// rien qu'elle n'ait demandé.
    // [impl->req~conservation-proprietes-inconnues~1]
    // [impl->req~vcard-3-et-4~1]
    #[must_use]
    pub fn reecrire(precedente: Option<&Self>, version: Version, uid: &str, fiche: &Fiche) -> Self {
        Self::reecrire_avec(
            precedente,
            version,
            uid,
            fiche,
            &Annuaire::new(),
            &Memoire::new(),
        )
    }

    /// Comme [`Carte::reecrire`], les relations de la fiche écrites selon
    /// l'annuaire de la source et la mémoire de la copie (ADR-0011). Une
    /// relation dont la fiche liée ne se désigne pas dans la source n'est
    /// pas écrite.
    // [impl->req~conservation-proprietes-inconnues~1]
    // [impl->req~vcard-3-et-4~1]
    // [impl->req~synchronisation-relations~1]
    // [impl->req~groupes-en-categories~1]
    #[must_use]
    pub fn reecrire_avec(
        precedente: Option<&Self>,
        version: Version,
        uid: &str,
        fiche: &Fiche,
        annuaire: &Annuaire,
        memoire: &Memoire,
    ) -> Self {
        let mut restantes: BTreeMap<Champ, Vec<&Valeur>> = fiche
            .champs()
            .map(|(champ, valeurs)| (champ, valeurs.iter().collect()))
            .collect();
        let mut proprietes = Vec::new();
        match precedente {
            Some(precedente) => {
                let interpretees = precedente.interpreter(annuaire, memoire);
                let mut gardees = BTreeSet::new();
                // Écrite à l'identique d'abord : d'un numéro que la carte
                // porte en double, la fiche n'a gardé qu'une écriture, et
                // c'est celle-là qui reste.
                for a_la_lettre in [true, false] {
                    for (indice, interpretee) in &interpretees {
                        if !gardees.contains(indice)
                            && (!a_la_lettre || est_a_la_lettre(&restantes, interpretee))
                            && retirer_identique(&mut restantes, interpretee)
                        {
                            gardees.insert(*indice);
                            gardees.extend(interpretee.compagnon);
                        }
                    }
                }
                let compagnons: BTreeSet<usize> =
                    interpretees.values().filter_map(|i| i.compagnon).collect();
                for (indice, propriete) in precedente.proprietes.iter().enumerate() {
                    let interpretee =
                        interpretees.contains_key(&indice) || compagnons.contains(&indice);
                    if !interpretee || gardees.contains(&indice) {
                        proprietes.push(propriete.clone());
                    }
                }
            }
            None => proprietes.push(Self::uid_produit(uid)),
        }
        let mut groupe = relations::dernier_groupe(proprietes.iter());
        for (champ, valeurs) in restantes {
            if champ == Champ::Groupes {
                if !valeurs.is_empty() {
                    let chemins: Vec<&str> = valeurs.iter().map(|v| v.texte.as_str()).collect();
                    proprietes.push(Propriete::nouvelle(
                        "CATEGORIES",
                        Vec::new(),
                        ecrire_categories(&chemins),
                    ));
                }
                continue;
            }
            for valeur in valeurs {
                match champ {
                    Champ::Relation => proprietes.extend(relations::produire(
                        &valeur.texte,
                        version,
                        annuaire,
                        &mut groupe,
                    )),
                    Champ::Dates => {
                        proprietes.extend(dates::produire(&valeur.texte, version, &mut groupe));
                    }
                    Champ::Anniversaire => {
                        proprietes.push(dates::naissance_produite(&valeur.texte, version));
                    }
                    _ => proprietes.extend(Propriete::produites(champ, valeur, &mut groupe)),
                }
            }
        }
        completer_noms(&mut proprietes, version, fiche, |nom| {
            precedente.is_none_or(|p| p.proprietes.iter().any(|q| q.nom == nom))
        });
        Self {
            version,
            proprietes,
        }
    }

    /// Carte à créer dans une autre source, d'après celle-ci : la fiche telle
    /// que le référentiel la porte, et les propriétés non interprétées de
    /// cette carte (photo comprise), sous l'UID donné. L'annuaire et la
    /// mémoire sont ceux de la source de cette carte : ses relations, qui y
    /// désignent des copies, ne suivent pas ; la synchronisation de la
    /// nouvelle source les écrira selon son propre annuaire (ADR-0011).
    // [impl->req~retrait-d-une-source~1]
    #[must_use]
    pub fn transposer(
        &self,
        version: Version,
        uid: &str,
        fiche: &Fiche,
        annuaire: &Annuaire,
        memoire: &Memoire,
    ) -> Self {
        let interpretees = self.interpreter(annuaire, memoire);
        let compagnons: BTreeSet<usize> =
            interpretees.values().filter_map(|i| i.compagnon).collect();
        let reprises = self
            .proprietes
            .iter()
            .enumerate()
            .filter(|(indice, p)| {
                !interpretees.contains_key(indice)
                    && !compagnons.contains(indice)
                    && !matches!(p.nom.as_str(), "UID" | "REV" | "PRODID")
                    && !p.nom.starts_with(super::PROPRES)
            })
            .map(|(_, p)| p.convertie(self.version, version));
        let depart = Self {
            version,
            proprietes: std::iter::once(Self::uid_produit(uid))
                .chain(reprises)
                .collect(),
        };
        let mut carte = Self::reecrire(Some(&depart), version, uid, fiche);
        completer_noms(&mut carte.proprietes, version, fiche, |_| true);
        carte
    }

    /// Carte à remettre à un tiers : les coordonnées et les dates de la fiche,
    /// en vCard 3.0, que toutes les applications lisent. Ce qui n'appartient
    /// qu'au propriétaire du carnet n'y figure pas : note, groupes, relations
    /// et identifiant.
    // [impl->req~partage-d-un-contact~1]
    #[must_use]
    pub fn a_partager(fiche: &Fiche) -> Self {
        let mut carte = Self::reecrire(None, Version::V3, "", fiche);
        carte
            .proprietes
            .retain(|p| !matches!(p.nom.as_str(), "UID" | "NOTE" | "CATEGORIES"));
        // Des lecteurs ne regardent que `N` : vide, le contact arriverait
        // sans nom. Sans nom structuré, le nom affiché tient lieu de prénom.
        let affiche = carte
            .proprietes
            .iter()
            .find(|p| p.nom == "FN")
            .map(|p| p.valeur.clone());
        if let Some(affiche) = affiche
            && let Some(n) = carte
                .proprietes
                .iter_mut()
                .find(|p| p.nom == "N" && p.valeur.chars().all(|c| c == ';' || c.is_whitespace()))
        {
            n.valeur = format!(";{affiche};;;");
        }
        for adresse in carte.proprietes.iter_mut().filter(|p| p.nom == "ADR") {
            adresse.valeur = sans_repetition(&adresse.valeur);
        }
        carte
    }

    /// La carte, sa photo remplacée par ce JPEG ; telle quelle sans photo.
    // [impl->req~photo-poussee-redimensionnee~1]
    #[must_use]
    pub fn avec_photo(mut self, jpeg: Option<&[u8]>) -> Self {
        let Some(jpeg) = jpeg else {
            return self;
        };
        let donnees = BASE64_STANDARD.encode(jpeg);
        let photo = match self.version {
            Version::V3 => {
                let parametre = |nom: &str, valeur: &str| Parametre {
                    nom: nom.to_owned(),
                    valeurs: vec![valeur.to_owned()],
                };
                Propriete::nouvelle(
                    "PHOTO",
                    vec![parametre("ENCODING", "b"), parametre("TYPE", "JPEG")],
                    donnees,
                )
            }
            Version::V4 => Propriete::nouvelle(
                "PHOTO",
                Vec::new(),
                format!("data:image/jpeg;base64,{donnees}"),
            ),
        };
        self.proprietes.retain(|p| p.nom != "PHOTO");
        self.proprietes.push(photo);
        self
    }

    fn uid_produit(uid: &str) -> Propriete {
        Propriete::nouvelle("UID", Vec::new(), uid.to_owned())
    }
}

/// Ajoute `FN`, et `N` en 3.0, que ces versions exigent, si la carte ne les
/// porte pas et que `voulue` les demande.
fn completer_noms(
    proprietes: &mut Vec<Propriete>,
    version: Version,
    fiche: &Fiche,
    voulue: impl Fn(&str) -> bool,
) {
    for nom in ["FN", "N"] {
        let exigee = (nom == "FN" || version == Version::V3)
            && voulue(nom)
            && !proprietes.iter().any(|q| q.nom == nom);
        if exigee {
            let valeur = if nom == "FN" {
                nom_de_repli(fiche)
            } else {
                ";;;;".to_owned()
            };
            proprietes.push(Propriete::nouvelle(nom, Vec::new(), valeur));
        }
    }
}

/// Vrai si les valeurs restantes portent celles de la propriété interprétée,
/// texte et types compris.
fn est_a_la_lettre(restantes: &BTreeMap<Champ, Vec<&Valeur>>, interpretee: &Interpretee) -> bool {
    restantes.get(&interpretee.champ).is_some_and(|valeurs| {
        interpretee.textes.iter().all(|texte| {
            valeurs
                .iter()
                .any(|v| v.texte == *texte && v.types == interpretee.types)
        })
    })
}

/// Une valeur venue d'une source et jamais retouchée ici n'impose pas ses
/// types aux autres : chacune garde les siens.
///
/// Retire des valeurs restantes celles qu'écrit déjà la propriété
/// interprétée, et dit si elle les y a toutes trouvées ; sinon les valeurs
/// restantes sont inchangées.
fn retirer_identique(
    restantes: &mut BTreeMap<Champ, Vec<&Valeur>>,
    interpretee: &Interpretee,
) -> bool {
    let champ = interpretee.champ;
    let Some(valeurs) = restantes.get_mut(&champ) else {
        return false;
    };
    let mut reste = valeurs.clone();
    for texte in &interpretee.textes {
        let cle_ecrite = cle(champ, texte);
        let meme = |v: &&Valeur| cle(champ, &v.texte) == cle_ecrite;
        let Some(position) = reste
            .iter()
            .position(|v| meme(v) && v.types == interpretee.types)
            .or_else(|| {
                reste
                    .iter()
                    .position(|v| meme(v) && v.provenance.origine != Origine::Referentiel)
            })
        else {
            return false;
        };
        reste.remove(position);
    }
    *valeurs = reste;
    true
}

/// Chemins de groupes d'une valeur `CATEGORIES` : une liste séparée par
/// des virgules non échappées, chaque élément décodé et normalisé.
// [impl->req~groupes-en-categories~1]
pub(super) fn lire_categories(valeur: &str) -> Vec<String> {
    let mut chemins = Vec::new();
    let mut courant = String::new();
    let mut caracteres = valeur.chars();
    let fin = |courant: &mut String, chemins: &mut Vec<String>| {
        let c = crate::groupes::chemin(courant);
        if !c.is_empty() && !chemins.contains(&c) {
            chemins.push(c);
        }
        courant.clear();
    };
    while let Some(c) = caracteres.next() {
        match c {
            '\\' => match caracteres.next() {
                Some('n' | 'N') => courant.push(' '),
                Some(autre) => courant.push(autre),
                None => {}
            },
            ',' => fin(&mut courant, &mut chemins),
            autre => courant.push(autre),
        }
    }
    fin(&mut courant, &mut chemins);
    chemins
}

/// Valeur `CATEGORIES` de chemins de groupes.
// [impl->req~groupes-en-categories~1]
pub(super) fn ecrire_categories(chemins: &[&str]) -> String {
    chemins
        .iter()
        .map(|c| {
            c.replace('\\', "\\\\")
                .replace(',', "\\,")
                .replace(';', "\\;")
        })
        .collect::<Vec<_>>()
        .join(",")
}

/// Nom affiché de repli d'une fiche qui n'en a pas : prénom et nom, sinon
/// organisation, sinon premier e-mail, sinon premier numéro, sinon vide.
fn nom_de_repli(fiche: &Fiche) -> String {
    let nom = fiche.valeurs(Champ::NomStructure).first().map(|v| {
        let parties = composantes(&v.texte);
        let morceaux: Vec<String> = [parties.get(1), parties.first()]
            .into_iter()
            .flatten()
            .map(|p| decoder(Champ::NomAffiche, p).trim().to_owned())
            .filter(|p| !p.is_empty())
            .collect();
        morceaux.join(" ")
    });
    let repli = nom
        .filter(|n| !n.is_empty())
        .or_else(|| {
            fiche
                .valeurs(Champ::Organisation)
                .first()
                .and_then(|v| composantes(&v.texte).into_iter().next())
                .map(|o| decoder(Champ::NomAffiche, &o))
        })
        .or_else(|| {
            [Champ::Email, Champ::Telephone]
                .into_iter()
                .find_map(|champ| Some(fiche.valeurs(champ).first()?.texte.clone()))
        })
        .unwrap_or_default();
    encoder(Champ::NomAffiche, &repli)
}

/// Adresse sans la huitième partie que des exports ajoutent aux sept de la
/// vCard et qui répète l'adresse entière ; gardée si la commune ou le code
/// postal manque, car elle peut les porter seule.
// [impl->req~adresse-sans-repetition~1]
fn sans_repetition(adresse: &str) -> String {
    let mut parties = composantes(adresse);
    let connue = |rang: usize| parties.get(rang).is_some_and(|p| !p.trim().is_empty());
    if connue(3) && connue(5) {
        parties.truncate(7);
        parties.join(";")
    } else {
        adresse.to_owned()
    }
}
