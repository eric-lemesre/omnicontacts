// Photos que le téléphone connaît déjà : Android réunit chaque contact publié
// par OmniContacts à ceux des autres comptes, et en choisit la photo. Elle se
// lit sur l'appareil : aucune requête ne part vers un serveur. Une photo
// retenue dans l'application passe avant.
// [impl->req~portrait-du-telephone~1]
package fr.lemesre.omnicontacts.photos

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.RawContacts
import android.util.LruCache
import androidx.core.net.toUri
import fr.lemesre.omnicontacts.coeur.Coeur
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.compte.Compte
import java.io.IOException

/** Plus grande réduction, en puissance de deux, qui laisse à l'image au moins [cote] pixels de côté. */
fun reduction(largeur: Int, hauteur: Int, cote: Int): Int {
    var facteur = 1
    while (minOf(largeur, hauteur) / (facteur * 2) >= cote) facteur *= 2
    return facteur
}

/** Image d'au moins [cote] points de côté si l'original les a ; null si elle est illisible. */
fun decoder(octets: ByteArray, cote: Int): Bitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(octets, 0, octets.size, options)
    options.inSampleSize = echantillon(options.outWidth, options.outHeight, cote)
    options.inJustDecodeBounds = false
    return BitmapFactory.decodeByteArray(octets, 0, octets.size, options)
}

class PhotosTelephone(private val resolveur: ContentResolver, private val ouvrirCoeur: () -> Coeur) {
    /** Photo d'un contact : la vignette, et l'image entière si elle est distincte. */
    private data class Adresses(val vignette: Uri, val entiere: Uri)

    /** Photos par fiche, à l'état d'une synchronisation donnée. */
    private class Index(val etat: Int, val photos: Map<String, Adresses>)

    @Volatile
    private var index: Index? = null

    /** Photos retenues par fiche, à l'état d'une synchronisation donnée. */
    @Volatile
    private var retenues: Pair<Int, Map<String, String>>? = null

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
        val image = retenue(fiche, cote, etat) ?: duTelephone(fiche, cote, etat) ?: return null
        images.put(cle(fiche, cote, etat), image)
        return image
    }

    /** Image que le téléphone montre d'une fiche, telle quelle ; sa vignette si l'entière manque. */
    // [impl->req~export-vcard-complet~1]
    fun octets(fiche: String, etat: Int): ByteArray? = indexer(etat)[fiche]?.let { adresses ->
        listOf(adresses.entiere, adresses.vignette).firstNotNullOfOrNull { adresse ->
            try {
                resolveur.openInputStream(adresse)?.use { it.readBytes() }?.takeIf { it.size > 2 && it[0] == 0xFF.toByte() && it[1] == 0xD8.toByte() }
            } catch (_: IOException) {
                null
            } catch (_: SecurityException) {
                null
            }
        }
    }

    /** Fiches qui ont une photo, retenue ou du téléphone. À appeler hors du fil de l'interface. */
    // [impl->req~photos-manquantes-en-serie~1]
    fun illustrees(etat: Int): Set<String> = ouvrirCoeur().photosRetenues().keys + indexer(etat).keys

    private fun retenue(fiche: String, cote: Int, etat: Int): Bitmap? = try {
        val connues = retenues?.takeIf { it.first == etat }?.second
            ?: ouvrirCoeur().photosRetenues().also { retenues = etat to it }
        connues[fiche]?.let { ouvrirCoeur().imagePhoto(fiche, it) }?.let { decoder(it, cote) }
    } catch (_: ErreurFfi) {
        null
    }

    private fun duTelephone(fiche: String, cote: Int, etat: Int): Bitmap? = try {
        indexer(etat)[fiche]?.let { adresses ->
            val adresse = if (cote > COTE_VIGNETTE) adresses.entiere else adresses.vignette
            resolveur.openInputStream(adresse)?.use { it.readBytes() }?.let { decoder(it, cote) }
        }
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
