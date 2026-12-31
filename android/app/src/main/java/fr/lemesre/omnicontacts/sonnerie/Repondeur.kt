// Appels d'un contact envoyés au répondeur. Comme la sonnerie, Android garde ce
// choix avec le contact et l'applique de lui-même.
// [impl->req~appels-au-repondeur~1]
package fr.lemesre.omnicontacts.sonnerie

import android.content.ContentResolver
import android.content.ContentValues
import android.provider.ContactsContract.Contacts
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.ui.horsInterface
import kotlinx.coroutines.launch

/** Où vont les appels d'une fiche, et ce qui en change. */
class ReglageRepondeur(val actif: Boolean, val basculer: () -> Unit) {
    val action: String get() = if (actif) "Laisser sonner ses appels" else "Envoyer ses appels au répondeur"
}

private fun lire(resolveur: ContentResolver, fiche: String): Boolean = contact(resolveur, fiche)?.let { contact ->
    resolveur.query(contact, arrayOf(Contacts.SEND_TO_VOICEMAIL), null, null, null)?.use { it.moveToFirst() && it.getInt(0) == 1 }
} ?: false

/** Faux si la fiche n'est pas dans les contacts du téléphone. */
private fun regler(resolveur: ContentResolver, fiche: String, actif: Boolean): Boolean {
    val contact = contact(resolveur, fiche) ?: return false
    return resolveur.update(contact, ContentValues().apply { put(Contacts.SEND_TO_VOICEMAIL, if (actif) 1 else 0) }, null, null) > 0
}

/** Réglage du répondeur pour la fiche, relu à chaque retour sur l'écran. */
@Composable
fun reglageRepondeur(app: OmniContactsApp, fiche: String): ReglageRepondeur {
    var actif by remember(fiche) { mutableStateOf(false) }
    LifecycleResumeEffect(fiche, app.synchronisations) {
        val lecture = app.portee.launch {
            actif = try {
                horsInterface { lire(app.contentResolver, fiche) }
            } catch (_: SecurityException) {
                false
            }
        }
        onPauseOrDispose { lecture.cancel() }
    }
    return ReglageRepondeur(actif) {
        val voulu = !actif
        app.portee.launch {
            val dit = try {
                if (horsInterface { regler(app.contentResolver, fiche, voulu) }) {
                    actif = voulu
                    if (voulu) "Ses appels iront au répondeur, sans sonner" else "Ses appels sonneront"
                } else {
                    ABSENTE
                }
            } catch (_: SecurityException) {
                ACCES
            }
            Toast.makeText(app, dit, Toast.LENGTH_LONG).show()
        }
    }
}
