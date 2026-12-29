// Travail quotidien, gardé d'un redémarrage à l'autre : il écrit une
// sauvegarde quand l'échéance réglée est passée.
// [impl->req~sauvegarde-automatique~1]
package fr.lemesre.omnicontacts.sauvegarde

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import fr.lemesre.omnicontacts.OmniContactsApp
import kotlin.concurrent.thread

class TravailSauvegarde : JobService() {
    override fun onStartJob(parametres: JobParameters): Boolean {
        thread(name = "sauvegarde") {
            (application as OmniContactsApp).sauvegardes.executerSiDue(System.currentTimeMillis())
            jobFinished(parametres, false)
        }
        return true
    }

    /** Interrompu par le système : l'écriture en cours s'achève ou échoue, et le jour suivant réessaie. */
    override fun onStopJob(parametres: JobParameters): Boolean = false

    companion object {
        private const val NUMERO = 1
        private const val PERIODE = 24 * 60 * 60 * 1000L

        private fun planificateur(contexte: Context) = contexte.getSystemService(JobScheduler::class.java)

        /** Planifie le travail, s'il ne l'est pas déjà. */
        fun planifier(contexte: Context) {
            val planificateur = planificateur(contexte)
            if (planificateur.getPendingJob(NUMERO) != null) return
            planificateur.schedule(
                JobInfo.Builder(NUMERO, ComponentName(contexte, TravailSauvegarde::class.java))
                    .setPeriodic(PERIODE).setPersisted(true).setRequiresBatteryNotLow(true).build(),
            )
        }

        fun annuler(contexte: Context) = planificateur(contexte).cancel(NUMERO)
    }
}
