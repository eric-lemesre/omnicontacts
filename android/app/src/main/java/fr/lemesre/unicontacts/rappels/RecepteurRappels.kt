// Réveil du rappel : l'alarme du jour, mais aussi un redémarrage, une mise à
// jour ou un changement d'heure, qui effacent ou décalent les alarmes.
// [impl->req~rappels-d-anniversaire~1]
package fr.lemesre.unicontacts.rappels

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import fr.lemesre.unicontacts.UnicontactsApp
import fr.lemesre.unicontacts.coeur.ErreurFfi
import kotlin.concurrent.thread

class RecepteurRappels : BroadcastReceiver() {
    override fun onReceive(contexte: Context, intention: Intent) {
        if (intention.action !in REVEILS) return
        val app = contexte.applicationContext as UnicontactsApp
        val attente = goAsync()
        thread(name = "rappels") {
            try {
                Rappels.executer(app)
            } catch (erreur: ErreurFfi) {
                Log.w("unicontacts", "rappel non fait : ${erreur.javaClass.simpleName}")
            } finally {
                attente.finish()
            }
        }
    }

    companion object {
        /** Action de l'alarme quotidienne. */
        const val RAPPEL = "fr.lemesre.unicontacts.RAPPEL"

        private val REVEILS = setOf(
            RAPPEL,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}
