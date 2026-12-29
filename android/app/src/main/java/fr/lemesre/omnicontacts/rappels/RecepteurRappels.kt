// Réveil du rappel : l'alarme du jour, mais aussi un redémarrage, une mise à
// jour ou un changement d'heure, qui effacent ou décalent les alarmes.
// [impl->req~rappels-d-anniversaire~1]
package fr.lemesre.omnicontacts.rappels

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.widget.Widgets
import kotlin.concurrent.thread

class RecepteurRappels : BroadcastReceiver() {
    override fun onReceive(contexte: Context, intention: Intent) {
        if (intention.action !in REVEILS) return
        val app = contexte.applicationContext as OmniContactsApp
        val attente = goAsync()
        thread(name = "rappels") {
            try {
                Rappels.reveiller(app)
                // Une horloge ou un fuseau changés déplacent « aujourd'hui ».
                Widgets.actualiser(app)
            } finally {
                attente.finish()
            }
        }
    }

    companion object {
        /** Action de l'alarme quotidienne. */
        const val RAPPEL = "fr.lemesre.omnicontacts.RAPPEL"

        private val REVEILS = setOf(
            RAPPEL,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}
