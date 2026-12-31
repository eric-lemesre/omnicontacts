// Passage d'un raccourci ou d'une notification vers le composeur ou les
// messages : l'échange se note comme depuis la fiche.
// [impl->req~qui-recontacter~1]
package fr.lemesre.omnicontacts.partage

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.core.net.toUri
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.ui.noterEchange

/** Sans affichage : ouvre l'application demandée et s'efface. */
class Relais : Activity() {
    override fun onCreate(etat: Bundle?) {
        super.onCreate(etat)
        val adresse = intent.data
        val fiche = intent.getStringExtra(Raccourci.FICHE)
        if (adresse != null && fiche != null) {
            try {
                startActivity(Intent(if (adresse.scheme == "tel") Intent.ACTION_DIAL else Intent.ACTION_SENDTO, adresse))
                noterEchange(application as OmniContactsApp, fiche)
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, "Aucune application pour ce numéro", Toast.LENGTH_LONG).show()
            }
        }
        finish()
    }

    companion object {
        /** [uri] : adresse `tel:` ou `smsto:`. */
        fun vers(contexte: Context, fiche: String, uri: String): Intent = Intent(contexte, Relais::class.java)
            .setAction(Intent.ACTION_VIEW)
            .setData(uri.toUri())
            .putExtra(Raccourci.FICHE, fiche)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
