//! Photos publiques d'une personne, demandées une à une aux services ouverts.
//!
//! Rien ici ne part de soi-même : l'appelant nomme le service et donne les
//! coordonnées de la fiche. Interroger un service lui révèle qu'on cherche
//! cette personne ; c'est pourquoi une redirection vers un autre service
//! n'est jamais suivie à l'aveugle (ADR-0023).
// [impl->req~recuperation-a-la-demande~1]

mod cles;
mod identite;
pub mod immich;
pub mod openpgp;
mod transport;

use serde_json::Value;

pub use cles::{Annuaire, DemandeCle, RechercheCles};
pub use identite::Identite;
use identite::image_admise;
pub use transport::{Reponse, Reseau, Transport};

/// Côté demandé, en points, aux services qui redimensionnent.
const COTE: u32 = 512;

/// Service de photos.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum Fournisseur {
    /// Gravatar, par l'empreinte de l'adresse électronique.
    Gravatar,
    /// Libravatar, par l'empreinte de l'adresse électronique.
    Libravatar,
    /// Instance Mastodon du profil.
    Mastodon,
    /// Bluesky, par le profil.
    Bluesky,
    /// GitHub, par le profil.
    Github,
    /// GitLab, par le profil.
    Gitlab,
}

/// Erreur d'un service.
#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
pub enum ErreurFournisseur {
    /// Le service refuse d'autres demandes pour le moment.
    #[error("le service limite les demandes ; réessayer plus tard")]
    Limite,
    /// L'hôte n'existe pas.
    #[error("service introuvable")]
    Introuvable,
    /// Le service n'a pas répondu, ou de façon inattendue.
    #[error("{0}")]
    Reseau(String),
}

/// Ce qu'a donné un service pour une fiche.
#[derive(Debug, Clone, PartialEq, Eq, Default)]
pub struct Recherche {
    /// Images reçues, dans leur format d'origine.
    pub images: Vec<Vec<u8>>,
    /// Dernier échec, s'il y en a eu.
    pub echec: Option<ErreurFournisseur>,
}

type Resultat<T> = Result<T, ErreurFournisseur>;

impl Fournisseur {
    /// Tous les services, dans l'ordre de présentation.
    pub const TOUS: [Self; 6] = [
        Self::Gravatar,
        Self::Libravatar,
        Self::Mastodon,
        Self::Bluesky,
        Self::Github,
        Self::Gitlab,
    ];

    /// Code enregistré.
    #[must_use]
    pub const fn code(self) -> &'static str {
        match self {
            Self::Gravatar => "gravatar",
            Self::Libravatar => "libravatar",
            Self::Mastodon => "mastodon",
            Self::Bluesky => "bluesky",
            Self::Github => "github",
            Self::Gitlab => "gitlab",
        }
    }

    /// Nom à afficher.
    #[must_use]
    pub const fn nom(self) -> &'static str {
        match self {
            Self::Gravatar => "Gravatar",
            Self::Libravatar => "Libravatar",
            Self::Mastodon => "Mastodon",
            Self::Bluesky => "Bluesky",
            Self::Github => "GitHub",
            Self::Gitlab => "GitLab",
        }
    }

    /// Service de ce code.
    #[must_use]
    pub fn depuis_code(code: &str) -> Option<Self> {
        Self::TOUS.into_iter().find(|f| f.code() == code)
    }

    /// Hôte à qui part la première demande pour cette identité.
    #[must_use]
    pub fn hote(self, identite: &Identite) -> &str {
        match (self, identite) {
            (Self::Mastodon, Identite::Compte { hote, .. }) => hote,
            (Self::Libravatar, _) => "libravatar.org",
            (Self::Mastodon, _) => "",
            (Self::Gravatar, _) => "gravatar.com",
            (Self::Bluesky, _) => "bsky.app",
            (Self::Github, _) => "github.com",
            (Self::Gitlab, _) => "gitlab.com",
        }
    }

    /// Demandes à faire, au plus, pour une identité : l'image, précédée du
    /// profil qui en donne l'adresse.
    #[must_use]
    pub const fn demandes(self) -> usize {
        match self {
            Self::Gravatar | Self::Libravatar => 1,
            _ => 2,
        }
    }

    /// Photos publiques que ce service donne pour ces identités : le plus
    /// souvent aucune ou une. Une identité en échec n'empêche pas les
    /// suivantes ; une limite atteinte arrête tout.
    pub fn chercher(self, transport: &impl Transport, identites: &[Identite]) -> Recherche {
        let mut recherche = Recherche::default();
        for identite in identites {
            match self.photo(transport, identite) {
                Ok(image) => recherche.images.extend(image),
                Err(erreur) => {
                    let limite = erreur == ErreurFournisseur::Limite;
                    recherche.echec = Some(erreur);
                    if limite {
                        break;
                    }
                }
            }
        }
        recherche
    }

    fn photo(self, transport: &impl Transport, identite: &Identite) -> Resultat<Option<Vec<u8>>> {
        match (self, identite) {
            (Self::Gravatar, Identite::Empreinte(empreinte)) => image(
                transport,
                &format!("https://gravatar.com/avatar/{empreinte}?s={COTE}&d=404"),
            ),
            // Sans image, Libravatar renvoie vers un relais de Gravatar : la
            // redirection compte pour une absence.
            (Self::Libravatar, Identite::Empreinte(empreinte)) => image(
                transport,
                &format!("https://seccdn.libravatar.org/avatar/{empreinte}?s={COTE}&d=404"),
            ),
            (Self::Mastodon, Identite::Compte { hote, nom }) => {
                let profil = profil(
                    transport,
                    &format!("https://{hote}/api/v1/accounts/lookup?acct={nom}"),
                )?;
                // L'image d'un compte qui n'en a pas choisi.
                let adresse = texte(profil.as_ref(), "avatar")
                    .filter(|a| !a.ends_with("/missing.png") && image_admise(a));
                adresse.map_or(Ok(None), |a| image(transport, a))
            }
            (Self::Bluesky, Identite::Compte { nom, .. }) => {
                let profil = profil(
                    transport,
                    &format!(
                        "https://public.api.bsky.app/xrpc/app.bsky.actor.getProfile?actor={nom}"
                    ),
                )?;
                texte(profil.as_ref(), "avatar")
                    .filter(|a| a.starts_with("https://cdn.bsky.app/"))
                    .map_or(Ok(None), |a| image(transport, a))
            }
            (Self::Github, Identite::Compte { nom, .. }) => {
                let profil = profil(transport, &format!("https://api.github.com/users/{nom}"))?;
                texte(profil.as_ref(), "avatar_url")
                    .filter(|a| a.starts_with("https://avatars.githubusercontent.com/"))
                    .map_or(Ok(None), |a| image(transport, a))
            }
            (Self::Gitlab, Identite::Compte { nom, .. }) => {
                let profil = profil(
                    transport,
                    &format!("https://gitlab.com/api/v4/users?username={nom}"),
                )?;
                // Un compte sans photo y renvoie à Gravatar : hors de GitLab,
                // l'adresse n'est pas suivie.
                texte(profil.as_ref().and_then(|p| p.get(0)), "avatar_url")
                    .filter(|a| a.starts_with("https://gitlab.com/"))
                    .map_or(Ok(None), |a| image(transport, a))
            }
            _ => Ok(None),
        }
    }
}

fn texte<'a>(profil: Option<&'a Value>, cle: &str) -> Option<&'a str> {
    profil?.get(cle)?.as_str()
}

/// Image servie à cette adresse ; aucune si elle n'existe pas ou si le
/// service renvoie ailleurs.
fn image(transport: &impl Transport, adresse: &str) -> Resultat<Option<Vec<u8>>> {
    if !adresse.starts_with("https://") {
        return Ok(None);
    }
    let reponse = transport.obtenir(adresse)?;
    let corps = corps(reponse)?;
    Ok(corps.filter(|c| !c.is_empty()))
}

fn profil(transport: &impl Transport, adresse: &str) -> Resultat<Option<Value>> {
    let reponse = transport.obtenir(adresse)?;
    // Une adresse de profil peut mener à tout autre chose qu'une API.
    Ok(corps(reponse)?.and_then(|c| serde_json::from_slice(&c).ok()))
}

/// Corps d'une réponse ; aucun pour une absence.
fn corps(reponse: Reponse) -> Resultat<Option<Vec<u8>>> {
    match reponse.statut {
        200 => Ok(Some(reponse.corps)),
        // GitHub annonce sa limite horaire par un 403.
        429 => Err(ErreurFournisseur::Limite),
        403 if reponse.epuise => Err(ErreurFournisseur::Limite),
        401 | 403 => Err(ErreurFournisseur::Reseau(
            "le service refuse la demande".to_owned(),
        )),
        500.. => Err(ErreurFournisseur::Reseau(format!(
            "le service répond {}",
            reponse.statut
        ))),
        _ => Ok(None),
    }
}

#[cfg(test)]
mod tests;
