//! Lecture des clés publiques `OpenPGP` : de quoi les reconnaître, sans rien
//! prouver. Les signatures ne sont pas vérifiées : c'est l'utilisateur qui
//! compare l'empreinte, et l'outil de chiffrement qui juge la clé.
// [impl->req~cles-publiques-openpgp~1]

use base64::Engine as _;
use base64::engine::general_purpose::STANDARD;
use ring::digest::{Algorithm, Context, SHA1_FOR_LEGACY_USE_ONLY, SHA256};

const DEBUT: &str = "-----BEGIN PGP PUBLIC KEY BLOCK-----";
const FIN: &str = "-----END PGP PUBLIC KEY BLOCK-----";

/// Paquets de la RFC 9580 qui comptent ici.
const SIGNATURE: u8 = 2;
const CLE_SECRETE: u8 = 5;
const CLE_PUBLIQUE: u8 = 6;
const SOUS_CLE_SECRETE: u8 = 7;
const IDENTITE: u8 = 13;

/// Type d'une signature qui révoque la clé.
const REVOCATION: u8 = 0x20;

/// Clé publique, telle qu'elle se présente.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Cle {
    /// Empreinte, en hexadécimal majuscule.
    pub empreinte: String,
    /// Noms et adresses que la clé porte.
    pub identites: Vec<String>,
    /// Date de création, en secondes depuis le 1er janvier 1970.
    pub creation: u32,
    /// Vrai si la clé annonce sa révocation.
    pub revoquee: bool,
    /// Clé, en binaire.
    pub octets: Vec<u8>,
}

/// Refus d'un contenu qui n'est pas une clé publique lisible.
#[derive(Debug, Clone, Copy, PartialEq, Eq, thiserror::Error)]
pub enum ErreurCle {
    /// Aucune clé publique.
    #[error("aucune clé publique OpenPGP dans ce contenu")]
    Absente,
    /// Une clé privée ne doit se trouver chez personne d'autre.
    #[error("ce contenu porte une clé privée : elle ne se partage jamais")]
    Privee,
    /// Structure tronquée ou inconnue.
    #[error("clé OpenPGP illisible")]
    Illisible,
}

impl Cle {
    /// Vrai si la clé porte cette adresse électronique.
    #[must_use]
    pub fn porte(&self, email: &str) -> bool {
        let voulue = email.trim().to_lowercase();
        self.identites
            .iter()
            .any(|i| adresse(i).to_lowercase() == voulue)
    }
}

/// Adresse d'une identité « Nom <adresse> », ou l'identité entière.
fn adresse(identite: &str) -> &str {
    identite
        .rsplit_once('<')
        .and_then(|(_, reste)| reste.split_once('>'))
        .map_or(identite, |(adresse, _)| adresse)
        .trim()
}

/// Clés publiques d'un contenu, en texte (« armure ») ou en binaire.
///
/// # Errors
///
/// [`ErreurCle`] si le contenu n'en porte pas, ou en porte une privée.
pub fn lire(contenu: &[u8]) -> Result<Vec<Cle>, ErreurCle> {
    let texte = std::str::from_utf8(contenu).ok();
    let Some(texte) = texte.filter(|t| t.contains("-----BEGIN PGP")) else {
        return decouper(contenu);
    };
    if texte.contains("PRIVATE KEY BLOCK") {
        return Err(ErreurCle::Privee);
    }
    let mut cles = Vec::new();
    for bloc in texte.split(DEBUT).skip(1) {
        let (bloc, _) = bloc.split_once(FIN).ok_or(ErreurCle::Illisible)?;
        cles.extend(decouper(&desarmer(bloc)?)?);
    }
    if cles.is_empty() {
        return Err(ErreurCle::Absente);
    }
    Ok(cles)
}

/// Clé en texte, comme les outils l'échangent.
#[must_use]
pub fn armer(octets: &[u8]) -> String {
    let code = STANDARD.encode(octets);
    let mut texte = format!("{DEBUT}\n\n");
    for (rang, c) in code.chars().enumerate() {
        if rang > 0 && rang % 64 == 0 {
            texte.push('\n');
        }
        texte.push(c);
    }
    texte.push('\n');
    texte.push_str(FIN);
    texte.push('\n');
    texte
}

/// Corps binaire d'un bloc : sans ses en-têtes ni sa somme de contrôle.
fn desarmer(bloc: &str) -> Result<Vec<u8>, ErreurCle> {
    let code: String = bloc
        .lines()
        .map(str::trim)
        .skip_while(|l| l.is_empty())
        .skip_while(|l| l.contains(": "))
        .take_while(|l| !l.starts_with('='))
        .collect();
    STANDARD.decode(code).map_err(|_| ErreurCle::Illisible)
}

/// Paquet : son type, son corps, et ce qui le suit.
fn paquet(octets: &[u8]) -> Option<(u8, &[u8], &[u8])> {
    let (&entete, reste) = octets.split_first()?;
    if entete & 0x80 == 0 {
        return None;
    }
    let (genre, longueur, reste) = if entete & 0x40 == 0 {
        // Ancien format ; une longueur indéterminée n'a pas cours ici.
        let taille = match entete & 3 {
            0 => 1,
            1 => 2,
            2 => 4,
            _ => return None,
        };
        let (longueur, reste) = reste.split_at_checked(taille)?;
        ((entete >> 2) & 0x0F, gros_boutiste(longueur), reste)
    } else {
        let (&premier, reste) = reste.split_first()?;
        let (longueur, reste) = match premier {
            0..=191 => (usize::from(premier), reste),
            192..=223 => {
                let (&second, reste) = reste.split_first()?;
                let haut = (usize::from(premier) - 192) << 8;
                (haut + usize::from(second) + 192, reste)
            }
            // Longueur partielle : réservée aux données, jamais aux clés.
            224..=254 => return None,
            255 => {
                let (longueur, reste) = reste.split_at_checked(4)?;
                (gros_boutiste(longueur), reste)
            }
        };
        (entete & 0x3F, longueur, reste)
    };
    let (corps, suite) = reste.split_at_checked(longueur)?;
    Some((genre, corps, suite))
}

fn gros_boutiste(octets: &[u8]) -> usize {
    octets.iter().fold(0, |n, o| (n << 8) | usize::from(*o))
}

/// Sépare les clés d'une suite de paquets : chacune commence par sa clé
/// principale.
fn decouper(octets: &[u8]) -> Result<Vec<Cle>, ErreurCle> {
    if octets.is_empty() {
        return Err(ErreurCle::Absente);
    }
    let mut cles: Vec<Cle> = Vec::new();
    let mut reste = octets;
    while !reste.is_empty() {
        let (genre, corps, suite) = paquet(reste).ok_or(ErreurCle::Illisible)?;
        let brut = reste
            .get(..reste.len() - suite.len())
            .ok_or(ErreurCle::Illisible)?;
        match (genre, cles.last_mut()) {
            (CLE_SECRETE | SOUS_CLE_SECRETE, _) => return Err(ErreurCle::Privee),
            (CLE_PUBLIQUE, _) => cles.push(principale(corps, brut)?),
            (_, None) => return Err(ErreurCle::Absente),
            (_, Some(cle)) => {
                match genre {
                    IDENTITE => cle
                        .identites
                        .push(String::from_utf8_lossy(corps).into_owned()),
                    // Avant toute identité, elle porte sur la clé elle-même.
                    SIGNATURE if cle.identites.is_empty() && revoque(corps) => {
                        cle.revoquee = true;
                    }
                    _ => {}
                }
                cle.octets.extend_from_slice(brut);
            }
        }
        reste = suite;
    }
    Ok(cles)
}

fn revoque(signature: &[u8]) -> bool {
    match signature {
        [3, _, genre, ..] | [4..=6, genre, ..] => *genre == REVOCATION,
        _ => false,
    }
}

fn principale(corps: &[u8], brut: &[u8]) -> Result<Cle, ErreurCle> {
    let [version, a, b, c, d, ..] = corps else {
        return Err(ErreurCle::Illisible);
    };
    let longueur = u32::try_from(corps.len()).map_err(|_| ErreurCle::Illisible)?;
    let longue = longueur.to_be_bytes();
    let empreinte = match version {
        4 => {
            let [0, 0, courte @ ..] = &longue else {
                return Err(ErreurCle::Illisible);
            };
            condenser(&SHA1_FOR_LEGACY_USE_ONLY, 0x99, courte, corps)
        }
        6 => condenser(&SHA256, 0x9B, &longue, corps),
        _ => return Err(ErreurCle::Illisible),
    };
    Ok(Cle {
        empreinte,
        identites: Vec::new(),
        creation: u32::from_be_bytes([*a, *b, *c, *d]),
        revoquee: false,
        octets: brut.to_vec(),
    })
}

fn condenser(algorithme: &'static Algorithm, debut: u8, longueur: &[u8], corps: &[u8]) -> String {
    let mut contexte = Context::new(algorithme);
    contexte.update(&[debut]);
    contexte.update(longueur);
    contexte.update(corps);
    contexte
        .finish()
        .as_ref()
        .iter()
        .map(|o| format!("{o:02X}"))
        .collect()
}

#[cfg(test)]
mod tests {
    use super::*;

    const ALIX: &[u8] = include_bytes!("essais/alix.asc");

    type Essai = Result<(), Box<dyn std::error::Error>>;

    fn alix() -> Result<Cle, Box<dyn std::error::Error>> {
        Ok(lire(ALIX)?.pop().ok_or("aucune clé")?)
    }

    // [utest->req~cles-publiques-openpgp~1]
    #[test]
    fn une_cle_en_texte_donne_l_empreinte_que_calcule_gnupg() -> Essai {
        let cle = alix()?;

        assert_eq!(
            (
                cle.empreinte.as_str(),
                cle.identites.as_slice(),
                cle.creation,
                cle.revoquee
            ),
            (
                "41A381B2CB74ACE051968DCCF0181E419F3F338D",
                ["Alix Exemple <alix@exemple.org>".to_owned()].as_slice(),
                1_798_634_830,
                false
            )
        );
        Ok(())
    }

    #[test]
    fn une_cle_rendue_en_texte_se_relit() -> Essai {
        let cle = alix()?;

        assert_eq!(lire(armer(&cle.octets).as_bytes())?, [cle]);
        Ok(())
    }

    #[test]
    fn deux_cles_a_la_suite_se_separent() -> Essai {
        let cle = alix()?;
        let double = [cle.octets.as_slice(), &cle.octets].concat();

        assert_eq!(lire(&double)?, [cle.clone(), cle]);
        Ok(())
    }

    #[test]
    fn une_revocation_se_signale() -> Essai {
        let octets = alix()?.octets;
        let (_, _, suite) = paquet(&octets).ok_or("paquet")?;
        let (debut, fin) = octets
            .split_at_checked(octets.len() - suite.len())
            .ok_or("coupe")?;
        let revoquee = [debut, &[0xC2, 2, 4, REVOCATION], fin].concat();

        assert!(lire(&revoquee)?.iter().all(|c| c.revoquee));
        Ok(())
    }

    #[test]
    fn une_cle_privee_est_refusee_en_texte_comme_en_binaire() {
        let texte = b"-----BEGIN PGP PRIVATE KEY BLOCK-----\n\nxQ==\n";

        assert_eq!(
            (lire(texte), lire(&[0xC5, 1, 4])),
            (Err(ErreurCle::Privee), Err(ErreurCle::Privee))
        );
    }

    #[test]
    fn un_contenu_quelconque_ou_tronque_est_refuse() -> Essai {
        let octets = alix()?.octets;
        let tronquee = octets.get(..octets.len() - 1).ok_or("coupe")?;

        assert!(
            [b"bonjour".as_slice(), b"", tronquee]
                .iter()
                .all(|c| lire(c).is_err())
        );
        Ok(())
    }

    #[test]
    fn l_adresse_portee_se_compare_sans_la_casse() -> Essai {
        let cle = alix()?;

        assert_eq!(
            (cle.porte("Alix@Exemple.org"), cle.porte("lix@exemple.org")),
            (true, false)
        );
        Ok(())
    }
}
