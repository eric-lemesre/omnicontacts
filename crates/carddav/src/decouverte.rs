//! Découverte des carnets d'un compte (RFC 6764, § 6) : du seul serveur, de
//! l'identifiant et du mot de passe jusqu'à l'adresse de chaque carnet.
//!
//! Les redirections se suivent ici, et non par le client HTTP : chacune est
//! contrôlée, pour que le mot de passe ne parte ni vers un autre domaine ni
//! en clair.
// [impl->req~decouverte-du-carnet~1]

use std::net::{IpAddr, Ipv6Addr};
use std::time::Duration;

use quick_xml::NsReader;
use quick_xml::events::Event;
use ureq::Agent;
use ureq::http::{Request, StatusCode, header};

use crate::ErreurCardDav;
use crate::client::{MotDePasse, basic};
use crate::multistatus::{CARDDAV, DAV, espace_de, reference, statut_ok};

/// Durée maximale d'une requête : l'utilisateur attend devant l'écran.
const DELAI: Duration = Duration::from_secs(20);

/// Taille maximale d'une réponse lue.
const TAILLE_MAX: u64 = 4 * 1024 * 1024;

/// Redirections suivies au plus pour une même requête.
const REDIRECTIONS_MAX: usize = 5;

/// Collections que Nextcloud compose lui-même (annuaire du serveur, contacts
/// récents) : ce ne sont pas des carnets de l'utilisateur.
const ENGENDREES: [&str; 2] = ["z-server-generated--", "z-app-generated--"];

const REQUETE: &str = r#"<?xml version="1.0" encoding="utf-8"?>
<D:propfind xmlns:D="DAV:" xmlns:C="urn:ietf:params:xml:ns:carddav"><D:prop><D:resourcetype/><D:displayname/><D:current-user-principal/><C:addressbook-home-set/></D:prop></D:propfind>"#;

/// Carnet trouvé sur le serveur d'un compte.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct CarnetTrouve {
    /// Nom donné au carnet sur le serveur, à défaut la fin de son adresse.
    pub nom: String,
    /// Adresse de la collection.
    pub url: String,
}

/// Carnets d'adresses d'un compte. `adresse` est celle du serveur (`https://`
/// sous-entendu) ou celle d'un carnet, alors rendu seul.
///
/// # Errors
///
/// [`ErreurCardDav::Url`] si l'adresse est invalide ;
/// [`ErreurCardDav::Statut`] de code 401 si les identifiants sont refusés ;
/// [`ErreurCardDav::Transport`] si le serveur ne répond pas ;
/// [`ErreurCardDav::AucunCarnet`] si rien n'y mène à un carnet.
pub fn decouvrir(
    adresse: &str,
    utilisateur: &str,
    mot_de_passe: &MotDePasse,
) -> Result<Vec<CarnetTrouve>, ErreurCardDav> {
    let adresse = adresse.trim();
    let adresse = if adresse.contains("://") {
        adresse.to_owned()
    } else {
        format!("https://{adresse}")
    };
    let origine = origine(&adresse)?;
    if origine.starts_with("http://") && !est_locale(&origine) {
        return Err(ErreurCardDav::Url(format!(
            "{adresse} : le mot de passe y partirait en clair ; l'adresse doit commencer par https://"
        )));
    }
    let explorateur = Explorateur {
        agent: Agent::config_builder()
            .http_status_as_error(false)
            .allow_non_standard_methods(true)
            .max_redirects(0)
            .timeout_global(Some(DELAI))
            .build()
            .into(),
        autorisation: basic(utilisateur, mot_de_passe),
        origine: origine.clone(),
    };
    let mut departs = Vec::with_capacity(3);
    if adresse.trim_end_matches('/') != origine {
        departs.push(adresse);
    }
    departs.push(format!("{origine}/.well-known/carddav"));
    departs.push(format!("{origine}/"));

    let mut echec = None;
    for depart in departs {
        match explorateur.depuis(&depart) {
            Ok(carnets) if !carnets.is_empty() => return Ok(carnets),
            Ok(_) => {}
            // Identifiants refusés ou serveur muet : un autre départ n'y
            // changerait rien.
            Err(e @ (ErreurCardDav::Statut { code: 401, .. } | ErreurCardDav::Transport(_))) => {
                return Err(e);
            }
            Err(e) => echec = Some(e),
        }
    }
    // Une adresse inconnue (404) ou sans WebDAV (405) n'apprend rien de plus
    // à l'utilisateur que l'absence de carnet.
    match echec {
        Some(ErreurCardDav::Statut {
            code: 404 | 405, ..
        })
        | None => Err(ErreurCardDav::AucunCarnet),
        Some(e) => Err(e),
    }
}

/// Ce qu'une réponse dit d'une ressource.
#[derive(Debug, Default, PartialEq, Eq)]
struct Proprietes {
    href: String,
    nom: Option<String>,
    est_carnet: bool,
    principal: Option<String>,
    dossiers: Vec<String>,
}

struct Explorateur {
    agent: Agent,
    autorisation: String,
    /// Origine demandée par l'utilisateur, à qui il confie son mot de passe.
    origine: String,
}

impl Explorateur {
    /// Carnets atteints depuis une adresse : elle-même, ou ceux du dossier
    /// qu'elle ou son principal désigne.
    fn depuis(&self, depart: &str) -> Result<Vec<CarnetTrouve>, ErreurCardDav> {
        let (url, lues) = self.proprietes(depart, "0")?;
        if let Some(carnet) = lues.iter().find(|p| p.est_carnet) {
            return Ok(vec![self.carnet_trouve(&url, carnet)?]);
        }
        let mut dossiers = dossiers(&url, &lues);
        if dossiers.is_empty()
            && let Some(principal) = lues.iter().find_map(|p| p.principal.as_deref())
        {
            let (url, lues) = self.proprietes(&resoudre(&url, principal), "0")?;
            dossiers = self::dossiers(&url, &lues);
        }
        let mut carnets = Vec::new();
        for dossier in dossiers {
            let (url, lues) = self.proprietes(&dossier, "1")?;
            for lu in lues
                .iter()
                .filter(|p| p.est_carnet && !est_engendree(&p.href))
            {
                carnets.push(self.carnet_trouve(&url, lu)?);
            }
        }
        Ok(carnets)
    }

    /// Carnet lu dans la réponse de `url`. Le mot de passe partira vers son
    /// adresse à chaque synchronisation : elle se contrôle comme une
    /// redirection.
    fn carnet_trouve(&self, url: &str, lu: &Proprietes) -> Result<CarnetTrouve, ErreurCardDav> {
        let trouve = carnet_trouve(url, lu);
        if confiee(&self.origine, &trouve.url) {
            Ok(trouve)
        } else {
            Err(hors_domaine(&trouve.url))
        }
    }

    /// `PROPFIND` d'une adresse, redirections suivies ; rend aussi l'adresse
    /// finale, à laquelle se rapportent les chemins de la réponse.
    fn proprietes(
        &self,
        url: &str,
        profondeur: &str,
    ) -> Result<(String, Vec<Proprietes>), ErreurCardDav> {
        let mut url = url.to_owned();
        for _ in 0..=REDIRECTIONS_MAX {
            if !confiee(&self.origine, &url) {
                return Err(hors_domaine(&url));
            }
            let requete = Request::builder()
                .method("PROPFIND")
                .uri(&url)
                .header(header::AUTHORIZATION, &self.autorisation)
                .header(header::CONTENT_TYPE, "application/xml; charset=utf-8")
                .header("Depth", profondeur)
                .body(REQUETE)
                .map_err(|e| ErreurCardDav::Url(format!("{url} : {e}")))?;
            let mut reponse = self
                .agent
                .run(requete)
                .map_err(|e| ErreurCardDav::Transport(e.to_string()))?;
            let statut = reponse.status();
            let suite = reponse
                .headers()
                .get(header::LOCATION)
                .and_then(|v| v.to_str().ok())
                .filter(|_| statut.is_redirection());
            if let Some(suite) = suite {
                url = resoudre(&url, suite);
                continue;
            }
            if statut != StatusCode::MULTI_STATUS {
                return Err(ErreurCardDav::Statut {
                    methode: "PROPFIND",
                    code: statut.as_u16(),
                });
            }
            let xml = reponse
                .body_mut()
                .with_config()
                .limit(TAILLE_MAX)
                .read_to_string()
                .map_err(|e| ErreurCardDav::Transport(e.to_string()))?;
            return Ok((url, lire(&xml)?));
        }
        Err(ErreurCardDav::Url(format!("{url} : trop de redirections")))
    }
}

fn hors_domaine(url: &str) -> ErreurCardDav {
    ErreurCardDav::Url(format!(
        "{url} : le serveur renvoie vers un autre domaine, ou en clair"
    ))
}

fn dossiers(url: &str, lues: &[Proprietes]) -> Vec<String> {
    lues.iter()
        .flat_map(|p| &p.dossiers)
        .map(|d| resoudre(url, d))
        .collect()
}

fn carnet_trouve(url: &str, lu: &Proprietes) -> CarnetTrouve {
    let mut adresse = resoudre(url, &lu.href);
    if !adresse.ends_with('/') {
        adresse.push('/');
    }
    let nom = lu.nom.clone().unwrap_or_else(|| {
        let chemin = adresse.trim_end_matches('/');
        chemin.rsplit('/').next().unwrap_or(chemin).to_owned()
    });
    CarnetTrouve { nom, url: adresse }
}

fn est_engendree(href: &str) -> bool {
    let nom = href.trim_end_matches('/').rsplit('/').next();
    nom.is_some_and(|n| ENGENDREES.iter().any(|e| n.starts_with(e)))
}

/// `schéma://hôte[:port]` d'une URL http ou https sans identifiants.
fn origine(url: &str) -> Result<String, ErreurCardDav> {
    let invalide = || ErreurCardDav::Url(url.to_owned());
    let (schema, reste) = url.split_once("://").ok_or_else(invalide)?;
    let autorite = reste.split(['/', '?', '#']).next().unwrap_or_default();
    if !matches!(schema, "http" | "https") || !autorite_stricte(autorite) {
        return Err(invalide());
    }
    Ok(format!("{schema}://{autorite}"))
}

/// Vrai pour `hôte[:port]` sans rien d'ambigu : lettres, chiffres, `-`, `_` et
/// `.`, ou une adresse IPv6 entre crochets, puis un port numérique. Le contrôle
/// du domaine et le client HTTP doivent y lire le même hôte : dans
/// `voleur.example:x.exemple.org`, l'un verrait `exemple.org`, l'autre non.
pub(crate) fn autorite_stricte(autorite: &str) -> bool {
    let (hote, port) = if let Some(ipv6) = autorite.strip_prefix('[') {
        let Some((ip, reste)) = ipv6.split_once(']') else {
            return false;
        };
        if ip.parse::<Ipv6Addr>().is_err() {
            return false;
        }
        (None, reste)
    } else {
        let fin = autorite.find(':').unwrap_or(autorite.len());
        let (hote, reste) = autorite.split_at(fin);
        (Some(hote), reste)
    };
    let hote_valide = hote.is_none_or(|h| {
        !h.is_empty()
            && h.bytes()
                .all(|c| c.is_ascii_alphanumeric() || matches!(c, b'-' | b'_' | b'.'))
    });
    let port_valide = port.is_empty()
        || port
            .strip_prefix(':')
            .is_some_and(|p| p.bytes().all(|c| c.is_ascii_digit()) && p.parse::<u16>().is_ok());
    hote_valide && port_valide
}

/// Vrai si le mot de passe confié à l'origine `demandee` peut partir vers
/// `url` : même origine ; ou, en https, un sous-domaine de l'hôte demandé, ou
/// un hôte du même fournisseur. Deux hôtes voisins ne suffisent pas : sous
/// `duckdns.org` ou `co.uk`, ils appartiennent à des personnes différentes.
fn confiee(demandee: &str, url: &str) -> bool {
    let Ok(cible) = origine(url) else {
        return false;
    };
    if cible.eq_ignore_ascii_case(demandee) {
        return true;
    }
    if !cible.starts_with("https://") {
        return false;
    }
    let (demande, vise) = (hote(demandee), hote(&cible));
    dans_domaine(&vise, &demande)
        || REPARTIS
            .iter()
            .any(|d| dans_domaine(&vise, d) && dans_domaine(&demande, d))
}

/// Fournisseurs qui répartissent leurs comptes sur plusieurs hôtes d'un
/// domaine qu'ils sont seuls à servir.
const REPARTIS: [&str; 3] = ["icloud.com", "gmx.net", "gmx.com"];

/// Vrai si `hote` est `domaine` ou l'un de ses sous-domaines ; une adresse IP
/// n'a pas de sous-domaine.
fn dans_domaine(hote: &str, domaine: &str) -> bool {
    hote == domaine
        || (domaine.parse::<IpAddr>().is_err()
            && hote
                .strip_suffix(domaine)
                .is_some_and(|reste| reste.ends_with('.')))
}

/// Hôte d'une origine, sans port, en minuscules.
fn hote(origine: &str) -> String {
    let autorite = origine.split_once("://").map_or(origine, |(_, a)| a);
    match autorite.rsplit_once(':') {
        Some((hote, port)) if port.bytes().all(|c| c.is_ascii_digit()) => hote,
        _ => autorite,
    }
    .to_ascii_lowercase()
}

/// Vrai si l'origine est ce poste même : un serveur d'essai, que rien ne
/// sépare du client.
fn est_locale(origine: &str) -> bool {
    let hote = hote(origine);
    hote == "localhost"
        || hote
            .trim_matches(['[', ']'])
            .parse::<IpAddr>()
            .is_ok_and(|ip| ip.is_loopback())
}

/// Adresse désignée par `href` dans une réponse de `base`.
fn resoudre(base: &str, href: &str) -> String {
    if href.contains("://") {
        return href.to_owned();
    }
    let Ok(origine) = origine(base) else {
        return href.to_owned();
    };
    if let Some(reste) = href.strip_prefix("//") {
        let schema = origine.split_once("://").map_or("https", |(s, _)| s);
        return format!("{schema}://{reste}");
    }
    if href.starts_with('/') {
        return format!("{origine}{href}");
    }
    let dossier = base
        .rsplit_once('/')
        .map_or(base, |(d, _)| d)
        .trim_end_matches('/');
    if dossier.len() < origine.len() {
        format!("{origine}/{href}")
    } else {
        format!("{dossier}/{href}")
    }
}

/// Élément dont on recueille le texte.
#[derive(Clone, Copy)]
enum Champ {
    Href,
    Nom,
    Principal,
    Dossier,
    Statut,
}

/// Propriétés de chaque réponse d'un multistatus, prises aux seuls
/// `propstat` de statut 200.
fn lire(xml: &str) -> Result<Vec<Proprietes>, ErreurCardDav> {
    let mut lecteur = NsReader::from_str(xml);
    let mut lues = Vec::new();
    let mut courante = Proprietes::default();
    let mut propstat = Proprietes::default();
    let mut propstat_ok = false;
    // Propriété englobante d'un `href` : principal ou dossier.
    let mut dans: Option<Champ> = None;
    let mut champ: Option<Champ> = None;
    let mut texte = String::new();
    loop {
        let (espace, evenement) = lecteur
            .read_resolved_event()
            .map_err(|e| ErreurCardDav::ReponseIllisible(e.to_string()))?;
        match evenement {
            Event::Start(debut) => {
                texte.clear();
                match (espace_de(&espace), debut.local_name().as_ref()) {
                    (Some(DAV), "response") => courante = Proprietes::default(),
                    (Some(DAV), "propstat") => {
                        propstat = Proprietes::default();
                        propstat_ok = false;
                    }
                    (Some(DAV), "current-user-principal") => dans = Some(Champ::Principal),
                    (Some(CARDDAV), "addressbook-home-set") => dans = Some(Champ::Dossier),
                    (Some(CARDDAV), "addressbook") => propstat.est_carnet = true,
                    (Some(DAV), "href") => champ = Some(dans.unwrap_or(Champ::Href)),
                    (Some(DAV), "displayname") => champ = Some(Champ::Nom),
                    (Some(DAV), "status") => champ = Some(Champ::Statut),
                    _ => {}
                }
            }
            Event::Empty(vide) => {
                if (espace_de(&espace), vide.local_name().as_ref())
                    == (Some(CARDDAV), "addressbook")
                {
                    propstat.est_carnet = true;
                }
            }
            Event::Text(t) => texte.push_str(&t.xml10_content()),
            Event::CData(c) => texte.push_str(&c.xml10_content()),
            Event::GeneralRef(r) => texte.push_str(&reference(&r)?),
            Event::End(fin) => {
                if let Some(champ) = champ.take() {
                    let valeur = texte.trim().to_owned();
                    match champ {
                        Champ::Href => courante.href = valeur,
                        Champ::Nom => propstat.nom = Some(valeur).filter(|v| !v.is_empty()),
                        Champ::Principal => propstat.principal = Some(valeur),
                        Champ::Dossier => propstat.dossiers.push(valeur),
                        Champ::Statut => propstat_ok = statut_ok(&valeur),
                    }
                }
                match fin.local_name().as_ref() {
                    "current-user-principal" | "addressbook-home-set" => dans = None,
                    "propstat" if propstat_ok => {
                        let lu = std::mem::take(&mut propstat);
                        courante.nom = lu.nom.or(courante.nom.take());
                        courante.principal = lu.principal.or(courante.principal.take());
                        courante.est_carnet |= lu.est_carnet;
                        courante.dossiers.extend(lu.dossiers);
                    }
                    "response" => lues.push(std::mem::take(&mut courante)),
                    _ => {}
                }
            }
            Event::Eof => break,
            _ => {}
        }
    }
    Ok(lues)
}

#[cfg(test)]
mod tests;
