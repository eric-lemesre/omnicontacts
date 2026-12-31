// Applications des messageries installées : leur icône, et le paquet qui
// ouvre une conversation. Leurs logos ne sont pas copiés dans OmniContacts :
// l'icône est celle de l'application du téléphone.
// [impl->req~detection-assistee-canaux~2]
package fr.lemesre.omnicontacts.canaux

import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.core.graphics.drawable.toBitmap

object ApplicationsMessageries {
    /** Paquets de chaque messagerie, par préférence ; déclarés aussi dans `queries` du manifeste. */
    private val PAQUETS = mapOf(
        "whatsapp" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "signal" to listOf("org.thoughtcrime.securesms"),
        "telegram" to listOf("org.telegram.messenger", "org.telegram.messenger.web"),
        "matrix" to listOf("io.element.android.x", "im.vector.app"),
    )

    /** Paquet installé de la messagerie, ou null. */
    fun paquet(paquets: PackageManager, code: String): String? = (PAQUETS[code] ?: Plateformes.de(code)?.paquets.orEmpty()).firstOrNull {
        try {
            paquets.getApplicationInfo(it, 0).enabled
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    /** Icône de l'application installée de la messagerie, au côté donné en pixels, ou null. */
    fun icone(paquets: PackageManager, code: String, cote: Int): Bitmap? =
        paquet(paquets, code)?.let { paquets.getApplicationIcon(it).toBitmap(cote, cote) }
}
