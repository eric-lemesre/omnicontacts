// État de chaque compte du téléphone à son dernier import : un compte
// inchangé n'est pas relu, même après un redémarrage de l'application.
// [impl->req~comptes-du-telephone~2]
package fr.lemesre.omnicontacts.stockage

import android.content.SharedPreferences
import androidx.core.content.edit

/** [version] de l'application : une version nouvelle peut lire davantage, et relit donc tout une fois. */
class ComptesLus(private val preferences: SharedPreferences, private val version: Long) {
    fun inchange(source: String, etat: String): Boolean = preferences.getString(source, null) == marque(etat)

    /** À n'appeler qu'une fois l'import enregistré. */
    fun retenir(source: String, etat: String) = preferences.edit { putString(source, marque(etat)) }

    /** Ce compte sera relu. */
    fun oublier(source: String) = preferences.edit { remove(source) }

    /** Tout sera relu : la base a été remplacée. */
    fun oublier() = preferences.edit { clear() }

    private fun marque(etat: String) = "$version|$etat"
}
