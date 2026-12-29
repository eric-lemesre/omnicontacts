//! Photos publiques d'une personne, demandées une à une aux services ouverts.
//!
//! Rien ici ne part de soi-même : l'appelant nomme le service et donne les
//! coordonnées de la fiche. Interroger un service lui révèle qu'on cherche
//! cette personne ; c'est pourquoi une redirection vers un autre service
//! n'est jamais suivie à l'aveugle (ADR-0023).
// [impl->req~recuperation-a-la-demande~1]

mod identite;
mod transport;

use serde_json::Value;

pub use identite::Identite;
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
    /// Le service n'a pas répondu, ou de façon inattendue.
    #[error("{0}")]
    Reseau(String),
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

    /// Photos publiques que ce service donne pour ces identités : le plus
    /// souvent aucune ou une.
    ///
    /// # Errors
    ///
    /// [`ErreurFournisseur`] à la première demande qui échoue.
    pub fn chercher(
        self,
        transport: &impl Transport,
        identites: &[Identite],
    ) -> Resultat<Vec<Vec<u8>>> {
        let mut images = Vec::new();
        for identite in identites {
            if let Some(image) = self.photo(transport, identite)? {
                images.push(image);
            }
        }
        Ok(images)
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
                let adresse =
                    texte(profil.as_ref(), "avatar").filter(|a| !a.ends_with("/missing.png"));
                adresse.map_or(Ok(None), |a| image(transport, a))
            }
            (Self::Bluesky, Identite::Compte { nom, .. }) => {
                let profil = profil(
                    transport,
                    &format!(
                        "https://public.api.bsky.app/xrpc/app.bsky.actor.getProfile?actor={nom}"
                    ),
                )?;
                texte(profil.as_ref(), "avatar").map_or(Ok(None), |a| image(transport, a))
            }
            (Self::Github, Identite::Compte { nom, .. }) => {
                let profil = profil(transport, &format!("https://api.github.com/users/{nom}"))?;
                texte(profil.as_ref(), "avatar_url")
                    .filter(|a| a.starts_with("https://avatars.githubusercontent.com/"))
                    .map_or(Ok(None), |a| {
                        let lien = if a.contains('?') { '&' } else { '?' };
                        image(transport, &format!("{a}{lien}s={COTE}"))
                    })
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
        500.. => Err(ErreurFournisseur::Reseau(format!(
            "le service répond {}",
            reponse.statut
        ))),
        _ => Ok(None),
    }
}

#[cfg(test)]
mod tests;
