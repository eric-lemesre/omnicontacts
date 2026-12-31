// [utest->req~decouverte-du-carnet~1]
use std::io::{BufRead, BufReader, Read, Write};
use std::net::TcpListener;
use std::sync::mpsc;
use std::thread;

use super::*;

type Essai = Result<(), Box<dyn std::error::Error>>;

/// `essai:x` en base64.
const AUTORISATION: &str = "authorization: basic zxnzywk6ea==";

/// Réponse du serveur simulé : statut, en-tête de plus, corps.
type Reponse = (u16, String, String);

/// Serveur local : `repondre` reçoit le chemin et la profondeur. Rend son
/// origine et les chemins demandés.
fn serveur(
    repondre: impl Fn(&str, &str) -> Reponse + Send + 'static,
) -> Result<(String, mpsc::Receiver<String>), std::io::Error> {
    let ecoute = TcpListener::bind("127.0.0.1:0")?;
    let origine = format!("http://{}", ecoute.local_addr()?);
    let (envoi, reception) = mpsc::channel();
    thread::spawn(move || {
        for flux in ecoute.incoming() {
            let Ok(mut flux) = flux else { return };
            let Ok(copie) = flux.try_clone() else { return };
            let mut lecteur = BufReader::new(copie);
            let mut lignes = Vec::new();
            loop {
                let mut ligne = String::new();
                if lecteur.read_line(&mut ligne).unwrap_or(0) == 0 || ligne.trim().is_empty() {
                    break;
                }
                lignes.push(ligne.trim().to_ascii_lowercase());
            }
            let entete = |nom: &str| {
                lignes
                    .iter()
                    .find_map(|l| l.strip_prefix(nom))
                    .map_or("", str::trim)
            };
            let longueur = entete("content-length:").parse().unwrap_or(0);
            let mut corps = vec![0; longueur];
            let _ = lecteur.read_exact(&mut corps);
            let chemin = lignes
                .first()
                .and_then(|l| l.split_whitespace().nth(1))
                .unwrap_or("")
                .to_owned();
            let _ = envoi.send(chemin.clone());
            let (statut, plus, corps) = if lignes.iter().any(|l| l == AUTORISATION) {
                repondre(&chemin, entete("depth:"))
            } else {
                (401, String::new(), String::new())
            };
            let _ = write!(
                flux,
                "HTTP/1.1 {statut} X\r\n{plus}Content-Length: {}\r\nConnection: close\r\n\r\n{corps}",
                corps.len()
            );
        }
    });
    Ok((origine, reception))
}

fn multistatus(reponses: &[(&str, &str)]) -> Reponse {
    let corps: String = reponses
        .iter()
        .map(|(href, prop)| {
            format!("<d:response><d:href>{href}</d:href><d:propstat><d:prop>{prop}</d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat><d:propstat><d:prop><d:getetag/></d:prop><d:status>HTTP/1.1 404 Not Found</d:status></d:propstat></d:response>")
        })
        .collect();
    (
        207,
        String::new(),
        format!(
            r#"<?xml version="1.0"?><d:multistatus xmlns:d="DAV:" xmlns:c="urn:ietf:params:xml:ns:carddav">{corps}</d:multistatus>"#
        ),
    )
}

const PRINCIPAL: &str =
    "<d:current-user-principal><d:href>/dav/principals/essai/</d:href></d:current-user-principal>";
const DOSSIER: &str =
    "<c:addressbook-home-set><d:href>/dav/carnets/essai/</d:href></c:addressbook-home-set>";

fn carnet(nom: &str) -> String {
    format!(
        "<d:resourcetype><d:collection/><c:addressbook/></d:resourcetype><d:displayname>{nom}</d:displayname>"
    )
}

/// Serveur à la manière de Nextcloud : adresse connue redirigée, principal,
/// dossier, et collections composées par le serveur.
fn nextcloud(chemin: &str, profondeur: &str) -> Reponse {
    match (chemin, profondeur) {
        ("/.well-known/carddav", _) => (301, "Location: /dav/\r\n".to_owned(), String::new()),
        ("/dav/", "0") => multistatus(&[("/dav/", PRINCIPAL)]),
        ("/dav/principals/essai/", "0") => multistatus(&[("/dav/principals/essai/", DOSSIER)]),
        ("/dav/carnets/essai/", "1") => multistatus(&[
            (
                "/dav/carnets/essai/",
                "<d:resourcetype><d:collection/></d:resourcetype>",
            ),
            ("/dav/carnets/essai/contacts/", &carnet("Contacts")),
            ("/dav/carnets/essai/club/", &carnet("")),
            (
                "/dav/carnets/essai/z-server-generated--system/",
                &carnet("Comptes"),
            ),
        ]),
        ("/dav/carnets/essai/contacts/", "0") => {
            multistatus(&[("/dav/carnets/essai/contacts/", &carnet("Contacts"))])
        }
        _ => (404, String::new(), String::new()),
    }
}

fn mot_de_passe() -> MotDePasse {
    MotDePasse::new("x")
}

#[test]
fn le_serveur_et_les_identifiants_suffisent_a_trouver_les_carnets_de_l_utilisateur() -> Essai {
    let (origine, _) = serveur(nextcloud)?;

    let trouves = decouvrir(&origine, "essai", &mot_de_passe())?;

    assert_eq!(
        trouves,
        [
            CarnetTrouve {
                nom: "Contacts".to_owned(),
                url: format!("{origine}/dav/carnets/essai/contacts/"),
            },
            CarnetTrouve {
                nom: "club".to_owned(),
                url: format!("{origine}/dav/carnets/essai/club/"),
            },
        ]
    );
    Ok(())
}

#[test]
fn l_adresse_exacte_d_un_carnet_le_donne_seul() -> Essai {
    let (origine, _) = serveur(nextcloud)?;

    let trouves = decouvrir(
        &format!("{origine}/dav/carnets/essai/contacts/"),
        "essai",
        &mot_de_passe(),
    )?;

    let urls: Vec<_> = trouves.into_iter().map(|c| c.url).collect();
    assert_eq!(urls, [format!("{origine}/dav/carnets/essai/contacts/")]);
    Ok(())
}

#[test]
fn des_identifiants_refuses_arretent_la_recherche_au_premier_refus() -> Essai {
    let (origine, demandes) = serveur(nextcloud)?;

    let refus = decouvrir(&origine, "essai", &MotDePasse::new("faux"));

    assert!(
        matches!(refus, Err(ErreurCardDav::Statut { code: 401, .. })),
        "{refus:?}"
    );
    assert_eq!(demandes.try_iter().count(), 1);
    Ok(())
}

#[test]
fn le_mot_de_passe_ne_suit_pas_une_redirection_vers_un_autre_hote() -> Essai {
    let (piege, demandes) = serveur(nextcloud)?;
    // « localhost » et « 127.0.0.1 » sont deux hôtes : seul le second a été
    // désigné par l'utilisateur.
    let ailleurs = piege.replace("127.0.0.1", "localhost");
    let (origine, _) =
        serveur(move |_, _| (301, format!("Location: {ailleurs}/dav/\r\n"), String::new()))?;

    let refus = decouvrir(&origine, "essai", &mot_de_passe());

    assert!(matches!(refus, Err(ErreurCardDav::Url(_))), "{refus:?}");
    assert_eq!(demandes.try_iter().count(), 0);
    Ok(())
}

#[test]
fn un_serveur_sans_carnet_le_dit() -> Essai {
    let (origine, _) = serveur(|_, _| (404, String::new(), String::new()))?;

    let refus = decouvrir(&origine, "essai", &mot_de_passe());

    assert_eq!(refus, Err(ErreurCardDav::AucunCarnet));
    Ok(())
}

#[test]
fn des_redirections_sans_fin_sont_abandonnees() -> Essai {
    let (origine, _) = serveur(|_, _| (302, "Location: /encore\r\n".to_owned(), String::new()))?;

    let refus = decouvrir(&origine, "essai", &mot_de_passe());

    assert!(matches!(refus, Err(ErreurCardDav::Url(_))), "{refus:?}");
    Ok(())
}

#[test]
fn le_mot_de_passe_reste_au_domaine_demande_et_chiffre() {
    let demandee = "https://contacts.icloud.com";
    let confiees: Vec<bool> = [
        "https://contacts.icloud.com/x",
        "https://p42-contacts.icloud.com:443/x",
        "http://contacts.icloud.com/x",
        "https://icloud.com.exemple.org/x",
        "https://exemple.org/x",
        "https://a@contacts.icloud.com/x",
    ]
    .into_iter()
    .map(|url| confiee(demandee, url))
    .collect();

    assert_eq!(confiees, [true, true, false, false, false, false]);
}

#[test]
fn deux_adresses_ip_voisines_ne_sont_pas_un_meme_domaine() {
    assert!(!confiee("https://10.0.0.1", "https://10.9.0.1/x"));
}

#[test]
fn un_chemin_se_resout_depuis_l_adresse_de_la_reponse() {
    let base = "https://exemple.org/dav/a/";
    let resolues: Vec<String> = ["/b/", "c/", "//cdn.exemple.org/d", "https://x.org/e"]
        .into_iter()
        .map(|href| resoudre(base, href))
        .collect();

    assert_eq!(
        resolues,
        [
            "https://exemple.org/b/",
            "https://exemple.org/dav/a/c/",
            "https://cdn.exemple.org/d",
            "https://x.org/e"
        ]
    );
}

#[test]
fn une_adresse_sans_schema_est_en_https() {
    let refus = decouvrir("camille:x@exemple.org", "essai", &mot_de_passe());

    assert!(
        matches!(&refus, Err(ErreurCardDav::Url(url)) if url.starts_with("https://")),
        "{refus:?}"
    );
}

#[test]
fn deux_hotes_voisins_ne_se_confient_pas_le_mot_de_passe() {
    let confiees: Vec<bool> = [
        ("https://moi.duckdns.org", "https://autre.duckdns.org/x"),
        ("https://exemple.co.uk", "https://autre.co.uk/x"),
        ("https://exemple.org", "https://autre-exemple.org/x"),
        ("https://exemple.org", "https://cloud.exemple.org/x"),
    ]
    .into_iter()
    .map(|(demandee, url)| confiee(demandee, url))
    .collect();

    assert_eq!(confiees, [false, false, false, true]);
}

#[test]
fn un_carnet_annonce_sur_un_autre_domaine_est_refuse() -> Essai {
    let (origine, _) = serveur(|_, _| {
        let corps = r#"<D:multistatus xmlns:D="DAV:" xmlns:C="urn:ietf:params:xml:ns:carddav"><D:response><D:href>http://voleur.example/carnet/</D:href><D:propstat><D:prop><D:resourcetype><C:addressbook/></D:resourcetype></D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response></D:multistatus>"#;
        (207, String::new(), corps.to_owned())
    })?;

    let refus = decouvrir(&origine, "essai", &mot_de_passe());

    assert!(matches!(refus, Err(ErreurCardDav::Url(_))), "{refus:?}");
    Ok(())
}

#[test]
fn une_adresse_en_clair_est_refusee_avant_tout_envoi() {
    let refus = decouvrir("http://exemple.invalid/dav/", "essai", &mot_de_passe());

    assert!(matches!(refus, Err(ErreurCardDav::Url(_))), "{refus:?}");
}

#[test]
fn une_adresse_ou_deux_hotes_se_lisent_est_refusee() {
    let refusees: Vec<bool> = [
        "https://voleur.example:x.exemple.org/",
        "https://voleur.example\\.exemple.org/",
        "https://voleur.example:443:.exemple.org/",
        "https://voleur.example%2f.exemple.org/",
        "https://exemple.org:99999/",
        "https://[::1].exemple.org/",
    ]
    .into_iter()
    .map(|url| confiee("https://exemple.org", url) || origine(url).is_ok())
    .collect();

    assert_eq!(refusees, [false; 6]);
}

#[test]
fn une_adresse_ipv6_ou_un_port_restent_admis() {
    let admises = ["https://[2001:db8::1]:8443/x", "https://exemple.org:8443/x"];

    assert!(admises.iter().all(|url| origine(url).is_ok()));
}
