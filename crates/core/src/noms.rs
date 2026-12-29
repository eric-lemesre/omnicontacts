//! Ordre du prénom et du nom de famille, à l'affichage ou pour le tri.
//!
//! Rien n'est réécrit dans la fiche : l'ordre ne vaut que pour présenter.

use crate::champ::Champ;
use crate::fiche::Fiche;
use crate::normalisation::{composantes, mots_plies};
use crate::vcard::decoder;

/// Ordre dans lequel présenter un nom de personne.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum OrdreNom {
    /// « Camille Exemple ».
    PrenomNom,
    /// « Exemple Camille ».
    NomPrenom,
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
    let parties: Vec<String> = fiche
        .valeurs(Champ::NomStructure)
        .first()
        .map(|v| composantes(&v.texte))
        .unwrap_or_default()
        .iter()
        .take(2)
        .map(|p| decoder(Champ::NomAffiche, p).trim().to_owned())
        .collect();
    let partie = |rang: usize| parties.get(rang).map_or("", String::as_str);
    let (famille, prenom) = (partie(0), partie(1));
    let Some(affiche) = affiche else {
        return joindre(prenom, famille, ordre);
    };
    if prenom.is_empty() {
        return Some(affiche.to_owned());
    }
    Some(reordonner(affiche, famille, ordre).unwrap_or_else(|| affiche.to_owned()))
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
