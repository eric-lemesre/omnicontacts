// Thème clair ou sombre, au choix. Android l'applique à toute l'application,
// fenêtres et fond de démarrage compris, et le retient lui-même.
// [impl->req~theme-au-choix~1]
package fr.lemesre.omnicontacts.ui

import android.app.UiModeManager
import android.content.SharedPreferences
import androidx.core.content.edit

enum class ThemeVoulu(val libelle: String, val mode: Int) {
    /** Pour une seule application, « auto » vaut le réglage du téléphone. */
    TELEPHONE("Comme le téléphone", UiModeManager.MODE_NIGHT_AUTO),
    CLAIR("Clair", UiModeManager.MODE_NIGHT_NO),
    SOMBRE("Sombre", UiModeManager.MODE_NIGHT_YES),
    ;

    /** Garde le choix, pour le montrer dans les réglages. */
    fun enregistrer(preferences: SharedPreferences) = preferences.edit { putString(THEME, name) }

    companion object {
        private const val THEME = "theme"

        /** Thème retenu sous ce nom ; celui du téléphone s'il manque ou n'est pas connu. */
        fun depuis(nom: String?): ThemeVoulu = entries.firstOrNull { it.name == nom } ?: TELEPHONE

        fun lire(preferences: SharedPreferences) = depuis(preferences.getString(THEME, null))
    }
}
