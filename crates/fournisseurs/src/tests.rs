use std::cell::RefCell;

use super::*;

/// Service simulé : réponses prévues, et adresses demandées.
#[derive(Default)]
struct Simule {
    reponses: Vec<(&'static str, Reponse)>,
    demandes: RefCell<Vec<String>>,
}

impl Transport for Simule {
    fn obtenir(&self, adresse: &str) -> Resultat<Reponse> {
        self.demandes.borrow_mut().push(adresse.to_owned());
        Ok(self
            .reponses
            .iter()
            .find(|(debut, _)| adresse.starts_with(debut))
            .map_or(
                Reponse {
                    statut: 404,
                    ..Reponse::default()
                },
                |(_, reponse)| reponse.clone(),
            ))
    }
}

fn reponse(statut: u16, corps: &str) -> Reponse {
    Reponse {
        statut,
        corps: corps.as_bytes().to_vec(),
        ..Reponse::default()
    }
}

fn compte(hote: &str, nom: &str) -> Identite {
    Identite::Compte {
        hote: hote.to_owned(),
        nom: nom.to_owned(),
    }
}

fn identites(fournisseur: Fournisseur, sites: &[&str]) -> Vec<Identite> {
    let sites: Vec<String> = sites.iter().map(|s| (*s).to_owned()).collect();
    fournisseur.identites(&["alix@exemple.org".to_owned()], &sites)
}

#[test]
fn une_adresse_se_reconnait_quelle_que_soit_son_ecriture() {
    let emails = [
        " Alix@Exemple.org ".to_owned(),
        "alix@exemple.org".to_owned(),
    ];

    let trouvees = Fournisseur::Gravatar.identites(&emails, &[]);

    // SHA-256 de « alix@exemple.org », calculé par sha256sum.
    assert_eq!(
        trouvees,
        [Identite::Empreinte(
            "e335eacc84aafdbc5f3f03f6c7ce7c77d6067fa2f6c706e1ee8271b98006d628".to_owned()
        )]
    );
}

#[test]
fn chaque_profil_ne_va_qu_a_son_service() {
    let sites = [
        "https://mastodon.example/@alix",
        "https://bsky.app/profile/alix.example",
        "github.com/alix",
        "https://www.gitlab.com/alix/",
        "https://www.youtube.com/@alix",
        "https://github.com/alix/projet",
    ];

    let comptes: Vec<_> = Fournisseur::TOUS
        .into_iter()
        .skip(2)
        .map(|f| identites(f, &sites))
        .collect();

    assert_eq!(
        comptes,
        [
            vec![compte("mastodon.example", "alix")],
            vec![compte("bsky.app", "alix.example")],
            vec![compte("github.com", "alix")],
            vec![compte("gitlab.com", "alix")],
        ]
    );
}

// [utest->req~recuperation-a-la-demande~1]
#[test]
fn un_grand_service_n_est_pas_pris_pour_une_instance_mastodon() {
    let sites = [
        "https://youtube.com/users/alix",
        "https://m.youtube.com/@alix",
        "https://x.com/@alix",
        "https://alix.substack.com/@alix",
    ];

    assert_eq!(identites(Fournisseur::Mastodon, &sites), []);
}

// [utest->req~recuperation-a-la-demande~1]
#[test]
fn une_instance_ne_fait_pas_demander_une_adresse_locale_ni_un_autre_service() {
    let demandes = [
        "https://192.168.1.1:8443/a",
        "https://www.gravatar.com/avatar/1",
    ]
    .map(|avatar| {
        let transport = Simule {
            reponses: vec![(
                "https://mastodon.example/api/",
                reponse(200, &format!(r#"{{"avatar":"{avatar}"}}"#)),
            )],
            ..Simule::default()
        };
        Fournisseur::Mastodon.chercher(&transport, &[compte("mastodon.example", "alix")]);
        transport.demandes.borrow().len()
    });

    assert_eq!(demandes, [1, 1]);
}

#[test]
fn un_echec_n_emporte_pas_les_photos_des_autres_adresses() {
    let transport = Simule {
        reponses: vec![
            ("https://muette.example/", reponse(503, "")),
            (
                "https://mastodon.example/api/",
                reponse(200, r#"{"avatar":"https://files.example/a.png"}"#),
            ),
            ("https://files.example/a.png", reponse(200, "image")),
        ],
        ..Simule::default()
    };

    let recherche = Fournisseur::Mastodon.chercher(
        &transport,
        &[
            compte("muette.example", "alix"),
            compte("mastodon.example", "alix"),
        ],
    );

    assert_eq!(
        (recherche.images.len(), recherche.echec.is_some()),
        (1, true)
    );
}

#[test]
fn un_refus_ne_passe_pas_pour_une_absence() {
    let transport = Simule {
        reponses: vec![("https://mastodon.example/", reponse(401, ""))],
        ..Simule::default()
    };

    let recherche =
        Fournisseur::Mastodon.chercher(&transport, &[compte("mastodon.example", "alix")]);

    assert!(recherche.echec.is_some());
}

#[test]
fn une_adresse_locale_ou_piegee_n_est_jamais_interrogee() {
    let sites = [
        "https://192.168.1.1/@alix",
        "https://box.local/@alix",
        "https://localhost/@alix",
        "https://mastodon.example:8443/@alix",
        "https://moi@mastodon.example/@alix",
        "https://mastodon.example/@alix%26x=1",
        "ftp://mastodon.example/@alix",
        "https://192.168.1.0x1/@alix",
        "https://fritz.box/@alix",
        "https://routeur.home.arpa/@alix",
    ];

    assert_eq!(identites(Fournisseur::Mastodon, &sites), []);
}

// [utest->req~recuperation-a-la-demande~1]
#[test]
fn seul_le_service_demande_est_interroge() {
    let transport = Simule::default();
    let identites = identites(Fournisseur::Libravatar, &[]);

    Fournisseur::Libravatar.chercher(&transport, &identites);

    let demandes = transport.demandes.borrow();
    assert!(
        demandes.len() == 1
            && demandes
                .iter()
                .all(|d| d.starts_with("https://seccdn.libravatar.org/")),
        "{demandes:?}"
    );
}

// [utest->req~recuperation-a-la-demande~1]
#[test]
fn le_renvoi_de_libravatar_vers_gravatar_vaut_absence() {
    let transport = Simule {
        reponses: vec![("https://seccdn.libravatar.org/", reponse(302, "ailleurs"))],
        ..Simule::default()
    };

    let images = Fournisseur::Libravatar
        .chercher(&transport, &identites(Fournisseur::Libravatar, &[]))
        .images;

    assert_eq!((images.len(), transport.demandes.borrow().len()), (0, 1));
}

// [utest->req~recuperation-a-la-demande~1]
#[test]
fn un_compte_gitlab_sans_photo_ne_mene_pas_a_gravatar() {
    let transport = Simule {
        reponses: vec![(
            "https://gitlab.com/api/",
            reponse(
                200,
                r#"[{"avatar_url":"https://secure.gravatar.com/avatar/1"}]"#,
            ),
        )],
        ..Simule::default()
    };

    let images = Fournisseur::Gitlab
        .chercher(&transport, &[compte("gitlab.com", "alix")])
        .images;

    assert_eq!((images.len(), transport.demandes.borrow().len()), (0, 1));
}

#[test]
fn la_photo_d_un_profil_mastodon_se_telecharge() {
    let transport = Simule {
        reponses: vec![
            (
                "https://mastodon.example/api/v1/accounts/lookup?acct=alix",
                reponse(200, r#"{"avatar":"https://files.example/a.png"}"#),
            ),
            ("https://files.example/a.png", reponse(200, "image")),
        ],
        ..Simule::default()
    };

    let images = Fournisseur::Mastodon
        .chercher(&transport, &[compte("mastodon.example", "alix")])
        .images;

    assert_eq!(images, [b"image".to_vec()]);
}

#[test]
fn la_limite_d_un_service_se_distingue_d_une_absence() {
    let transport = Simule {
        reponses: vec![(
            "https://api.github.com/",
            Reponse {
                epuise: true,
                ..reponse(403, "")
            },
        )],
        ..Simule::default()
    };

    assert_eq!(
        Fournisseur::Github
            .chercher(&transport, &[compte("github.com", "alix")])
            .echec,
        Some(ErreurFournisseur::Limite)
    );
}
