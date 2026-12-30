// Photothèque Immich de l'utilisateur : son adresse, sa clé chiffrée par le
// coffre (ADR-0010), et le rapprochement des personnes nommées et des contacts.
// [impl->req~visages-d-immich~1]
package fr.lemesre.omnicontacts.photos

import android.content.SharedPreferences
import androidx.core.content.edit
import fr.lemesre.omnicontacts.coeur.PersonneFfi
import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi
import fr.lemesre.omnicontacts.sources.Chiffre
import fr.lemesre.omnicontacts.sources.Coffre
import fr.lemesre.omnicontacts.ui.mots

/** Personnes d'Immich : celles qu'un seul contact désigne, et les autres, à choisir à la main. */
data class Rapprochement(val surs: Map<PersonneFfi, ResumeFicheFfi>, val autres: List<PersonneFfi>)

/**
 * Rapproche par le nom, sans la casse, les accents ni l'ordre des mots. Un
 * prénom seul ne suffit pas, ni un nom que portent deux contacts ou deux
 * personnes : une photo sur la mauvaise fiche est pire que pas de photo.
 */
fun rapprocher(personnes: List<PersonneFfi>, fiches: List<ResumeFicheFfi>): Rapprochement {
    val parNom = fiches.groupBy { mots(it.nom) }
    val homonymes = personnes.groupingBy { mots(it.nom) }.eachCount()
    val surs = personnes.mapNotNull { personne ->
        val nom = mots(personne.nom)
        val fiche = parNom[nom]?.singleOrNull()?.takeIf { nom.size > 1 && homonymes[nom] == 1 }
        fiche?.let { personne to it }
    }.toMap()
    return Rapprochement(surs, personnes.filter { it !in surs })
}

class ReglageImmich(private val preferences: SharedPreferences) {
    val adresse: String? get() = preferences.getString(ADRESSE, null)

    /** Clé en clair, pour le seul temps d'une demande ; null si aucune. */
    fun cle(): String? {
        val iv = preferences.getString(IV, null) ?: return null
        val donnees = preferences.getString(CLE, null) ?: return null
        return Coffre.dechiffrer(Chiffre(iv, donnees))
    }

    fun enregistrer(adresse: String, cle: String) {
        val chiffre = Coffre.chiffrer(cle)
        preferences.edit {
            putString(ADRESSE, adresse)
            putString(IV, chiffre.iv)
            putString(CLE, chiffre.donnees)
        }
    }

    fun oublier() = preferences.edit { clear() }

    private companion object {
        const val ADRESSE = "adresse"
        const val IV = "iv"
        const val CLE = "cle"
    }
}
