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
        Self::nouveau(true)
    }
}

impl Reseau {
    /// [`Reseau`] ; les essais, sur un serveur local, se passent de HTTPS.
    fn nouveau(https_seul: bool) -> Self {
        let reglage = Agent::config_builder()
            .timeout_global(Some(DELAI))
            .https_only(https_seul)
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

#[cfg(test)]
mod tests {
    use std::io::{Read, Write};
    use std::net::TcpListener;

    use super::*;

    // [utest->req~recuperation-a-la-demande~1]
    #[test]
    fn une_redirection_n_est_pas_suivie() -> Result<(), Box<dyn std::error::Error>> {
        let serveur = TcpListener::bind("127.0.0.1:0")?;
        let adresse = format!("http://{}/", serveur.local_addr()?);
        let suite = format!(
            "HTTP/1.1 302 Found\r\nLocation: {adresse}ailleurs\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
        );
        let fil = std::thread::spawn(move || -> std::io::Result<TcpListener> {
            let (mut connexion, _) = serveur.accept()?;
            let _lus = connexion.read(&mut [0; 2048])?;
            connexion.write_all(suite.as_bytes())?;
            Ok(serveur)
        });

        let reponse = Reseau::nouveau(false).obtenir(&adresse)?;

        let serveur = fil.join().map_err(|_| "serveur arrêté")??;
        serveur.set_nonblocking(true)?;
        assert_eq!((reponse.statut, serveur.accept().is_err()), (302, true));
        Ok(())
    }

    #[test]
    fn une_adresse_sans_https_est_refusee() {
        assert!(Reseau::default().obtenir("http://127.0.0.1:9/").is_err());
    }
}
