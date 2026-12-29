// Message ou courriel à plusieurs personnes, par l'application du téléphone.
// [impl->req~ecrire-a-plusieurs~1]
package fr.lemesre.omnicontacts.canaux

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import fr.lemesre.omnicontacts.coeur.CanalFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import java.io.Serializable

/** Adresses retenues, sans doublon, et personnes qui n'en ont pas. */
data class Destinataires(val adresses: List<String>, val sans: List<String>) : Serializable {
    companion object {
        /** Un canal par fiche, choisi par [canal] ; deux personnes au même numéro ne comptent qu'une fois. */
        fun de(fiches: List<FicheFfi>, canal: (FicheFfi) -> CanalFfi?): Destinataires {
            val trouves = fiches.map { it.nom to canal(it) }
            return Destinataires(
                trouves.mapNotNull { it.second }.distinctBy { it.cle }.map { it.identifiant },
                trouves.filter { it.second == null }.map { it.first },
            )
        }

        /** Adresse d'un SMS à plusieurs numéros. */
        fun uriSms(numeros: List<String>): String = "smsto:" + numeros.joinToString(";") { ActionsCanaux.numero(it) }

        /** Ouvre un SMS ; rend le motif d'un échec, ou null. */
        fun ecrireSms(contexte: Context, numeros: List<String>): String? =
            ouvrir(contexte, Intent(Intent.ACTION_SENDTO, uriSms(numeros).toUri()), "Aucune application de SMS")

        /** Ouvre un courriel, tous en copie cachée ; rend le motif d'un échec, ou null. */
        fun ecrireCourriel(contexte: Context, adresses: List<String>): String? = ouvrir(
            contexte,
            Intent(Intent.ACTION_SENDTO, "mailto:".toUri()).putExtra(Intent.EXTRA_BCC, adresses.toTypedArray()),
            "Aucune application de courriel",
        )

        private fun ouvrir(contexte: Context, intention: Intent, echec: String): String? = try {
            contexte.startActivity(intention)
            null
        } catch (_: ActivityNotFoundException) {
            echec
        }
    }
}
