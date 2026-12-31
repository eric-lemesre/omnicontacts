// Écriture du référentiel dans les contacts Android : un contact brut par
// fiche, sous le seul compte d'OmniContacts, en lecture seule pour le reste
// du téléphone. Un contact inchangé n'est pas réécrit (empreinte en SYNC1) ;
// un contact dont la fiche a disparu est retiré.
// [impl->req~ecriture-sous-compte-unique~1]
// [impl->req~photo-poussee-redimensionnee~1]
package fr.lemesre.omnicontacts.synchro

import android.accounts.Account
import android.content.ContentProviderClient
import android.content.ContentProviderOperation
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Photo
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.RawContacts
import fr.lemesre.omnicontacts.coeur.FicheFfi

/** [image] : photo retenue d'une fiche, par leurs deux identifiants ; null si elle n'existe plus. */
class EcrivainContacts(
    private val client: ContentProviderClient,
    private val compte: Account,
    private val image: (fiche: String, photo: String) -> ByteArray?,
) {
    private fun commeSynchroniseur(uri: Uri): Uri = uri.buildUpon()
        .appendQueryParameter(ContactsContract.CALLER_IS_SYNCADAPTER, "true")
        .appendQueryParameter(RawContacts.ACCOUNT_NAME, compte.name)
        .appendQueryParameter(RawContacts.ACCOUNT_TYPE, compte.type)
        .build()

    private val contactsBruts = commeSynchroniseur(RawContacts.CONTENT_URI)
    private val donnees = commeSynchroniseur(Data.CONTENT_URI)

    /** Contact brut existant : identifiant et empreinte. */
    private data class Existant(val id: Long, val empreinte: String?)

    private fun existants(): Map<String, Existant> {
        val existants = mutableMapOf<String, Existant>()
        client.query(
            contactsBruts,
            arrayOf(RawContacts._ID, RawContacts.SOURCE_ID, RawContacts.SYNC1),
            "${RawContacts.ACCOUNT_TYPE} = ? AND ${RawContacts.ACCOUNT_NAME} = ?",
            arrayOf(compte.type, compte.name),
            null,
        )?.use { curseur ->
            while (curseur.moveToNext()) {
                val source = curseur.getString(1) ?: continue
                existants[source] = Existant(curseur.getLong(0), curseur.getString(2))
            }
        }
        return existants
    }

    /** Publie les fiches ; rend le nombre de contacts écrits et retirés. */
    fun publier(fiches: List<FicheFfi>): Pair<Int, Int> {
        val existants = existants()
        var ecrits = 0
        val operations = ArrayList<ContentProviderOperation>()
        var poids = 0
        for (fiche in fiches) {
            val lignes = LignesContacts.lignes(fiche)
            val empreinte = LignesContacts.empreinte(lignes)
            val existant = existants[fiche.id]
            if (existant?.empreinte == empreinte) continue
            ecrits++
            val photo = fiche.photo?.let { image(fiche.id, it) }
            if (poids + (photo?.size ?: 0) > POIDS) {
                appliquer(operations)
                poids = 0
            }
            poids += photo?.size ?: 0
            val aInserer = lignes.mapNotNull { insertion(it, photo) }
            if (existant == null) {
                val debut = operations.size
                operations += ContentProviderOperation.newInsert(contactsBruts)
                    .withValue(RawContacts.ACCOUNT_NAME, compte.name)
                    .withValue(RawContacts.ACCOUNT_TYPE, compte.type)
                    .withValue(RawContacts.SOURCE_ID, fiche.id)
                    .withValue(RawContacts.SYNC1, empreinte)
                    .withValue(RawContacts.RAW_CONTACT_IS_READ_ONLY, 1)
                    .build()
                aInserer.forEach { operations += it.withValueBackReference(Data.RAW_CONTACT_ID, debut).build() }
            } else {
                operations += ContentProviderOperation.newDelete(donnees)
                    .withSelection("${Data.RAW_CONTACT_ID} = ?", arrayOf(existant.id.toString()))
                    .build()
                aInserer.forEach { operations += it.withValue(Data.RAW_CONTACT_ID, existant.id).build() }
                operations += ContentProviderOperation.newUpdate(contactsBruts)
                    .withSelection("${RawContacts._ID} = ?", arrayOf(existant.id.toString()))
                    .withValue(RawContacts.SYNC1, empreinte)
                    .build()
            }
            if (operations.size >= LOT) {
                appliquer(operations)
                poids = 0
            }
        }
        val gardes = fiches.map { it.id }.toSet()
        val retires = existants.filterKeys { it !in gardes }.values
        retires.forEach {
            operations += ContentProviderOperation.newDelete(contactsBruts)
                .withSelection("${RawContacts._ID} = ?", arrayOf(it.id.toString()))
                .build()
            // Android refuse un lot de plus de 500 opérations : le retrait
            // d'un gros compte se découpe comme les écritures.
            if (operations.size >= LOT) appliquer(operations)
        }
        appliquer(operations)
        return ecrits to retires.size
    }

    /** Insertion d'une ligne ; null pour une photo qui n'existe plus. */
    private fun insertion(ligne: Ligne, photo: ByteArray?): ContentProviderOperation.Builder? {
        val operation = ContentProviderOperation.newInsert(donnees).withValue(Data.MIMETYPE, ligne.mimetype)
        if (ligne.mimetype == Mime.PHOTO) {
            // Choisie par l'utilisateur, elle passe devant celle des autres comptes.
            return photo?.let { operation.withValue(Photo.PHOTO, it).withValue(Data.IS_SUPER_PRIMARY, 1) }
        }
        ligne.colonnes.forEach { (colonne, valeur) -> operation.withValue(colonne, valeur) }
        return operation
    }

    private fun appliquer(operations: ArrayList<ContentProviderOperation>) {
        if (operations.isEmpty()) return
        client.applyBatch(ArrayList(operations))
        operations.clear()
    }

    private companion object {
        /** Opérations par lot : un lot reste sous la limite de transaction Binder. */
        const val LOT = 300

        /** Octets de photos par lot, pour la même raison ; une photo seule peut le dépasser. */
        const val POIDS = 300_000
    }
}
