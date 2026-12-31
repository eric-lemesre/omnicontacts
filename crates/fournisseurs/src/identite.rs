//! Ce qui désigne une personne auprès d'un service, tiré de ses coordonnées.
// [impl->req~recuperation-a-la-demande~1]

use ring::digest::{SHA256, digest};

use crate::Fournisseur;

/// Domaines, sous-domaines compris, qui ne tiennent pas d'instance Mastodon :
/// leurs profils s'écrivent parfois `/@nom` ou `/users/nom` eux aussi.
const PAS_MASTODON: [&str; 26] = [
    "bsky.app",
    "deviantart.com",
    "discord.com",
    "facebook.com",
    "flickr.com",
    "github.com",
    "gitlab.com",
    "google.com",
    "gravatar.com",
    "instagram.com",
    "libravatar.org",
    "linkedin.com",
    "matrix.to",
    "medium.com",
    "pinterest.com",
    "reddit.com",
    "snapchat.com",
    "stackoverflow.com",
    "substack.com",
    "t.me",
    "threads.com",
    "threads.net",
    "tiktok.com",
    "twitter.com",
    "x.com",
    "youtube.com",
];

/// Services de photos qu'on n'interroge que par eux-mêmes.
const SERVICES: [&str; 6] = [
    "bsky.app",
    "github.com",
    "githubusercontent.com",
    "gitlab.com",
    "gravatar.com",
    "libravatar.org",
];

/// Fins de nom réservées aux réseaux privés ; `box` est celle de routeurs.
const PRIVES: [&str; 7] = [
    "arpa",
    "box",
    "home",
    "internal",
    "lan",
    "local",
    "localhost",
];

/// Vrai si l'hôte est l'un de ces domaines, ou l'un de leurs sous-domaines.
fn releve(hote: &str, domaines: &[&str]) -> bool {
    domaines.iter().any(|d| {
        hote.strip_suffix(d)
            .is_some_and(|debut| debut.is_empty() || debut.ends_with('.'))
    })
}

/// Vrai si l'image qu'annonce une instance Mastodon peut être demandée : à un
/// hôte public, qui n'est pas un autre service de photos.
pub(crate) fn image_admise(adresse: &str) -> bool {
    decouper(adresse).is_some_and(|(hote, _)| !releve(&hote, &SERVICES))
}

/// Premiers segments d'adresse que GitHub et GitLab gardent pour eux.
const PAS_UN_COMPTE: [&str; 12] = [
    "about",
    "apps",
    "explore",
    "features",
    "groups",
    "help",
    "login",
    "marketplace",
    "orgs",
    "search",
    "settings",
    "sponsors",
];

/// Désignation d'une personne auprès d'un service.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Identite {
    /// Empreinte SHA-256 d'une adresse électronique.
    Empreinte(String),
    /// Compte, et l'hôte qui le tient.
    Compte {
        /// Hôte.
        hote: String,
        /// Nom du compte.
        nom: String,
    },
}

impl Fournisseur {
    /// Identités d'une fiche auprès de ce service, d'après ses adresses
    /// électroniques et ses sites. Une fiche qui n'en a pas n'y est jamais
    /// cherchée.
    #[must_use]
    pub fn identites(self, emails: &[String], sites: &[String]) -> Vec<Identite> {
        let mut trouvees: Vec<Identite> = match self {
            Self::Gravatar | Self::Libravatar => emails
                .iter()
                .filter(|e| e.contains('@'))
                .map(|e| Identite::Empreinte(empreinte(e)))
                .collect(),
            _ => sites.iter().filter_map(|s| self.compte(s)).collect(),
        };
        let mut vues = Vec::new();
        trouvees.retain(|i| {
            let nouvelle = !vues.contains(i);
            if nouvelle {
                vues.push(i.clone());
            }
            nouvelle
        });
        trouvees
    }

    fn compte(self, site: &str) -> Option<Identite> {
        let (hote, chemin) = decouper(site)?;
        let segments: Vec<&str> = chemin.split('/').filter(|s| !s.is_empty()).collect();
        let nom = match (self, segments.as_slice()) {
            (Self::Mastodon, _) if releve(&hote, &PAS_MASTODON) => return None,
            (Self::Mastodon, [profil]) => profil.strip_prefix('@')?,
            (Self::Mastodon, ["users", nom]) => nom,
            (Self::Bluesky, ["profile", nom]) if hote == "bsky.app" => nom,
            (Self::Github, [nom]) if hote == "github.com" && !PAS_UN_COMPTE.contains(nom) => nom,
            (Self::Gitlab, [nom]) if hote == "gitlab.com" && !PAS_UN_COMPTE.contains(nom) => nom,
            _ => return None,
        };
        // Recopié dans une adresse : rien qui puisse en changer le sens.
        let sur = |c: char| c.is_ascii_alphanumeric() || matches!(c, '-' | '_' | '.' | ':' | '@');
        (!nom.is_empty() && nom.chars().all(sur)).then(|| Identite::Compte {
            hote,
            nom: nom.to_owned(),
        })
    }
}

/// Empreinte d'une adresse électronique, comme l'attendent Gravatar et
/// Libravatar : sans blancs autour, en minuscules.
fn empreinte(email: &str) -> String {
    let texte = email.trim().to_lowercase();
    digest(&SHA256, texte.as_bytes())
        .as_ref()
        .iter()
        .map(|o| format!("{o:02x}"))
        .collect()
}

/// Hôte, sans `www.`, et chemin d'une adresse de site. Un hôte sans nom de
/// domaine, un port ou un identifiant la font écarter : la demande ne doit
/// pas pouvoir viser le réseau local.
pub(crate) fn decouper(site: &str) -> Option<(String, &str)> {
    let site = site.trim();
    let reste = site
        .split_once("://")
        .map_or(Some(site), |(schema, reste)| {
            let web = schema.eq_ignore_ascii_case("https") || schema.eq_ignore_ascii_case("http");
            web.then_some(reste)
        })?;
    let reste = reste.split(['?', '#']).next()?;
    let (hote, chemin) = reste.split_once('/')?;
    let hote = hote.to_ascii_lowercase();
    let hote = hote.strip_prefix("www.").unwrap_or(&hote);
    let etiquettes: Vec<&str> = hote.split('.').collect();
    let domaine = etiquettes.len() > 1
        && etiquettes
            .iter()
            .all(|e| !e.is_empty() && e.chars().all(|c| c.is_ascii_alphanumeric() || c == '-'))
        && etiquettes.last().is_some_and(|e| {
            e.starts_with(|c: char| c.is_ascii_alphabetic()) && !PRIVES.contains(e)
        });
    domaine.then(|| (hote.to_owned(), chemin))
}
