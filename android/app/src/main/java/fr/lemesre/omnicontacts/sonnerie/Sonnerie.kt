// Sonnerie propre à un contact. Android la garde avec le contact, et le
// téléphone la joue de lui-même à l'appel : l'application la règle là, sans
// en tenir une copie.
// [impl->req~sonnerie-d-un-contact~1]
package fr.lemesre.omnicontacts.sonnerie

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.RawContacts
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.compte.Compte
import fr.lemesre.omnicontacts.ui.horsInterface
import kotlinx.coroutines.launch

/** Ce qu'Android enregistre pour un choix : rien pour la sonnerie du téléphone, un texte vide pour le silence. */
fun aEnregistrer(choisie: String?, duTelephone: String): String? = when (choisie) {
    null -> ""
    duTelephone -> null
    else -> choisie
}

/** Sonnerie à montrer choisie, d'après ce qu'Android a enregistré ; null pour le silence. */
fun aMontrer(enregistree: String?, duTelephone: String): String? = when (enregistree) {
    null -> duTelephone
    "" -> null
    else -> enregistree
}

private val DU_TELEPHONE: Uri get() = Settings.System.DEFAULT_RINGTONE_URI

/** Contact d'Android auquel la fiche est jointe ; null si elle n'y est pas encore. */
internal fun contact(resolveur: ContentResolver, fiche: String): Uri? = resolveur.query(
    RawContacts.CONTENT_URI,
    arrayOf(RawContacts.CONTACT_ID),
    "${RawContacts.ACCOUNT_TYPE} = ? AND ${RawContacts.SOURCE_ID} = ? AND ${RawContacts.DELETED} = 0",
    arrayOf(Compte.TYPE, fiche),
    null,
)?.use { if (it.moveToFirst() && !it.isNull(0)) ContentUris.withAppendedId(Contacts.CONTENT_URI, it.getLong(0)) else null }

/** Intention du choix de sonnerie d'Android ; null si la fiche n'est pas dans les contacts du téléphone. */
private fun choix(resolveur: ContentResolver, fiche: String): Intent? {
    val contact = contact(resolveur, fiche) ?: return null
    val enregistree = resolveur.query(contact, arrayOf(Contacts.CUSTOM_RINGTONE), null, null, null)
        ?.use { if (it.moveToFirst()) it.getString(0) else null }
    return Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
        .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Sonnerie du contact")
        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
        .putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, DU_TELEPHONE)
        .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, aMontrer(enregistree, "$DU_TELEPHONE")?.toUri())
}

/** Enregistre le choix ; faux si la fiche n'est plus dans les contacts du téléphone. */
private fun enregistrer(resolveur: ContentResolver, fiche: String, choisie: Uri?): Boolean {
    val contact = contact(resolveur, fiche) ?: return false
    val valeurs = ContentValues().apply { put(Contacts.CUSTOM_RINGTONE, aEnregistrer(choisie?.toString(), "$DU_TELEPHONE")) }
    return resolveur.update(contact, valeurs, null, null) > 0
}

private fun nom(contexte: Context, choisie: Uri?): String = when (choisie) {
    null -> "aucune sonnerie"
    DU_TELEPHONE -> "celle du téléphone"
    else -> RingtoneManager.getRingtone(contexte, choisie)?.getTitle(contexte) ?: "choisie"
}

/** Ce qui ouvre le choix de la sonnerie de la fiche. */
@Composable
fun choixSonnerie(app: OmniContactsApp, fiche: String): () -> Unit {
    fun dire(texte: String) = Toast.makeText(app, texte, Toast.LENGTH_LONG).show()
    val lanceur = rememberLauncherForActivityResult(StartActivityForResult()) { retour ->
        val donnees = retour.data
        if (retour.resultCode != Activity.RESULT_OK || donnees == null) return@rememberLauncherForActivityResult
        // Absent, il ne vaut pas silence.
        if (!donnees.hasExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)) return@rememberLauncherForActivityResult
        val choisie = IntentCompat.getParcelableExtra(donnees, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        app.portee.launch {
            dire(
                try {
                    horsInterface {
                        if (enregistrer(app.contentResolver, fiche, choisie)) "Sonnerie : ${nom(app, choisie)}" else ABSENTE
                    }
                } catch (_: SecurityException) {
                    ACCES
                },
            )
        }
    }
    // Annulée avec l'écran : un lanceur disparu ne peut plus rien ouvrir.
    val ouverture = rememberCoroutineScope()
    return {
        ouverture.launch {
            try {
                val intention = horsInterface { choix(app.contentResolver, fiche) }
                if (intention == null) dire(ABSENTE) else lanceur.launch(intention)
            } catch (_: ActivityNotFoundException) {
                dire("Ce téléphone ne propose pas de choix de sonnerie")
            } catch (_: SecurityException) {
                dire(ACCES)
            }
        }
    }
}

internal const val ABSENTE = "Ce contact n'est pas encore dans ceux du téléphone ; réessayez après une synchronisation"
internal const val ACCES = "L'accès aux contacts du téléphone est nécessaire"
