// Série des photos manquantes : quel contact attend l'image qui va être
// partagée, et ceux que l'utilisateur a passés. Sans Android, réglages à part.
// [impl->req~photos-manquantes-en-serie~1]
package fr.lemesre.omnicontacts.photos

import android.content.SharedPreferences
import androidx.core.content.edit
import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi

/** Contact dont on est allé chercher la photo chez [service], depuis [depuis] (millisecondes). */
data class Attente(val fiche: String, val service: String, val depuis: Long) {
    val texte: String get() = "$fiche $depuis $service"

    /** Une image qui arrive bien plus tard est sans doute pour quelqu'un d'autre. */
    fun tient(maintenant: Long): Boolean = maintenant - depuis in 0..DUREE

    companion object {
        private const val DUREE = 30 * 60 * 1000L

        fun lire(texte: String?): Attente? {
            val (fiche, depuis, service) = texte?.split(' ', limit = 3)?.takeIf { it.size == 3 } ?: return null
            return depuis.toLongOrNull()?.let { Attente(fiche, service, it) }
        }
    }
}

/**
 * Contacts à parcourir : sans photo, pas encore passés, et nommés (une adresse
 * ou un numéro ne se cherche pas). Les ensembles [premiers] passent devant, dans leur ordre.
 */
fun manquantes(fiches: List<ResumeFicheFfi>, illustrees: Set<String>, passees: Set<String>, premiers: List<Set<String>>): List<ResumeFicheFfi> =
    fiches.filter { it.id !in illustrees && it.id !in passees && '@' !in it.nom && it.nom.any(Char::isLetter) }
        .sortedWith(compareBy { fiche -> premiers.indexOfFirst { fiche.id in it }.let { if (it < 0) premiers.size else it } })

class Serie(private val preferences: SharedPreferences) {
    var attente: Attente?
        get() = Attente.lire(preferences.getString(ATTENTE, null))
        set(voulue) = preferences.edit { putString(ATTENTE, voulue?.texte) }

    var passees: Set<String>
        get() = preferences.getString(PASSEES, null)?.split(' ')?.filter { it.isNotEmpty() }?.toSet().orEmpty()
        set(voulues) = preferences.edit { putString(PASSEES, voulues.joinToString(" ")) }

    private companion object {
        const val ATTENTE = "photos.serie.attente"
        const val PASSEES = "photos.serie.passees"
    }
}
