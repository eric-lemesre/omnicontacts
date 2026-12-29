// Numéros de téléphone à l'écran : groupés comme on les lit dans leur pays,
// sans toucher à la valeur enregistrée.
// [impl->req~numeros-lisibles~1]
package fr.lemesre.omnicontacts.canaux

import android.telephony.PhoneNumberUtils

object Numeros {
    /** Pays des numéros sans indicatif, comme `INDICATIF_PAR_DEFAUT` du cœur. */
    private const val PAYS_PAR_DEFAUT = "FR"

    /** Vrai pour un numéro, faux pour une adresse ou un pseudonyme. */
    fun estNumero(texte: String): Boolean = texte.none { it.isLetter() || it == '@' } && texte.any { it.isDigit() }

    /**
     * Texte à afficher : `+33612345678` devient `+33 6 12 34 56 78`. Un
     * numéro inconnu du plan de son pays, une adresse ou un pseudonyme
     * restent tels quels. Les espaces sont insécables : un numéro ne se
     * coupe pas en bout de ligne.
     */
    fun lisible(texte: String): String {
        if (!estNumero(texte)) return texte
        val groupe = PhoneNumberUtils.formatNumber(texte, PAYS_PAR_DEFAUT) ?: return texte
        return groupe.replace(' ', '\u00A0')
    }
}
