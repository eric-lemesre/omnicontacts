// Réglage des rappels d'anniversaire, gardé avec les autres réglages
// d'affichage : il suit la sauvegarde.
// [impl->req~rappels-d-anniversaire~1]
package fr.lemesre.omnicontacts.rappels

import android.content.SharedPreferences
import androidx.core.content.edit
import fr.lemesre.omnicontacts.coeur.PorteeRappelsFfi
import fr.lemesre.omnicontacts.coeur.RegleRappelsFfi
import java.time.LocalTime

data class ReglageRappels(
    val actif: Boolean = false,
    val portee: PorteeRappelsFfi = PorteeRappelsFfi.PROCHES_ET_FAVORIS,
    val heure: LocalTime = LocalTime.of(9, 0),
    val avance: Int = 0,
    val chaqueJour: Boolean = false,
    val toutesDates: Boolean = false,
) {
    val regle get() = RegleRappelsFfi(portee, toutesDates, avance.toUInt(), chaqueJour)

    /** Réglage en textes : la sauvegarde ne garde que des textes. */
    fun textes(): Map<String, String> = mapOf(
        ACTIF to "$actif",
        PORTEE to portee.name,
        HEURE to "${heure.toSecondOfDay() / 60}",
        AVANCE to "$avance",
        CHAQUE_JOUR to "$chaqueJour",
        TOUTES_DATES to "$toutesDates",
    )

    fun enregistrer(preferences: SharedPreferences) = preferences.edit { textes().forEach { (cle, valeur) -> putString(cle, valeur) } }

    companion object {
        const val AVANCE_MAX = 364
        private const val ACTIF = "rappels.actif"
        private const val PORTEE = "rappels.portee"
        private const val HEURE = "rappels.heure"
        private const val AVANCE = "rappels.avance"
        private const val CHAQUE_JOUR = "rappels.chaqueJour"
        private const val TOUTES_DATES = "rappels.toutesDates"

        /** Réglage lu par [texte] ; une valeur absente ou illisible reprend celle d'origine. */
        fun depuis(texte: (String) -> String?): ReglageRappels {
            val origine = ReglageRappels()
            return ReglageRappels(
                actif = texte(ACTIF).toBoolean(),
                portee = PorteeRappelsFfi.entries.firstOrNull { it.name == texte(PORTEE) } ?: origine.portee,
                heure = texte(HEURE)?.toLongOrNull()?.takeIf { it in 0 until 24 * 60 }?.let { LocalTime.MIDNIGHT.plusMinutes(it) } ?: origine.heure,
                avance = texte(AVANCE)?.toIntOrNull()?.takeIf { it in 0..AVANCE_MAX } ?: origine.avance,
                chaqueJour = texte(CHAQUE_JOUR).toBoolean(),
                toutesDates = texte(TOUTES_DATES).toBoolean(),
            )
        }

        fun lire(preferences: SharedPreferences) = depuis { preferences.getString(it, null) }
    }
}
