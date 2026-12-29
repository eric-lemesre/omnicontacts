// Adresse postale sur une carte, ou au bout d'un itinéraire, dans
// l'application de cartes du téléphone. OmniContacts n'envoie rien lui-même.
// [impl->req~adresse-sur-une-carte~1]
package fr.lemesre.omnicontacts.canaux

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import fr.lemesre.omnicontacts.synchro.LignesContacts

object Lieux {
    private const val RUE = 2
    private const val VILLE = 3
    private const val REGION = 4
    private const val CODE_POSTAL = 5
    private const val PAYS = 6

    /**
     * Texte à chercher pour une adresse vCard : rue, code postal et ville,
     * région, pays. La boîte postale et le complément (bâtiment, étage)
     * égarent la recherche ; ils ne servent que s'il n'y a rien d'autre.
     */
    fun recherche(adresse: String): String {
        val parties = LignesContacts.composantes(adresse).map { it.replace('\n', ' ').trim() }
        fun partie(rang: Int) = parties.getOrElse(rang) { "" }
        val commune = listOf(partie(CODE_POSTAL), partie(VILLE)).filter { it.isNotEmpty() }.joinToString(" ")
        val utiles = listOf(partie(RUE), commune, partie(REGION), partie(PAYS)).filter { it.isNotEmpty() }
        return utiles.ifEmpty { parties.filter { it.isNotEmpty() } }.joinToString(", ")
    }

    fun carte(adresse: String): String = "geo:0,0?q=" + ActionsCanaux.encoder(recherche(adresse))

    /** Adresse d'un guidage : celle de Google Maps, que comprennent aussi Waze, Magic Earth, OsmAnd ou Mappy. */
    fun itineraire(adresse: String): String = "google.navigation:q=" + ActionsCanaux.encoder(recherche(adresse))

    /** Ouvre la première de ces adresses qu'une application accepte ; rend le motif d'un échec, ou null. */
    fun ouvrir(contexte: Context, vararg uris: String): String? {
        for (uri in uris) {
            try {
                contexte.startActivity(Intent(Intent.ACTION_VIEW, uri.toUri()))
                return null
            } catch (_: ActivityNotFoundException) {
                // Aucune application pour cette forme : la suivante.
            }
        }
        return "Aucune application de cartes"
    }
}
