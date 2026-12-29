//! Signes d'une date de naissance : signe astrologique d'après le jour et le
//! mois, signe chinois d'après la date complète.
// [impl->req~signes-de-naissance~1]

use crate::dates::Date;

/// Premier jour de chaque signe astrologique, de janvier à décembre. Selon
/// l'année, le passage réel varie d'un jour ; ce sont les bornes d'usage.
const DEBUTS: [(u8, &str); 12] = [
    (21, "Verseau"),
    (19, "Poissons"),
    (21, "Bélier"),
    (21, "Taureau"),
    (21, "Gémeaux"),
    (22, "Cancer"),
    (23, "Lion"),
    (23, "Vierge"),
    (23, "Balance"),
    (23, "Scorpion"),
    (23, "Sagittaire"),
    (22, "Capricorne"),
];

/// Animaux dans l'ordre du cycle, qui recommence en 1900 avec le Rat.
const ANIMAUX: [&str; 12] = [
    "Rat", "Bœuf", "Tigre", "Lapin", "Dragon", "Serpent", "Cheval", "Chèvre", "Singe", "Coq",
    "Chien", "Cochon",
];

/// Première année de [`NOUVEL_AN`].
const DEBUT_TABLE: i32 = 1900;

/// Rang dans l'année, à partir de 1, du nouvel an chinois de 1900 à 2100,
/// calculé une fois avec le calendrier chinois d'ICU 78.
#[rustfmt::skip]
const NOUVEL_AN: [u8; 201] = [
    31, 50, 39, 29, 47, 35, 25, 44, 33, 22,
    41, 30, 49, 37, 26, 45, 34, 23, 42, 32,
    51, 39, 28, 47, 36, 24, 44, 33, 23, 41,
    30, 48, 37, 26, 45, 35, 24, 42, 31, 50,
    39, 27, 46, 36, 25, 44, 33, 22, 41, 29,
    48, 37, 27, 45, 35, 24, 43, 31, 49, 39,
    28, 46, 36, 25, 44, 33, 21, 40, 30, 48,
    37, 27, 46, 34, 23, 42, 31, 49, 38, 28,
    47, 36, 25, 44, 33, 51, 40, 29, 48, 37,
    27, 46, 35, 23, 41, 31, 50, 38, 28, 47,
    36, 24, 43, 32, 22, 40, 29, 49, 38, 26,
    45, 34, 23, 41, 31, 50, 39, 28, 47, 36,
    25, 43, 32, 22, 41, 29, 48, 38, 26, 44,
    33, 23, 42, 31, 50, 39, 28, 46, 35, 24,
    43, 32, 22, 41, 30, 48, 37, 26, 45, 33,
    23, 42, 32, 50, 39, 28, 46, 35, 24, 43,
    33, 21, 40, 29, 48, 36, 26, 45, 34, 23,
    42, 31, 50, 38, 27, 46, 36, 24, 43, 33,
    22, 40, 29, 48, 37, 26, 45, 34, 24, 41,
    30, 49, 38, 27, 46, 36, 25, 43, 32, 21,
    40,
];

/// Signe astrologique d'une date, dont l'année est indifférente.
#[must_use]
pub fn astrologique(date: Date) -> Option<&'static str> {
    let mois = usize::from(date.mois).checked_sub(1)?;
    let (debut, signe) = DEBUTS.get(mois)?;
    if date.jour >= *debut {
        return Some(signe);
    }
    DEBUTS.get((mois + 11) % 12).map(|(_, signe)| *signe)
}

/// Signe chinois d'une date ; aucun sans année ou hors de 1900 à 2100. Avant
/// le nouvel an chinois, le signe est celui de l'année précédente.
#[must_use]
pub fn chinois(date: Date) -> Option<&'static str> {
    let rang = usize::try_from(date.annee? - DEBUT_TABLE).ok()?;
    let nouvel_an = *NOUVEL_AN.get(rang)?;
    let avant = match date.mois {
        1 => date.jour < nouvel_an,
        2 => date.jour + 31 < nouvel_an,
        _ => false,
    };
    ANIMAUX
        .get((rang + if avant { 11 } else { 0 }) % 12)
        .copied()
}

#[cfg(test)]
mod tests {
    // [utest->req~signes-de-naissance~1]
    use super::*;

    fn signes(texte: &str) -> (Option<&'static str>, Option<&'static str>) {
        Date::lire(texte).map_or((None, None), |date| (astrologique(date), chinois(date)))
    }

    #[test]
    fn le_signe_astrologique_change_au_jour_d_usage() {
        let lus = [
            "--01-20", "--01-21", "--03-20", "--03-21", "--12-21", "--12-31",
        ]
        .map(|t| signes(t).0);

        assert_eq!(
            lus,
            [
                "Capricorne",
                "Verseau",
                "Poissons",
                "Bélier",
                "Sagittaire",
                "Capricorne"
            ]
            .map(Some)
        );
    }

    #[test]
    fn le_signe_chinois_change_au_nouvel_an_chinois() {
        let lus = [
            "1970-02-05",
            "1970-02-06",
            "1985-02-19",
            "1985-02-20",
            "2024-02-09",
            "2024-02-10",
        ]
        .map(|t| signes(t).1);

        assert_eq!(
            lus,
            ["Coq", "Chien", "Rat", "Bœuf", "Lapin", "Dragon"].map(Some)
        );
    }

    #[test]
    fn le_signe_chinois_demande_une_annee_connue_de_la_table() {
        let lus = [
            "--04-01",
            "1899-12-31",
            "1900-01-30",
            "2100-12-31",
            "2101-01-01",
        ]
        .map(|t| signes(t).1);

        assert_eq!(lus, [None, None, Some("Cochon"), Some("Singe"), None]);
    }
}
