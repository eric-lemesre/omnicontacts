//! Libellés d'un compte Google et contacts qu'ils rangent, lus par son API
//! People : son interface CardDAV ne les rend pas (ADR-0029). Lecture seule.
// [impl->req~groupes-suivis~1]

use std::collections::BTreeMap;
use std::time::Duration;

use omnicontacts_core::Champ;
use omnicontacts_core::groupes::ContactRange;
use serde_json::Value;
use ureq::Agent;

use crate::ErreurCardDav;
use crate::oauth::Jeton;

/// Adresse de l'API.
const API: &str = "https://people.googleapis.com/v1";

/// Durée maximale d'une demande, transfert compris.
const DELAI: Duration = Duration::from_secs(60);

/// Taille maximale d'une page de mille contacts.
const TAILLE_MAX: u64 = 16 * 1024 * 1024;

/// Pages lues au plus ; au-delà, la lecture échoue plutôt que d'être tronquée.
const PAGES_MAX: usize = 100;

/// Compte Google, le temps d'une lecture.
pub struct Libelles {
    agent: Agent,
    base: String,
    acces: Jeton,
}

impl std::fmt::Debug for Libelles {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("Libelles")
            .field("base", &self.base)
            .finish_non_exhaustive()
    }
}

impl Libelles {
    /// Compte auquel donne accès ce jeton.
    #[must_use]
    pub fn nouveau(acces: Jeton) -> Self {
        Self::a_l_adresse(API, acces)
    }

    fn a_l_adresse(base: &str, acces: Jeton) -> Self {
        let agent = Agent::config_builder()
            .timeout_global(Some(DELAI))
            .http_status_as_error(false)
            // Une redirection emporterait le jeton ailleurs.
            .max_redirects(0)
            .max_redirects_will_error(false)
            .user_agent("OmniContacts")
            .build()
            .into();
        Self {
            agent,
            base: base.to_owned(),
            acces,
        }
    }

    /// Tous les contacts du compte, avec les libellés que l'utilisateur leur a
    /// donnés ; ceux que Google tient lui-même sont laissés.
    ///
    /// # Errors
    ///
    /// [`ErreurCardDav`] si une page manque : une lecture incomplète ne vaut
    /// rien.
    pub fn contacts(&self) -> Result<Vec<ContactRange>, ErreurCardDav> {
        let libelles: BTreeMap<String, String> = self
            .pages("contactGroups?groupFields=name,groupType", "contactGroups")?
            .iter()
            .filter(|g| texte(g, "groupType") == Some("USER_CONTACT_GROUP"))
            .filter_map(|g| {
                Some((
                    texte(g, "resourceName")?.to_owned(),
                    texte(g, "name")?.to_owned(),
                ))
            })
            .collect();
        let personnes = self.pages(
            "people/me/connections?personFields=names,emailAddresses,phoneNumbers,memberships\
             &sources=READ_SOURCE_TYPE_CONTACT",
            "connections",
        )?;
        Ok(personnes.iter().map(|p| contact(p, &libelles)).collect())
    }

    /// Éléments de toutes les pages d'une liste.
    fn pages(&self, demande: &str, liste: &str) -> Result<Vec<Value>, ErreurCardDav> {
        let mut elements = Vec::new();
        let mut suite = String::new();
        for _ in 0..PAGES_MAX {
            let mut page =
                self.obtenir(&format!("{}/{demande}&pageSize=1000{suite}", self.base))?;
            // Une liste vide est omise de la réponse.
            if let Some(Value::Array(lus)) = page.get_mut(liste).map(Value::take) {
                elements.extend(lus);
            }
            match texte(&page, "nextPageToken").filter(|j| !j.is_empty()) {
                None => return Ok(elements),
                Some(jeton)
                    if jeton
                        .bytes()
                        .all(|o| o.is_ascii_alphanumeric() || b"-_.~".contains(&o)) =>
                {
                    suite = format!("&pageToken={jeton}");
                }
                // Un jeton de page est opaque : le reste s'échappe.
                Some(jeton) => {
                    let echappe: String = jeton.bytes().map(|o| format!("%{o:02X}")).collect();
                    suite = format!("&pageToken={echappe}");
                }
            }
        }
        Err(ErreurCardDav::ReponseIllisible("trop de pages".to_owned()))
    }

    fn obtenir(&self, adresse: &str) -> Result<Value, ErreurCardDav> {
        let echec = |e: ureq::Error| ErreurCardDav::Transport(e.to_string());
        let mut reponse = self
            .agent
            .get(adresse)
            .header("Authorization", format!("Bearer {}", self.acces.valeur()))
            .call()
            .map_err(echec)?;
        let code = reponse.status().as_u16();
        if code != 200 {
            return Err(ErreurCardDav::Statut {
                methode: "GET",
                code,
            });
        }
        let corps = reponse
            .body_mut()
            .with_config()
            .limit(TAILLE_MAX)
            .read_to_vec()
            .map_err(echec)?;
        // Sans le détail de l'erreur : elle peut citer un contact.
        let page: Value = serde_json::from_slice(&corps)
            .map_err(|_| ErreurCardDav::ReponseIllisible("ce n'est pas du JSON".to_owned()))?;
        page.is_object()
            .then_some(page)
            .ok_or_else(|| ErreurCardDav::ReponseIllisible("objet attendu".to_owned()))
    }
}

fn texte<'a>(objet: &'a Value, nom: &str) -> Option<&'a str> {
    objet.get(nom)?.as_str()
}

fn liste<'a>(objet: &'a Value, nom: &str) -> impl Iterator<Item = &'a Value> {
    objet
        .get(nom)
        .and_then(Value::as_array)
        .into_iter()
        .flatten()
}

fn contact(personne: &Value, libelles: &BTreeMap<String, String>) -> ContactRange {
    let moyens = |nom: &'static str, champ: Champ| {
        liste(personne, nom).filter_map(move |v| Some((champ, texte(v, "value")?.to_owned())))
    };
    ContactRange {
        nom: liste(personne, "names")
            .find_map(|n| texte(n, "displayName"))
            .map(str::to_owned),
        moyens: moyens("phoneNumbers", Champ::Telephone)
            .chain(moyens("emailAddresses", Champ::Email))
            .collect(),
        groupes: liste(personne, "memberships")
            .filter_map(|m| texte(m.get("contactGroupMembership")?, "contactGroupResourceName"))
            .filter_map(|id| libelles.get(id).cloned())
            .collect(),
    }
}

#[cfg(test)]
mod tests {
    // [utest->req~groupes-suivis~1]
    use std::io::{Read, Write};
    use std::net::TcpListener;
    use std::thread::JoinHandle;

    use super::*;

    type Essai = Result<(), Box<dyn std::error::Error>>;

    /// Serveur qui rend ces réponses dans l'ordre, puis les demandes reçues.
    fn serveur(
        reponses: Vec<(u16, String)>,
    ) -> std::io::Result<(String, JoinHandle<std::io::Result<Vec<String>>>)> {
        let ecoute = TcpListener::bind("127.0.0.1:0")?;
        let base = format!("http://{}", ecoute.local_addr()?);
        let fil = std::thread::spawn(move || {
            let mut recues = Vec::new();
            for (statut, corps) in reponses {
                let (mut flux, _) = ecoute.accept()?;
                let mut tampon = [0_u8; 4096];
                let lus = flux.read(&mut tampon)?;
                recues.push(
                    String::from_utf8_lossy(tampon.get(..lus).unwrap_or_default()).into_owned(),
                );
                write!(
                    flux,
                    "HTTP/1.1 {statut} X\r\nContent-Length: {}\r\nConnection: close\r\n\r\n{corps}",
                    corps.len()
                )?;
            }
            Ok(recues)
        });
        Ok((base, fil))
    }

    const GROUPES: &str = r#"{"contactGroups":[
        {"resourceName":"contactGroups/a1","groupType":"USER_CONTACT_GROUP","name":"Chorale"},
        {"resourceName":"contactGroups/myContacts","groupType":"SYSTEM_CONTACT_GROUP","name":"myContacts"}]}"#;

    #[test]
    fn les_contacts_de_toutes_les_pages_portent_leurs_libelles_et_eux_seuls() -> Essai {
        let premiere = r#"{"connections":[{"names":[{"displayName":"Alice Martin"}],
            "phoneNumbers":[{"value":"06 39 98 00 00"}],"emailAddresses":[{"value":"alice@example.org"}],
            "memberships":[{"contactGroupMembership":{"contactGroupResourceName":"contactGroups/a1"}},
                {"contactGroupMembership":{"contactGroupResourceName":"contactGroups/myContacts"}}]}],
            "nextPageToken":"p/2"}"#;
        let seconde = r#"{"connections":[{"names":[{"displayName":"Bruno Petit"}]}]}"#;
        let (base, fil) = serveur(vec![
            (200, GROUPES.to_owned()),
            (200, premiere.to_owned()),
            (200, seconde.to_owned()),
        ])?;

        let contacts = Libelles::a_l_adresse(&base, Jeton::new("ya29")).contacts()?;

        let recues = fil.join().map_err(|_| "serveur arrêté")??;
        assert_eq!(
            contacts,
            [
                ContactRange {
                    nom: Some("Alice Martin".to_owned()),
                    moyens: vec![
                        (Champ::Telephone, "06 39 98 00 00".to_owned()),
                        (Champ::Email, "alice@example.org".to_owned()),
                    ],
                    groupes: vec!["Chorale".to_owned()],
                },
                ContactRange {
                    nom: Some("Bruno Petit".to_owned()),
                    ..ContactRange::default()
                },
            ]
        );
        let derniere = recues.last().ok_or("aucune demande")?;
        assert!(derniere.contains("pageToken=%70%2F%32"), "{derniere}");
        assert!(
            derniere
                .to_lowercase()
                .contains("authorization: bearer ya29")
        );
        Ok(())
    }

    #[test]
    fn une_page_refusee_fait_echouer_toute_la_lecture() -> Essai {
        let premiere = r#"{"connections":[],"nextPageToken":"p2"}"#;
        let (base, _fil) = serveur(vec![
            (200, GROUPES.to_owned()),
            (200, premiere.to_owned()),
            (503, String::new()),
        ])?;
        let issue = Libelles::a_l_adresse(&base, Jeton::new("ya29")).contacts();
        assert_eq!(
            issue,
            Err(ErreurCardDav::Statut {
                methode: "GET",
                code: 503
            })
        );
        Ok(())
    }

    #[test]
    fn le_debug_tait_le_jeton() {
        let debug = format!("{:?}", Libelles::nouveau(Jeton::new("ya29.secret")));
        assert!(!debug.contains("ya29"), "{debug}");
    }
}
