//! Code QR d'une carte : l'application le montre, un autre téléphone le lit.
// [impl->req~code-qr-d-un-contact~1]

use qrcodegen::{QrCode, QrCodeEcc};

use crate::ErreurFfi;

/// Code QR, case par case.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct CodeQrFfi {
    /// Cases par côté, sans la marge claire.
    pub cote: u32,
    /// Cases noires, ligne par ligne.
    pub cases: Vec<bool>,
}

/// Code QR d'un texte, au niveau de correction le plus élevé qui ne
/// l'agrandit pas.
///
/// # Errors
///
/// [`ErreurFfi::Refuse`] si le texte dépasse ce qu'un code peut porter, un
/// peu moins de trois kilo-octets.
#[uniffi::export]
pub fn code_qr(texte: &str) -> Result<CodeQrFfi, ErreurFfi> {
    let code =
        QrCode::encode_binary(texte.as_bytes(), QrCodeEcc::Low).map_err(ErreurFfi::refuse)?;
    let cote = code.size();
    let cases = (0..cote)
        .flat_map(|y| (0..cote).map(move |x| (x, y)))
        .map(|(x, y)| code.get_module(x, y))
        .collect();
    Ok(CodeQrFfi {
        cote: cote.unsigned_abs(),
        cases,
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    /// Code de « Zoé », relu une fois par un décodeur indépendant.
    const REFERENCE: &str = "#######....#..#######\n\
        #.....#....##.#.....#\n\
        #.###.#.##.#..#.###.#\n\
        #.###.#.#..##.#.###.#\n\
        #.###.#...#...#.###.#\n\
        #.....#..##...#.....#\n\
        #######.#.#.#.#######\n\
        .....................\n\
        ...##.##...#.....##..\n\
        #.#.##.#..###.#.##...\n\
        ..#...##.####.#.#..##\n\
        .#####.#..#..##.....#\n\
        #...#.####..#....###.\n\
        ........###..###..#.#\n\
        #######.####.#.###...\n\
        #.....#..#..#.###...#\n\
        #.###.#.##.##.##.#.##\n\
        #.###.#.#..####.##...\n\
        #.###.#.....##....###\n\
        #.....#...##....#.###\n\
        #######..###......#..";

    // [utest->req~code-qr-d-un-contact~1]
    #[test]
    fn les_cases_se_lisent_ligne_par_ligne() -> Result<(), ErreurFfi> {
        let code = code_qr("Zoé")?;

        let dessin: Vec<String> = code
            .cases
            .chunks(code.cote as usize)
            .map(|ligne| ligne.iter().map(|n| if *n { '#' } else { '.' }).collect())
            .collect();
        assert_eq!(dessin.join("\n"), REFERENCE);
        Ok(())
    }

    // [utest->req~code-qr-d-un-contact~1]
    #[test]
    fn un_texte_trop_long_est_refuse() {
        assert!(matches!(
            code_qr(&"x".repeat(3000)),
            Err(ErreurFfi::Refuse(_))
        ));
    }
}
