//! Demandes HTTP, derrière un trait que les essais remplacent.
// [impl->req~recuperation-a-la-demande~1]

use std::time::Duration;

use ureq::Agent;

use crate::ErreurFournisseur;

/// Durée maximale d'une demande, transfert compris.
const DELAI: Duration = Duration::from_secs(20);

/// Taille maximale d'une réponse : large pour un portrait.
const TAILLE_MAX: u64 = 8 * 1024 * 1024;

/// Réponse d'un service.
#[derive(Debug, Clone, PartialEq, Eq, Default)]
pub struct Reponse {
    /// Statut HTTP.
    pub statut: u16,
    /// Vrai si le service annonce qu'il n'accepte plus de demande.
    pub epuise: bool,
    /// Corps.
    pub corps: Vec<u8>,
}

/// Ce qui porte les demandes.
pub trait Transport {
    /// Demande une adresse, sans suivre de redirection.
    ///
    /// # Errors
    ///
    /// [`ErreurFournisseur::Reseau`] si le service ne répond pas.
    fn obtenir(&self, adresse: &str) -> Result<Reponse, ErreurFournisseur>;
}

/// Le réseau.
#[derive(Debug, Clone)]
pub struct Reseau(Agent);

impl Default for Reseau {
    fn default() -> Self {
        let reglage = Agent::config_builder()
            .timeout_global(Some(DELAI))
            .https_only(true)
            .http_status_as_error(false)
            .max_redirects(0)
            .max_redirects_will_error(false)
            .user_agent("OmniContacts")
            .build();
        Self(reglage.into())
    }
}

impl Transport for Reseau {
    fn obtenir(&self, adresse: &str) -> Result<Reponse, ErreurFournisseur> {
        // Le message tait l'adresse : elle désigne la personne cherchée.
        let echec = |e: ureq::Error| match e {
            ureq::Error::Timeout(_) => {
                ErreurFournisseur::Reseau("le service ne répond pas".to_owned())
            }
            ureq::Error::HostNotFound => {
                ErreurFournisseur::Reseau("service introuvable".to_owned())
            }
            ureq::Error::BodyExceedsLimit(_) => {
                ErreurFournisseur::Reseau("image trop lourde".to_owned())
            }
            _ => ErreurFournisseur::Reseau("connexion impossible".to_owned()),
        };
        let mut reponse = self.0.get(adresse).call().map_err(echec)?;
        let epuise = reponse
            .headers()
            .get("x-ratelimit-remaining")
            .is_some_and(|v| v.as_bytes() == b"0");
        let statut = reponse.status().as_u16();
        let corps = reponse
            .body_mut()
            .with_config()
            .limit(TAILLE_MAX)
            .read_to_vec()
            .map_err(echec)?;
        Ok(Reponse {
            statut,
            epuise,
            corps,
        })
    }
}
