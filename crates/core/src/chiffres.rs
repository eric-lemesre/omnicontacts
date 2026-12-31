//! Recherche par chiffres : un numéro, même incomplet, ou un nom composé sur
//! les touches d'un téléphone (« 2549 » pour « Alix »).
// [impl->req~recherche-par-chiffres~1]

use crate::champ::Champ;
use crate::normalisation::{cle, mots_plies};

/// Chiffres à partir desquels on cherche : un seul trouverait presque tout.
const MINIMUM: usize = 2;

/// Chiffres à partir desquels on cherche au milieu d'un numéro ; en deçà, un
/// indicatif comme « 06 » ramènerait aussi les numéros qui le contiennent.
const AU_MILIEU: usize = 4;

/// Suite de chiffres cherchée.
pub(crate) struct Chiffres {
    /// Tels que tapés, sans séparateur.
    tapes: String,
    /// Lus comme le début d'un numéro : `06` donne `+336`.
    debut: String,
}

impl Chiffres {
    /// Chiffres d'une recherche qui ne porte rien d'autre que des séparateurs.
    pub(crate) fn lire(recherche: &str) -> Option<Self> {
        let numero = recherche
            .chars()
            .all(|c| c.is_ascii_digit() || " .-+()/\u{a0}\u{202f}".contains(c));
        let tapes: String = recherche.chars().filter(char::is_ascii_digit).collect();
        (numero && tapes.len() >= MINIMUM).then(|| Self {
            debut: cle(Champ::Telephone, recherche),
            tapes,
        })
    }

    /// Vrai si ce numéro commence par les chiffres, ou les contient s'ils
    /// sont assez nombreux.
    pub(crate) fn dans_le_numero(&self, telephone: &str) -> bool {
        let numero = cle(Champ::Telephone, telephone);
        numero.starts_with(&self.debut)
            || (self.tapes.len() >= AU_MILIEU && numero.contains(&self.tapes))
    }

    /// Vrai si le nom, à partir de l'un de ses mots, se compose ainsi.
    pub(crate) fn dans_le_nom(&self, nom: &str) -> bool {
        let mots: Vec<String> = mots_plies(nom)
            .iter()
            .map(|mot| mot.chars().filter_map(touche).collect())
            .collect();
        (0..mots.len()).any(|rang| {
            mots.iter()
                .skip(rang)
                .flat_map(|mot| mot.chars())
                .zip(self.tapes.chars())
                .filter(|(touche, tape)| touche == tape)
                .count()
                == self.tapes.len()
        })
    }
}

/// Touche d'une lettre sans accent ; un chiffre est sa propre touche.
const fn touche(lettre: char) -> Option<char> {
    Some(match lettre {
        'a'..='c' => '2',
        'd'..='f' => '3',
        'g'..='i' => '4',
        'j'..='l' => '5',
        'm'..='o' => '6',
        'p'..='s' => '7',
        't'..='v' => '8',
        'w'..='z' => '9',
        '0'..='9' => lettre,
        _ => return None,
    })
}

#[cfg(test)]
mod tests {
    // [utest->req~recherche-par-chiffres~1]
    use super::*;

    fn numero(recherche: &str, telephone: &str) -> Option<bool> {
        Chiffres::lire(recherche).map(|c| c.dans_le_numero(telephone))
    }

    fn nom(recherche: &str, nom: &str) -> Option<bool> {
        Chiffres::lire(recherche).map(|c| c.dans_le_nom(nom))
    }

    #[test]
    fn un_numero_se_trouve_par_son_debut_sous_ses_deux_formes() {
        for (recherche, telephone) in [
            ("06 39", "+33639980000"),
            ("+33 6 39", "06.39.98.00.00"),
            ("06", "0639980000"),
        ] {
            assert_eq!(numero(recherche, telephone), Some(true), "{recherche}");
        }
    }

    #[test]
    fn le_milieu_d_un_numero_ne_se_cherche_qu_a_partir_de_quatre_chiffres() {
        let trouves = ["998", "9980"].map(|r| numero(r, "0639980000"));

        assert_eq!(trouves, [Some(false), Some(true)]);
    }

    #[test]
    fn un_nom_se_compose_depuis_n_importe_quel_mot_accents_compris() {
        // Élise Morel : 35473 66735.
        let trouves =
            ["354", "667", "3547366", "5473", "35473667350"].map(|r| nom(r, "Élise Morel"));

        assert_eq!(
            trouves,
            [Some(true), Some(true), Some(true), Some(false), Some(false)]
        );
    }

    #[test]
    fn un_seul_chiffre_ou_une_lettre_ne_se_cherchent_pas_ainsi() {
        assert!(
            ["6", "06a", "", "+"]
                .iter()
                .all(|r| Chiffres::lire(r).is_none())
        );
    }
}
