//! Recherche de clés publiques `OpenPGP` : annuaire du domaine de l'adresse
//! (WKD), keys.openpgp.org, et compte GitHub.
// [impl->req~recherche-de-cles~1]

use ring::digest::{SHA1_FOR_LEGACY_USE_ONLY, digest};

use crate::identite::{Identite, decouper};
use crate::openpgp::{Cle, lire};
use crate::{ErreurFournisseur, Fournisseur, Resultat, Transport, corps};

/// Alphabet z-base-32.
const ZBASE32: &[u8; 32] = b"ybndrfg8ejkmcpqxot1uwisza345h769";

/// Annuaire de clés.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum Annuaire {
    /// Domaine de l'adresse (Web Key Directory).
    Domaine,
    /// keys.openpgp.org.
    KeysOpenpgp,
    /// GitHub, par le profil.
    Github,
}

/// Ce qu'un annuaire a donné pour une fiche.
#[derive(Debug, Clone, PartialEq, Eq, Default)]
pub struct RechercheCles {
    /// Clés trouvées, sans doublon.
    pub cles: Vec<Cle>,
    /// Dernier échec, s'il y en a eu.
    pub echec: Option<ErreurFournisseur>,
}

/// Une demande à faire : l'adresse cherchée, ou le nom d'un compte.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct DemandeCle {
    /// Hôte principal, à annoncer.
    pub hote: String,
    quoi: Quoi,
}

#[derive(Debug, Clone, PartialEq, Eq)]
enum Quoi {
    Email { local: String, domaine: String },
    Compte(String),
}

impl Annuaire {
    /// Tous les annuaires, dans l'ordre de présentation.
    pub const TOUS: [Self; 3] = [Self::Domaine, Self::KeysOpenpgp, Self::Github];

    /// Code enregistré.
    #[must_use]
    pub const fn code(self) -> &'static str {
        match self {
            Self::Domaine => "domaine",
            Self::KeysOpenpgp => "keys.openpgp.org",
            Self::Github => "github",
        }
    }

    /// Nom à afficher.
    #[must_use]
    pub const fn nom(self) -> &'static str {
        match self {
            Self::Domaine => "Domaine de l'adresse",
            Self::KeysOpenpgp => "keys.openpgp.org",
            Self::Github => "GitHub",
        }
    }

    /// Annuaire de ce code.
    #[must_use]
    pub fn depuis_code(code: &str) -> Option<Self> {
        Self::TOUS.into_iter().find(|a| a.code() == code)
    }

    /// Demandes à faire pour une fiche, d'après ses adresses et ses sites.
    #[must_use]
    pub fn demandes(self, emails: &[String], sites: &[String]) -> Vec<DemandeCle> {
        let mut demandes: Vec<DemandeCle> = Vec::new();
        let toutes: Vec<DemandeCle> = if self == Self::Github {
            Fournisseur::Github
                .identites(&[], sites)
                .into_iter()
                .filter_map(|i| match i {
                    Identite::Compte { hote, nom } => Some(DemandeCle {
                        hote,
                        quoi: Quoi::Compte(nom),
                    }),
                    Identite::Empreinte(_) => None,
                })
                .collect()
        } else {
            emails.iter().filter_map(|e| self.par_adresse(e)).collect()
        };
        for demande in toutes {
            if !demandes.contains(&demande) {
                demandes.push(demande);
            }
        }
        demandes
    }

    fn par_adresse(self, email: &str) -> Option<DemandeCle> {
        let (local, domaine) = email.trim().rsplit_once('@')?;
        if local.is_empty() {
            return None;
        }
        // Mêmes refus que pour un site : jamais une machine du réseau local.
        let entiere = domaine.to_lowercase();
        decouper(&format!("https://{entiere}/"))?;
        Some(DemandeCle {
            hote: match self {
                Self::Domaine => entiere.clone(),
                _ => "keys.openpgp.org".to_owned(),
            },
            quoi: Quoi::Email {
                local: local.to_owned(),
                domaine: entiere,
            },
        })
    }

    /// Clés que l'annuaire donne pour ces demandes. Une demande en échec
    /// n'empêche pas les suivantes ; une limite atteinte arrête tout.
    pub fn chercher(self, transport: &impl Transport, demandes: &[DemandeCle]) -> RechercheCles {
        let mut recherche = RechercheCles::default();
        for demande in demandes {
            match self.demander(transport, demande) {
                Ok(cles) => {
                    for cle in cles {
                        if !recherche.cles.contains(&cle) {
                            recherche.cles.push(cle);
                        }
                    }
                }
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

    fn demander(self, transport: &impl Transport, demande: &DemandeCle) -> Resultat<Vec<Cle>> {
        match &demande.quoi {
            Quoi::Compte(nom) => obtenir(transport, &format!("https://github.com/{nom}.gpg")),
            Quoi::Email { local, domaine } => {
                let cles = if self == Self::Domaine {
                    par_domaine(transport, local, domaine)?
                } else {
                    let email = encoder(&format!("{local}@{domaine}"));
                    let adresse = format!("https://keys.openpgp.org/vks/v1/by-email/{email}");
                    obtenir(transport, &adresse)?
                };
                // Un annuaire ne donne que la clé de l'adresse demandée.
                let voulue = format!("{local}@{domaine}");
                Ok(cles.into_iter().filter(|c| c.porte(&voulue)).collect())
            }
        }
    }
}

/// Méthode avancée d'abord ; la directe seulement si son sous-domaine
/// n'existe pas, comme le veut le protocole.
fn par_domaine(transport: &impl Transport, local: &str, domaine: &str) -> Resultat<Vec<Cle>> {
    let empreinte = zbase32(
        digest(
            &SHA1_FOR_LEGACY_USE_ONLY,
            local.to_ascii_lowercase().as_bytes(),
        )
        .as_ref(),
    );
    let fin = format!("hu/{empreinte}?l={}", encoder(local));
    let avancee = format!("https://openpgpkey.{domaine}/.well-known/openpgpkey/{domaine}/{fin}");
    let directe = format!("https://{domaine}/.well-known/openpgpkey/{fin}");
    match obtenir(transport, &avancee) {
        Err(ErreurFournisseur::Introuvable) => match obtenir(transport, &directe) {
            // Un domaine sans site n'a pas d'annuaire : rien d'anormal.
            Err(ErreurFournisseur::Introuvable) => Ok(Vec::new()),
            reponse => reponse,
        },
        reponse => reponse,
    }
}

/// Clés servies à cette adresse ; aucune si la réponse n'en est pas une.
fn obtenir(transport: &impl Transport, adresse: &str) -> Resultat<Vec<Cle>> {
    let corps = corps(transport.obtenir(adresse)?)?;
    Ok(corps.and_then(|c| lire(&c).ok()).unwrap_or_default())
}

/// Écriture z-base-32, telle que WKD l'emploie.
fn zbase32(octets: &[u8]) -> String {
    let mut texte = String::new();
    let (mut tampon, mut bits) = (0_u32, 0_u32);
    for octet in octets {
        tampon = (tampon << 8) | u32::from(*octet);
        bits += 8;
        while bits >= 5 {
            bits -= 5;
            texte.extend(lettre(tampon >> bits));
            tampon &= (1 << bits) - 1;
        }
    }
    if bits > 0 {
        texte.extend(lettre(tampon << (5 - bits)));
    }
    texte
}

fn lettre(valeur: u32) -> Option<char> {
    let rang = usize::try_from(valeur & 31).ok()?;
    ZBASE32.get(rang).map(|o| char::from(*o))
}

/// Texte recopié dans une adresse : seuls restent les signes neutres.
fn encoder(texte: &str) -> String {
    texte
        .bytes()
        .map(|o| match o {
            b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'-' | b'.' | b'_' | b'~' => {
                char::from(o).to_string()
            }
            _ => format!("%{o:02X}"),
        })
        .collect()
}

#[cfg(test)]
mod tests {
    use std::cell::RefCell;

    use super::*;
    use crate::Reponse;

    const ALIX: &str = include_str!("essais/alix.asc");

    /// Hôtes connus, et le contenu qu'ils servent ; les autres n'existent pas.
    struct Annuaires {
        servis: Vec<(&'static str, u16, &'static str)>,
        demandes: RefCell<Vec<String>>,
    }

    impl Annuaires {
        fn nouveaux(servis: &[(&'static str, u16, &'static str)]) -> Self {
            Self {
                servis: servis.to_vec(),
                demandes: RefCell::default(),
            }
        }
    }

    impl Transport for Annuaires {
        fn obtenir(&self, adresse: &str) -> Resultat<Reponse> {
            self.demandes.borrow_mut().push(adresse.to_owned());
            self.servis
                .iter()
                .find(|(debut, ..)| adresse.starts_with(debut))
                .map(|(_, statut, corps)| Reponse {
                    statut: *statut,
                    corps: corps.as_bytes().to_vec(),
                    ..Reponse::default()
                })
                .ok_or(ErreurFournisseur::Introuvable)
        }
    }

    fn textes(valeurs: &[&str]) -> Vec<String> {
        valeurs.iter().map(|v| (*v).to_owned()).collect()
    }

    // [utest->req~recherche-de-cles~1]
    #[test]
    fn l_empreinte_d_une_adresse_est_celle_de_l_exemple_du_protocole() {
        let annuaires = Annuaires::nouveaux(&[("https://openpgpkey.example.org/", 404, "")]);
        let demandes = Annuaire::Domaine.demandes(&textes(&["Joe.Doe@Example.ORG"]), &[]);

        Annuaire::Domaine.chercher(&annuaires, &demandes);

        assert_eq!(
            annuaires.demandes.into_inner(),
            [
                "https://openpgpkey.example.org/.well-known/openpgpkey/example.org/hu/iy9q119eutrkn8s1mk4r39qejnbu3n5q?l=Joe.Doe"
            ]
        );
    }

    #[test]
    fn sans_sous_domaine_le_domaine_lui_meme_est_demande() {
        let annuaires =
            Annuaires::nouveaux(&[("https://exemple.org/.well-known/openpgpkey/hu/", 200, ALIX)]);
        let demandes = Annuaire::Domaine.demandes(&textes(&["alix@exemple.org"]), &[]);

        assert_eq!(
            Annuaire::Domaine.chercher(&annuaires, &demandes).cles.len(),
            1
        );
    }

    #[test]
    fn un_domaine_sans_site_n_est_pas_un_echec() {
        let demandes = Annuaire::Domaine.demandes(&textes(&["alix@exemple.org"]), &[]);

        assert_eq!(
            Annuaire::Domaine.chercher(&Annuaires::nouveaux(&[]), &demandes),
            RechercheCles::default()
        );
    }

    #[test]
    fn la_cle_d_une_autre_adresse_est_ecartee() {
        let annuaires = Annuaires::nouveaux(&[("https://keys.openpgp.org/", 200, ALIX)]);
        let demandes = Annuaire::KeysOpenpgp
            .demandes(&textes(&["alix@exemple.org", "eve+1@exemple.org"]), &[]);

        let recherche = Annuaire::KeysOpenpgp.chercher(&annuaires, &demandes);

        assert_eq!(
            (recherche.cles.len(), annuaires.demandes.into_inner().last()),
            (
                1,
                Some(&"https://keys.openpgp.org/vks/v1/by-email/eve%2B1%40exemple.org".to_owned())
            )
        );
    }

    #[test]
    fn une_limite_arrete_la_recherche() {
        let annuaires = Annuaires::nouveaux(&[("https://keys.openpgp.org/", 429, "")]);
        let demandes =
            Annuaire::KeysOpenpgp.demandes(&textes(&["alix@exemple.org", "eve@exemple.org"]), &[]);

        let recherche = Annuaire::KeysOpenpgp.chercher(&annuaires, &demandes);

        assert_eq!(
            (recherche.echec, annuaires.demandes.into_inner().len()),
            (Some(ErreurFournisseur::Limite), 1)
        );
    }

    #[test]
    fn github_se_demande_par_le_compte_seul() {
        let annuaires = Annuaires::nouveaux(&[("https://github.com/alix.gpg", 200, ALIX)]);
        let demandes = Annuaire::Github.demandes(
            &textes(&["alix@exemple.org"]),
            &textes(&["https://github.com/alix", "https://exemple.org/alix"]),
        );

        assert_eq!(
            Annuaire::Github.chercher(&annuaires, &demandes).cles.len(),
            1
        );
    }

    #[test]
    fn une_adresse_locale_n_est_pas_cherchee() {
        let emails = textes(&[
            "a@localhost",
            "b@nas.local",
            "c@192.168.0.1",
            "sans arobase",
        ]);

        assert_eq!(Annuaire::Domaine.demandes(&emails, &[]), []);
    }
}
