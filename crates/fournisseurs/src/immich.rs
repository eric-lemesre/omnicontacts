//! Personnes nommées dans la photothèque Immich de l'utilisateur, et leur
//! visage. Son serveur, sa clé : seule la permission `person.read` sert.
// [impl->req~visages-d-immich~1]

use std::net::IpAddr;
use std::time::Duration;

use serde::Deserialize;
use ureq::Agent;

/// Durée maximale d'une demande, transfert compris.
const DELAI: Duration = Duration::from_secs(20);

/// Taille maximale d'une réponse : une page de mille personnes y tient.
const TAILLE_MAX: u64 = 8 * 1024 * 1024;

/// Personnes par page : le plus que le serveur accepte.
const PAR_PAGE: u32 = 1000;

/// Pages lues au plus : un serveur qui en annonce toujours une autre ne
/// retient pas l'application.
const PAGES_MAX: u32 = 50;

/// Personne nommée dans la photothèque.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Personne {
    /// Identifiant chez Immich.
    pub id: String,
    /// Nom donné par l'utilisateur.
    pub nom: String,
}

/// Échec d'un échange avec le serveur.
#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
pub enum ErreurImmich {
    /// L'adresse ne convient pas.
    #[error("adresse refusée : https://, ou http:// sur le réseau de la maison")]
    Adresse,
    /// La clé ne convient pas.
    #[error("clé refusée : vérifiez-la, et sa permission person.read")]
    Cle,
    /// Le serveur n'a pas répondu, ou de façon inattendue.
    #[error("{0}")]
    Reseau(String),
}

/// Serveur Immich de l'utilisateur.
pub struct Immich {
    agent: Agent,
    base: String,
    cle: String,
}

impl std::fmt::Debug for Immich {
    /// Sans la clé : un journal ne doit pas la porter.
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("Immich")
            .field("base", &self.base)
            .finish_non_exhaustive()
    }
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct Page {
    people: Vec<PersonneRecue>,
    #[serde(default)]
    has_next_page: bool,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct PersonneRecue {
    id: String,
    name: Option<String>,
    #[serde(default)]
    is_hidden: bool,
}

impl Immich {
    /// Serveur à cette adresse, telle que l'utilisateur la lit dans son
    /// navigateur, et clé d'API qu'il y a créée.
    ///
    /// # Errors
    ///
    /// [`ErreurImmich::Adresse`] pour une adresse en clair hors du réseau
    /// local, ou qui n'en est pas une.
    pub fn nouveau(adresse: &str, cle: &str) -> Result<Self, ErreurImmich> {
        let base = base(adresse).ok_or(ErreurImmich::Adresse)?;
        let cle = cle.trim();
        if cle.is_empty() || !cle.chars().all(|c| c.is_ascii_graphic()) {
            return Err(ErreurImmich::Cle);
        }
        let agent = Agent::config_builder()
            .timeout_global(Some(DELAI))
            .http_status_as_error(false)
            // Une redirection emporterait la clé ailleurs.
            .max_redirects(0)
            .max_redirects_will_error(false)
            .user_agent("OmniContacts")
            .build()
            .into();
        Ok(Self {
            agent,
            base,
            cle: cle.to_owned(),
        })
    }

    /// Personnes nommées et visibles.
    ///
    /// # Errors
    ///
    /// [`ErreurImmich`] si le serveur refuse la clé ou ne répond pas.
    pub fn personnes(&self) -> Result<Vec<Personne>, ErreurImmich> {
        let mut personnes = Vec::new();
        for page in 1..=PAGES_MAX {
            let corps = self.obtenir(&format!("people?page={page}&size={PAR_PAGE}"))?;
            let page: Page = serde_json::from_slice(&corps)
                .map_err(|_| ErreurImmich::Reseau("ce serveur n'est pas un Immich".to_owned()))?;
            personnes.extend(
                page.people
                    .into_iter()
                    .filter(|p| !p.is_hidden)
                    .filter_map(|p| {
                        let nom = p.name?.trim().to_owned();
                        (!nom.is_empty() && identifiant(&p.id))
                            .then_some(Personne { id: p.id, nom })
                    }),
            );
            if !page.has_next_page {
                break;
            }
        }
        Ok(personnes)
    }

    /// Visage d'une personne, dans son format d'origine.
    ///
    /// # Errors
    ///
    /// [`ErreurImmich`] si le serveur refuse la clé ou ne le donne pas.
    pub fn visage(&self, personne: &str) -> Result<Vec<u8>, ErreurImmich> {
        if !identifiant(personne) {
            return Err(ErreurImmich::Reseau("personne inconnue".to_owned()));
        }
        self.obtenir(&format!("people/{personne}/thumbnail"))
    }

    fn obtenir(&self, chemin: &str) -> Result<Vec<u8>, ErreurImmich> {
        let echec = |e: ureq::Error| {
            ErreurImmich::Reseau(
                match e {
                    ureq::Error::Timeout(_) => "le serveur ne répond pas",
                    ureq::Error::HostNotFound => "serveur introuvable",
                    ureq::Error::BodyExceedsLimit(_) => "réponse trop lourde",
                    _ => "connexion impossible",
                }
                .to_owned(),
            )
        };
        let mut reponse = self
            .agent
            .get(format!("{}/api/{chemin}", self.base))
            .header("x-api-key", &self.cle)
            .call()
            .map_err(echec)?;
        match reponse.status().as_u16() {
            200 => reponse
                .body_mut()
                .with_config()
                .limit(TAILLE_MAX)
                .read_to_vec()
                .map_err(echec),
            401 | 403 => Err(ErreurImmich::Cle),
            300..=399 => Err(ErreurImmich::Reseau(
                "le serveur renvoie ailleurs ; saisissez l'adresse finale".to_owned(),
            )),
            statut => Err(ErreurImmich::Reseau(format!("le serveur répond {statut}"))),
        }
    }
}

/// Identifiant recopié dans une adresse : rien qui en change le sens.
fn identifiant(id: &str) -> bool {
    !id.is_empty() && id.chars().all(|c| c.is_ascii_alphanumeric() || c == '-')
}

/// Adresse sans sa fin, ni le `/api` qu'on y ajoute ; en clair, seulement
/// sur le réseau local.
fn base(adresse: &str) -> Option<String> {
    let adresse = adresse.trim().trim_end_matches('/');
    let adresse = adresse.strip_suffix("/api").unwrap_or(adresse);
    let (schema, reste) = adresse.split_once("://").unwrap_or(("https", adresse));
    let schema = schema.to_ascii_lowercase();
    let origine = reste.split('/').next()?;
    let correcte = !origine.is_empty()
        && !reste.contains(['?', '#', '@', '\\'])
        && reste.chars().all(|c| c.is_ascii_graphic());
    let admis = match schema.as_str() {
        "https" => true,
        "http" => locale(origine),
        _ => false,
    };
    (correcte && admis).then(|| format!("{schema}://{reste}"))
}

/// Vrai pour une machine du réseau de la maison.
fn locale(origine: &str) -> bool {
    let hote = origine
        .strip_prefix('[')
        .and_then(|o| o.split(']').next())
        .or_else(|| origine.split(':').next())
        .unwrap_or(origine)
        .to_ascii_lowercase();
    match hote.parse::<IpAddr>() {
        Ok(IpAddr::V4(ip)) => ip.is_private() || ip.is_loopback() || ip.is_link_local(),
        Ok(IpAddr::V6(ip)) => {
            ip.is_loopback() || ip.is_unique_local() || ip.is_unicast_link_local()
        }
        Err(_) => {
            hote == "localhost"
                || [".local", ".lan", ".home", ".internal", ".home.arpa"]
                    .iter()
                    .any(|fin| hote.ends_with(fin))
        }
    }
}

#[cfg(test)]
mod tests {
    use std::io::{Read, Write};
    use std::net::TcpListener;
    use std::thread::JoinHandle;

    use super::*;

    type Essai = Result<(), Box<dyn std::error::Error>>;
    type Demandes = JoinHandle<std::io::Result<Vec<String>>>;

    /// Serveur local : une réponse par demande, dans l'ordre.
    fn serveur(reponses: Vec<(u16, &'static str)>) -> std::io::Result<(String, Demandes)> {
        let ecoute = TcpListener::bind("127.0.0.1:0")?;
        let adresse = format!("http://{}/", ecoute.local_addr()?);
        let fil = std::thread::spawn(move || {
            let mut demandes = Vec::new();
            for (statut, corps) in reponses {
                let (mut connexion, _) = ecoute.accept()?;
                let mut tampon = [0; 4096];
                let lus = connexion.read(&mut tampon)?;
                let texte = tampon.get(..lus).unwrap_or_default();
                demandes.push(String::from_utf8_lossy(texte).into_owned());
                write!(
                    connexion,
                    "HTTP/1.1 {statut} -\r\nContent-Length: {}\r\nConnection: close\r\n\r\n{corps}",
                    corps.len()
                )?;
            }
            Ok(demandes)
        });
        Ok((adresse, fil))
    }

    // [utest->req~visages-d-immich~1]
    #[test]
    fn les_personnes_nommees_et_visibles_se_lisent_page_par_page() -> Essai {
        let (adresse, fil) = serveur(vec![
            (
                200,
                r#"{"people":[{"id":"a-1","name":"Alix Exemple","isHidden":false},{"id":"b-2","name":"","isHidden":false},{"id":"c-3","name":null}],"hasNextPage":true}"#,
            ),
            (
                200,
                r#"{"people":[{"id":"d-4","name":"Camille","isHidden":true},{"id":"e/5","name":"Dominique"},{"id":"f-6","name":" Zoé "}]}"#,
            ),
        ])?;

        let personnes = Immich::nouveau(&adresse, " cle ")?.personnes()?;

        let demandes = fil.join().map_err(|_| "serveur arrêté")??;
        assert_eq!(
            personnes.iter().map(|p| p.nom.as_str()).collect::<Vec<_>>(),
            ["Alix Exemple", "Zoé"]
        );
        assert!(demandes.iter().zip(1..).all(|(d, page)| {
            d.starts_with(&format!("GET /api/people?page={page}&size=1000 "))
                && d.contains("x-api-key: cle\r\n")
        }));
        Ok(())
    }

    #[test]
    fn une_cle_refusee_se_distingue_d_une_panne() -> Essai {
        let (adresse, fil) = serveur(vec![(403, ""), (500, ""), (302, "")])?;
        let immich = Immich::nouveau(&adresse, "cle")?;

        let refus: Vec<_> = (0..3).filter_map(|_| immich.visage("a-1").err()).collect();

        fil.join().map_err(|_| "serveur arrêté")??;
        assert!(matches!(
            refus.as_slice(),
            [
                ErreurImmich::Cle,
                ErreurImmich::Reseau(_),
                ErreurImmich::Reseau(_)
            ]
        ));
        Ok(())
    }

    #[test]
    fn en_clair_seul_le_reseau_local_est_admis() {
        let admises = [
            "https://photos.exemple.org/api/",
            "photos.exemple.org",
            "http://192.168.1.20:2283",
            "http://nas.local:2283/",
            "http://[fd00::1]:2283",
        ];
        let refusees = [
            "http://photos.exemple.org",
            "http://192.168.1.20.exemple.org",
            "http://192.168.1.20@exemple.org",
            "ftp://nas.local",
            "",
        ];

        assert_eq!(
            admises.map(base),
            [
                "https://photos.exemple.org",
                "https://photos.exemple.org",
                "http://192.168.1.20:2283",
                "http://nas.local:2283",
                "http://[fd00::1]:2283",
            ]
            .map(|a| Some(a.to_owned()))
        );
        assert_eq!(refusees.map(base), [const { None }; 5]);
    }

    #[test]
    fn la_cle_ne_parait_pas_dans_un_journal() -> Essai {
        let immich = Immich::nouveau("https://photos.exemple.org", "tres-secrete")?;

        assert!(!format!("{immich:?}").contains("tres-secrete"));
        Ok(())
    }
}
