// Photos que le téléphone connaît déjà : Android réunit chaque contact publié
// par unicontacts à ceux des autres comptes, et en choisit la photo. Elle se
// lit sur l'appareil : aucune requête ne part vers un serveur.
// [impl->req~portrait-du-telephone~1]
package fr.lemesre.unicontacts.photos

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.RawContacts
import android.util.LruCache
import androidx.core.net.toUri
import fr.lemesre.unicontacts.compte.Compte
import java.io.IOException

/** Plus grande réduction, en puissance de deux, qui laisse à l'image au moins [cote] pixels de côté. */
fun reduction(largeur: Int, hauteur: Int, cote: Int): Int {
    var facteur = 1
    while (minOf(largeur, hauteur) / (facteur * 2) >= cote) facteur *= 2
    return facteur
}

class PhotosTelephone(private val resolveur: ContentResolver) {
    /** Photo d'un contact : la vignette, et l'image entière si elle est distincte. */
    private data class Adresses(val vignette: Uri, val entiere: Uri)

    /** Photos par fiche, à l'état d'une synchronisation donnée. */
    private class Index(val etat: Int, val photos: Map<String, Adresses>)

    @Volatile
    private var index: Index? = null

    private val images = object : LruCache<String, Bitmap>(MEMOIRE) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private fun cle(fiche: String, cote: Int, etat: Int) = "$fiche/$cote/$etat"

    /** Image déjà lue, pour un affichage immédiat ; null sinon. */
    fun enMemoire(fiche: String, cote: Int, etat: Int): Bitmap? = images[cle(fiche, cote, etat)]

    /**
     * Photo de la fiche, d'au moins [cote] pixels si le téléphone en a une
     * aussi grande ; null s'il n'en a pas. [etat] change à chaque
     * synchronisation, après laquelle les photos se relisent. Lecture de
     * fichiers : à appeler hors du fil de l'interface.
     */
    fun lire(fiche: String, cote: Int, etat: Int): Bitmap? {
        enMemoire(fiche, cote, etat)?.let { return it }
        val adresses = indexer(etat)[fiche] ?: return null
        val adresse = if (cote > COTE_VIGNETTE) adresses.entiere else adresses.vignette
        val image = decoder(adresse, cote) ?: return null
        images.put(cle(fiche, cote, etat), image)
        return image
    }

    private fun decoder(adresse: Uri, cote: Int): Bitmap? = try {
        val octets = resolveur.openInputStream(adresse)?.use { it.readBytes() } ?: return null
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(octets, 0, octets.size, options)
        options.inSampleSize = reduction(options.outWidth, options.outHeight, cote)
        options.inJustDecodeBounds = false
        BitmapFactory.decodeByteArray(octets, 0, octets.size, options)
    } catch (_: IOException) {
        // Photo retirée depuis la lecture de l'index : l'initiale demeure.
        null
    } catch (_: SecurityException) {
        null
    }

    @Synchronized
    private fun indexer(etat: Int): Map<String, Adresses> {
        index?.takeIf { it.etat == etat }?.let { return it.photos }
        val photos = try {
            val parContact = parContact()
            if (parContact.isEmpty()) emptyMap() else parFiche(parContact)
        } catch (_: SecurityException) {
            // Accès aux contacts non accordé : rien à retenir, il peut l'être ensuite.
            return emptyMap()
        }
        index = Index(etat, photos)
        return photos
    }

    /** Photos des contacts réunis par Android. */
    private fun parContact(): Map<Long, Adresses> {
        val photos = mutableMapOf<Long, Adresses>()
        resolveur.query(
            Contacts.CONTENT_URI,
            arrayOf(Contacts._ID, Contacts.PHOTO_THUMBNAIL_URI, Contacts.PHOTO_URI),
            "${Contacts.PHOTO_THUMBNAIL_URI} IS NOT NULL",
            null,
            null,
        )?.use { curseur ->
            while (curseur.moveToNext()) {
                val vignette = curseur.getString(1).toUri()
                photos[curseur.getLong(0)] = Adresses(vignette, curseur.getString(2)?.toUri() ?: vignette)
            }
        }
        return photos
    }

    /** Photos des fiches, par le contact auquel Android a joint chacune. */
    private fun parFiche(parContact: Map<Long, Adresses>): Map<String, Adresses> {
        val photos = mutableMapOf<String, Adresses>()
        resolveur.query(
            RawContacts.CONTENT_URI,
            arrayOf(RawContacts.SOURCE_ID, RawContacts.CONTACT_ID),
            "${RawContacts.ACCOUNT_TYPE} = ? AND ${RawContacts.DELETED} = 0",
            arrayOf(Compte.TYPE),
            null,
        )?.use { curseur ->
            while (curseur.moveToNext()) {
                val fiche = curseur.getString(0) ?: continue
                parContact[curseur.getLong(1)]?.let { photos[fiche] = it }
            }
        }
        return photos
    }

    private companion object {
        /** Côté des vignettes d'Android, en pixels. */
        const val COTE_VIGNETTE = 96

        /** Mémoire laissée aux images lues, en octets. */
        const val MEMOIRE = 24 * 1024 * 1024
    }
}
