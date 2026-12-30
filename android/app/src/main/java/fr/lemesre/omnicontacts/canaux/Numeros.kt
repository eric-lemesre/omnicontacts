// Numéros de téléphone à l'écran : tous sous la même forme, celle que
// l'utilisateur a choisie, groupés comme on les lit dans leur pays, sans
// toucher à la valeur enregistrée.
// [impl->req~numeros-lisibles~1]
// [impl->req~format-des-numeros~2]
package fr.lemesre.omnicontacts.canaux

import android.content.SharedPreferences
import android.telephony.PhoneNumberUtils
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** Forme des numéros du pays de l'utilisateur, ou [SAISIE] ; ceux de l'étranger gardent leur indicatif. */
enum class FormeNumero { INTERNATIONALE, NATIONALE, SAISIE }

/** [espaces] : chiffres groupés, quelle que soit la forme ; sinon tous collés. */
data class ReglageNumeros(
    val forme: FormeNumero = FormeNumero.INTERNATIONALE,
    val drapeau: Boolean = true,
    val espaces: Boolean = true,
) {
    fun enregistrer(preferences: SharedPreferences) = preferences.edit {
        putString(FORME, forme.name)
        putString(DRAPEAU, "$drapeau")
        putString(ESPACES, "$espaces")
    }

    companion object {
        private const val FORME = "numeros.forme"
        private const val DRAPEAU = "numeros.drapeau"
        private const val ESPACES = "numeros.espaces"

        /** Réglage lu par [texte] ; une valeur absente ou inconnue reprend celle d'origine. */
        fun lire(texte: (String) -> String?): ReglageNumeros = ReglageNumeros(
            FormeNumero.entries.firstOrNull { it.name == texte(FORME) } ?: FormeNumero.INTERNATIONALE,
            texte(DRAPEAU)?.toBooleanStrictOrNull() ?: true,
            texte(ESPACES)?.toBooleanStrictOrNull() ?: true,
        )
    }
}

object Numeros {
    /** Pays des numéros sans indicatif, comme `INDICATIF_PAR_DEFAUT` du cœur. */
    private const val PAYS_PAR_DEFAUT = "FR"
    private const val INDICATIF_PAR_DEFAUT = "+33"

    /** Réglage en vigueur ; les écrans qui montrent un numéro le suivent. */
    var reglage by mutableStateOf(ReglageNumeros())

    /** Vrai pour un numéro, faux pour une adresse ou un pseudonyme. */
    fun estNumero(texte: String): Boolean = texte.none { it.isLetter() || it == '@' } && texte.any { it.isDigit() }

    /** Numéro complet, `+33612345678`, ou null si le plan de son pays ne le connaît pas. */
    private fun complet(texte: String): String? =
        if (estNumero(texte)) PhoneNumberUtils.formatNumberToE164(texte, PAYS_PAR_DEFAUT) else null

    /** Un numéro complet sous la forme voulue, avant d'être groupé. */
    fun sousForme(complet: String, forme: FormeNumero): String =
        if (forme == FormeNumero.NATIONALE && complet.startsWith(INDICATIF_PAR_DEFAUT)) {
            "0" + complet.removePrefix(INDICATIF_PAR_DEFAUT)
        } else {
            complet
        }

    /** Numéro sans ce qui sépare ses chiffres : espaces, points et tirets. */
    fun colle(texte: String): String = texte.filterNot { it.isWhitespace() || it == '\u00A0' || it == '.' || it == '-' }

    /**
     * Texte à afficher : `0612345678` devient `+33 6 12 34 56 78`,
     * `06 12 34 56 78`, ou garde son écriture, avec ou sans espaces selon le
     * réglage. Un numéro inconnu du plan de son
     * pays, une adresse ou un pseudonyme restent tels quels. Les espaces sont
     * insécables : un numéro ne se coupe pas en bout de ligne.
     */
    fun lisible(texte: String): String {
        if (!estNumero(texte)) return texte
        val voulu = if (reglage.forme == FormeNumero.SAISIE) texte else complet(texte)?.let { sousForme(it, reglage.forme) } ?: texte
        if (!reglage.espaces) return colle(voulu)
        val groupe = PhoneNumberUtils.formatNumber(voulu, PAYS_PAR_DEFAUT) ?: return texte
        return groupe.replace(' ', '\u00A0')
    }

    /** [lisible], précédé du drapeau de son pays s'il se lit avec son indicatif. */
    fun avecDrapeau(texte: String): String {
        val lu = lisible(texte)
        if (!reglage.drapeau || !lu.startsWith('+')) return lu
        return complet(texte)?.let { drapeau(it) }?.let { "$it\u00A0$lu" } ?: lu
    }
}
