//! Ordre du prénom et du nom de famille, à l'affichage ou pour le tri, et
//! casse des noms à l'affichage.
//!
//! Rien n'est réécrit dans la fiche : ces choix ne valent que pour présenter.

use crate::champ::Champ;
use crate::fiche::Fiche;
use crate::identifiants::FicheId;
use crate::normalisation::{cle, composantes, mots_plies};
use crate::referentiel::Referentiel;
use crate::vcard::decoder;

/// Ordre dans lequel présenter un nom de personne.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum OrdreNom {
    /// « Camille Exemple ».
    PrenomNom,
    /// « Exemple Camille ».
    NomPrenom,
}

/// Casse dans laquelle présenter les noms.
// [impl->req~casse-des-noms~1]
#[derive(Debug, Clone, Copy, PartialEq, Eq, Default)]
pub enum CasseNom {
    /// Comme la fiche le porte.
    #[default]
    Saisie,
    /// « Camille de La Tour ».
    NomPropre,
    /// « CAMILLE DE LA TOUR ».
    Majuscules,
    /// « camille de la tour ».
    Minuscules,
}

/// Particules qui restent en minuscules dans un nom propre, sauf en tête.
const PARTICULES: [&str; 4] = ["d", "de", "des", "du"];

/// Longueur au plus d'un sigle gardé en majuscules dans un nom sans prénom.
const SIGLE: usize = 4;

/// Nom dans la casse voulue. `personne` : la fiche distingue un prénom ;
/// sinon un mot court en majuscules passe pour un sigle, et reste. Une adresse
/// e-mail qui tient lieu de nom ne change pas.
// [impl->req~casse-des-noms~1]
#[must_use]
pub fn dans_la_casse(nom: &str, casse: CasseNom, personne: bool) -> String {
    if nom.contains('@') {
        return nom.to_owned();
    }
    match casse {
        CasseNom::Saisie => nom.to_owned(),
        CasseNom::Majuscules => nom.to_uppercase(),
        CasseNom::Minuscules => nom.to_lowercase(),
        CasseNom::NomPropre => {
            let separateur = |c: char| c.is_whitespace() || matches!(c, '-' | '\'' | '’' | '.');
            nom.split_inclusive(separateur)
                .enumerate()
                .map(|(rang, segment)| {
                    let mot = segment.trim_end_matches(separateur);
                    let fin = &segment[mot.len()..];
                    let sigle = !personne && mot.chars().count() <= SIGLE;
                    propre(mot, rang == 0, sigle) + fin
                })
                .collect()
        }
    }
}

/// Un mot en nom propre. Celui qui mêle déjà les casses (« McDonald ») a été
/// écrit à dessein : il ne change pas, particule à part.
fn propre(mot: &str, en_tete: bool, sigle: bool) -> String {
    let minuscules = mot.to_lowercase();
    if !en_tete && PARTICULES.contains(&minuscules.as_str()) {
        return minuscules;
    }
    let tout_en_majuscules = mot == mot.to_uppercase();
    if (tout_en_majuscules && sigle) || (!tout_en_majuscules && mot != minuscules) {
        return mot.to_owned();
    }
    let mut lettres = minuscules.chars();
    lettres.next().map_or_else(String::new, |initiale| {
        initiale.to_uppercase().chain(lettres).collect()
    })
}

/// Vrai si la fiche distingue un prénom.
#[must_use]
pub fn a_un_prenom(fiche: &Fiche) -> bool {
    !parties(fiche).1.is_empty()
}

/// Nom d'une fiche dans l'ordre voulu ; rien si elle n'en a aucun.
///
/// Seul un nom affiché qui contient le nom de famille se réordonne : un
/// surnom ou une raison sociale restent tels quels, comme un nom dont la
/// source ne distingue pas le prénom du nom de famille.
// [impl->req~ordre-des-noms~1]
#[must_use]
pub fn dans_l_ordre(fiche: &Fiche, ordre: OrdreNom) -> Option<String> {
    let affiche = fiche
        .valeurs(Champ::NomAffiche)
        .first()
        .map(|v| v.texte.trim())
        .filter(|n| !n.is_empty());
    let (famille, prenom) = parties(fiche);
    let Some(affiche) = affiche else {
        return joindre(&prenom, &famille, ordre);
    };
    if prenom.is_empty() {
        return Some(affiche.to_owned());
    }
    Some(reordonner(affiche, &famille, ordre).unwrap_or_else(|| affiche.to_owned()))
}

/// Champs de nom à écarter : un nom affiché qui n'est que l'adresse ou le
/// numéro du contact n'en est pas un. Des sources l'inscrivent faute de
/// mieux, et Android le découpe ensuite en prénom et nom. Un nom détaillé
/// n'est écarté que s'il vient de ce découpage. Un nom blanc, qu'une vCard
/// porte parce que le format l'exige, n'en est pas un non plus.
// [impl->req~contact-sans-nom~1]
pub(crate) fn faux_noms<'a>(textes: impl Fn(Champ) -> Vec<&'a str>) -> Vec<Champ> {
    let blanc = |champ: Champ| {
        let noms = textes(champ);
        let vide = |t: &&str| t.chars().all(|c| c == ';' || c.is_whitespace());
        !noms.is_empty() && noms.iter().all(vide)
    };
    let blancs: Vec<Champ> = [Champ::NomAffiche, Champ::NomStructure]
        .into_iter()
        .filter(|champ| blanc(*champ))
        .collect();
    let Some(&affiche) = textes(Champ::NomAffiche).first() else {
        return blancs;
    };
    let repete = |champ: Champ| {
        let nom = cle(champ, affiche);
        !nom.is_empty() && textes(champ).iter().any(|t| cle(champ, t) == nom)
    };
    let sans_lettre = |texte: &str| !texte.chars().any(char::is_alphabetic);
    if !repete(Champ::Email) && !(sans_lettre(affiche) && repete(Champ::Telephone)) {
        return blancs;
    }
    let decoupe = textes(Champ::NomStructure)
        .first()
        .is_some_and(|n| n.contains('@') || sans_lettre(n));
    if decoupe {
        vec![Champ::NomAffiche, Champ::NomStructure]
    } else {
        vec![Champ::NomAffiche]
    }
}

impl Referentiel {
    /// Retire des fiches les noms qui n'en sont pas, enregistrés avant que
    /// la lecture des sources ne les écarte.
    // [impl->req~contact-sans-nom~1]
    pub fn oublier_faux_noms(&mut self) {
        let touchees: Vec<(FicheId, Vec<Champ>)> = self
            .fiches()
            .map(|fiche| {
                let faux = faux_noms(|champ| {
                    let valeurs = fiche.valeurs(champ).iter();
                    valeurs.map(|v| v.texte.as_str()).collect()
                });
                (fiche.id(), faux)
            })
            .filter(|(_, faux)| !faux.is_empty())
            .collect();
        for (id, faux) in touchees {
            if let Some(fiche) = self.fiche_mut(id) {
                for champ in faux {
                    fiche.vider(champ);
                }
            }
        }
    }
}

/// Nom de famille et prénom que la fiche distingue ; vides s'ils manquent.
fn parties(fiche: &Fiche) -> (String, String) {
    let mut parties = fiche
        .valeurs(Champ::NomStructure)
        .first()
        .map(|v| composantes(&v.texte))
        .unwrap_or_default()
        .into_iter()
        .map(|p| decoder(Champ::NomAffiche, &p).trim().to_owned());
    let famille = parties.next().unwrap_or_default();
    (famille, parties.next().unwrap_or_default())
}

/// Nom de famille et prénom selon lesquels trier. Rien si la fiche ne les
/// distingue pas, ou si elle se présente sous un autre nom, comme un surnom :
/// elle se range alors sous ce qu'on lit.
// [impl->req~tri-sur-plusieurs-champs~1]
#[must_use]
pub fn parties_de_tri(fiche: &Fiche) -> Option<(String, String)> {
    let (famille, prenom) = parties(fiche);
    if famille.is_empty() || prenom.is_empty() {
        return None;
    }
    let lu = mots_plies(&dans_l_ordre(fiche, OrdreNom::NomPrenom)?);
    lu.starts_with(&mots_plies(&famille))
        .then_some((famille, prenom))
}

/// Déplace le nom de famille dans un nom affiché ; rien s'il n'y figure pas,
/// ou si le prénom le précède déjà comme voulu.
fn reordonner(affiche: &str, famille: &str, ordre: OrdreNom) -> Option<String> {
    let mots: Vec<&str> = affiche.split_whitespace().collect();
    let plies: Vec<Vec<String>> = mots.iter().map(|m| mots_plies(m)).collect();
    let cherches: Vec<Vec<String>> = famille.split_whitespace().map(mots_plies).collect();
    if cherches.is_empty() || cherches.len() >= mots.len() {
        return None;
    }
    let debut = plies
        .windows(cherches.len())
        .position(|fenetre| fenetre == cherches)?;
    if debut > 0 && ordre == OrdreNom::PrenomNom {
        return None;
    }
    let (avant, suite) = mots.split_at_checked(debut)?;
    let (famille, apres) = suite.split_at_checked(cherches.len())?;
    let (reste, famille) = ([avant, apres].concat(), famille.join(" "));
    // « Exemple, Camille » : la virgule n'a plus lieu d'être.
    joindre(&reste.join(" "), famille.trim_end_matches(','), ordre)
}

fn joindre(prenom: &str, famille: &str, ordre: OrdreNom) -> Option<String> {
    let parties = match ordre {
        OrdreNom::PrenomNom => [prenom, famille],
        OrdreNom::NomPrenom => [famille, prenom],
    };
    let nom = parties
        .into_iter()
        .filter(|p| !p.is_empty())
        .collect::<Vec<_>>()
        .join(" ");
    (!nom.is_empty()).then_some(nom)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::champ::{Provenance, Valeur};
    use crate::fiche::ErreurFiche;
    use crate::temps::Horodatage;

    /// Nom présenté « prénom nom », puis « nom prénom ».
    fn deux_ordres(affiche: &str, structure: &str) -> Result<[Option<String>; 2], ErreurFiche> {
        let provenance = Provenance::referentiel(Horodatage::depuis_millis(1));
        let mut fiche = Fiche::nouvelle();
        for (champ, texte) in [
            (Champ::NomAffiche, affiche),
            (Champ::NomStructure, structure),
        ] {
            if !texte.is_empty() {
                fiche.definir(champ, vec![Valeur::new(texte, provenance)])?;
            }
        }
        Ok([OrdreNom::PrenomNom, OrdreNom::NomPrenom].map(|o| dans_l_ordre(&fiche, o)))
    }

    fn attendus(prenom_nom: &str, nom_prenom: &str) -> [Option<String>; 2] {
        [Some(prenom_nom.to_owned()), Some(nom_prenom.to_owned())]
    }

    // [utest->req~tri-sur-plusieurs-champs~1]
    #[test]
    fn un_surnom_se_trie_sous_ce_qu_on_lit_et_un_nom_sous_ses_parties() -> Result<(), ErreurFiche> {
        let provenance = Provenance::referentiel(Horodatage::depuis_millis(1));
        let parties = |affiche: &str, structure: &str| -> Result<_, ErreurFiche> {
            let mut fiche = Fiche::nouvelle();
            fiche.definir(Champ::NomAffiche, vec![Valeur::new(affiche, provenance)])?;
            fiche.definir(
                Champ::NomStructure,
                vec![Valeur::new(structure, provenance)],
            )?;
            Ok(parties_de_tri(&fiche))
        };

        assert_eq!(
            parties("Dr Zoé de La Tour", "de La Tour;Zoé;;Dr;")?,
            Some(("de La Tour".to_owned(), "Zoé".to_owned()))
        );
        assert_eq!(parties("Maman", "Exemple;Camille;;;")?, None);
        assert_eq!(parties("Garage du Port", "Port;;;;")?, None);
        Ok(())
    }

    // [utest->req~casse-des-noms~1]
    #[test]
    fn un_nom_propre_garde_particules_traits_d_union_et_casses_melees() {
        for (saisi, attendu) in [
            ("camille EXEMPLE", "Camille Exemple"),
            ("MARIE-ange d'ARTAGNAN", "Marie-Ange d'Artagnan"),
            ("Zoé DE LA TOUR", "Zoé de La Tour"),
            ("DE LA TOUR Zoé", "De La Tour Zoé"),
            ("ÉLODIE McDonald", "Élodie McDonald"),
            ("J.P. O'NEIL", "J.P. O'Neil"),
        ] {
            assert_eq!(dans_la_casse(saisi, CasseNom::NomPropre, true), attendu);
        }
    }

    // [utest->req~casse-des-noms~1]
    #[test]
    fn un_sigle_reste_en_majuscules_dans_un_nom_sans_prenom() {
        assert_eq!(
            dans_la_casse("EDF DÉPANNAGE", CasseNom::NomPropre, false),
            "EDF Dépannage"
        );
    }

    // [utest->req~casse-des-noms~1]
    #[test]
    fn une_adresse_qui_tient_lieu_de_nom_ne_change_pas() {
        let adresse = "camille@exemple.fr";

        for casse in [CasseNom::NomPropre, CasseNom::Majuscules] {
            assert_eq!(dans_la_casse(adresse, casse, false), adresse);
        }
    }

    // [utest->req~casse-des-noms~1]
    #[test]
    fn les_autres_casses_valent_pour_tout_le_nom() {
        let nom = "Élodie McDonald";

        assert_eq!(dans_la_casse(nom, CasseNom::Saisie, true), nom);
        assert_eq!(
            dans_la_casse(nom, CasseNom::Majuscules, true),
            "ÉLODIE MCDONALD"
        );
        assert_eq!(
            dans_la_casse(nom, CasseNom::Minuscules, true),
            "élodie mcdonald"
        );
    }

    // [utest->req~ordre-des-noms~1]
    #[test]
    fn un_nom_se_presente_dans_les_deux_ordres_quel_que_soit_celui_de_la_source()
    -> Result<(), ErreurFiche> {
        let voulus = attendus("Camille EXEMPLE", "EXEMPLE Camille");

        for affiche in ["Camille EXEMPLE", "EXEMPLE Camille", "EXEMPLE, Camille"] {
            assert_eq!(
                deux_ordres(affiche, "Exemple;Camille;;;")?,
                voulus,
                "{affiche}"
            );
        }
        Ok(())
    }

    #[test]
    fn un_nom_compose_et_un_titre_suivent() -> Result<(), ErreurFiche> {
        assert_eq!(
            deux_ordres("Dr Zoé de La Tour", "de La Tour;Zoé;;Dr;")?,
            attendus("Dr Zoé de La Tour", "de La Tour Dr Zoé")
        );
        Ok(())
    }

    #[test]
    fn un_surnom_ou_une_raison_sociale_restent_tels_quels() -> Result<(), ErreurFiche> {
        assert_eq!(
            deux_ordres("Maman", "Exemple;Camille;;;")?,
            attendus("Maman", "Maman")
        );
        assert_eq!(
            deux_ordres("Garage du Port", "Port;;;;")?,
            attendus("Garage du Port", "Garage du Port")
        );
        Ok(())
    }

    #[test]
    fn sans_nom_affiche_les_parties_du_nom_suffisent() -> Result<(), ErreurFiche> {
        assert_eq!(
            deux_ordres("", "Exemple;Camille;;;")?,
            attendus("Camille Exemple", "Exemple Camille")
        );
        assert_eq!(deux_ordres("", ";;;;")?, [None, None]);
        Ok(())
    }
}
