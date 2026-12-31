// Lecture et retrait des contacts du stockage local Android : contacts
// bruts sans compte, ou du compte local que déclare le système (ADR-0015).
// Le retrait ne vise que les contacts bruts encore locaux.
// [impl->req~import-stockage-local~1]
package fr.lemesre.omnicontacts.stockage

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.os.Build
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.Groups
import android.provider.ContactsContract.RawContacts
import fr.lemesre.omnicontacts.coeur.ContactLuFfi
import fr.lemesre.omnicontacts.synchro.Ligne
import java.io.IOException

/** Le fournisseur de contacts n'a pas répondu : une lecture partielle passerait pour des contacts vidés. */
class LectureImpossible : IOException("contacts du téléphone illisibles pour le moment")

class StockageLocal(private val context: Context) {
    private val resolveur: ContentResolver = context.contentResolver

    /** Contacts du stockage local, non supprimés. */
    fun lire(): List<ContactLuFfi> = filtreLocal().let { (filtre, arguments) -> lire(filtre, arguments) }

    /** Contacts d'un compte, non supprimés. */
    // [impl->req~comptes-du-telephone~2]
    fun lire(compte: CompteTelephone): List<ContactLuFfi> = filtre(compte).let { (filtre, arguments) -> lire(filtre, arguments) }

    /** État des contacts d'un compte : il change dès que l'un d'eux est ajouté, modifié ou retiré. */
    fun etat(compte: CompteTelephone): String {
        val (filtre, arguments) = filtre(compte)
        var (nombre, somme) = 0 to 1L
        resolveur.query(
            RawContacts.CONTENT_URI,
            arrayOf(RawContacts._ID, RawContacts.VERSION),
            "$filtre AND ${RawContacts.DELETED} = 0",
            arguments,
            RawContacts._ID,
        ).lisible().use { curseur ->
            while (curseur.moveToNext()) {
                nombre++
                somme = (somme * 31 + curseur.getLong(0)) * 31 + curseur.getLong(1)
            }
        }
        // Renommer un groupe ne touche pas ses membres.
        return "$nombre:$somme:${groupes().hashCode()}"
    }

    /** Version de chaque contact brut d'un compte, à relever avant de le lire. */
    // [impl->req~ecriture-vers-les-comptes~1]
    fun versions(compte: CompteTelephone): Map<Long, Long> = buildMap {
        val (filtre, arguments) = filtre(compte)
        resolveur.query(
            RawContacts.CONTENT_URI,
            arrayOf(RawContacts._ID, RawContacts.VERSION),
            "$filtre AND ${RawContacts.DELETED} = 0",
            arguments,
            null,
        ).lisible().use { curseur -> while (curseur.moveToNext()) put(curseur.getLong(0), curseur.getLong(1)) }
    }

    /** Contacts d'un compte que le serveur n'a jamais reçus. */
    // [impl->req~contacts-jamais-envoyes~1]
    fun envoi(compte: CompteTelephone): EnvoiCompte {
        val (filtre, arguments) = filtre(compte)
        val contacts = mutableListOf<Pair<Boolean, String?>>()
        resolveur.query(
            RawContacts.CONTENT_URI,
            arrayOf(RawContacts.DIRTY, RawContacts.SOURCE_ID),
            "$filtre AND ${RawContacts.DELETED} = 0",
            arguments,
            null,
        ).lisible().use { curseur ->
            while (curseur.moveToNext()) contacts += (curseur.getInt(0) == 1) to curseur.getString(1)
        }
        return EnvoiCompte.compter(contacts)
    }

    private fun lire(filtre: String, arguments: Array<String>?): List<ContactLuFfi> {
        val noms = linkedMapOf<Long, String?>()
        resolveur.query(
            RawContacts.CONTENT_URI,
            arrayOf(RawContacts._ID, RawContacts.DISPLAY_NAME_PRIMARY),
            "$filtre AND ${RawContacts.DELETED} = 0",
            arguments,
            RawContacts._ID,
        ).lisible().use { curseur ->
            while (curseur.moveToNext()) noms[curseur.getLong(0)] = curseur.getString(1)
        }
        val groupes = groupes()
        val lignes = lignes(noms.keys)
        // Un contact nommé sans aucune ligne vient d'être supprimé, entre les deux lectures.
        return noms.filter { (id, nom) -> nom == null || id in lignes }
            .map { (id, nom) -> ContactsLocaux.contact(id, nom, lignes[id].orEmpty(), groupes) }
    }

    /**
     * Retire du stockage local les contacts bruts désignés par leurs
     * identifiants d'import ; un contact qui n'est plus local est épargné.
     * Rend le nombre de contacts retirés.
     */
    fun retirer(uids: Collection<String>): Int {
        val (filtre, arguments) = filtreLocal()
        return uids.mapNotNull(ContactsLocaux::idBrut).chunked(LOT).sumOf { ids ->
            resolveur.delete(
                RawContacts.CONTENT_URI,
                "${RawContacts._ID} IN (${ids.joinToString(",") { "?" }}) AND $filtre",
                (ids.map(Long::toString) + arguments.orEmpty()).toTypedArray(),
            )
        }
    }

    /** Lignes d'un seul contact brut, avec leur identifiant. */
    fun lignesPlacees(id: Long): List<LignePlacee> = placees(listOf(id))[id].orEmpty()

    /** Lignes de données des contacts bruts donnés, par contact. */
    private fun lignes(ids: Collection<Long>): Map<Long, List<Ligne>> = placees(ids).mapValues { (_, lignes) -> lignes.map { it.ligne } }

    private fun placees(ids: Collection<Long>): Map<Long, List<LignePlacee>> {
        val colonnes = (1..10).map { "data$it" }
        val parContact = mutableMapOf<Long, MutableList<LignePlacee>>()
        ids.chunked(LOT).forEach { lot ->
            resolveur.query(
                Data.CONTENT_URI,
                arrayOf(Data.RAW_CONTACT_ID, Data.MIMETYPE, Data._ID) + colonnes,
                "${Data.RAW_CONTACT_ID} IN (${lot.joinToString(",") { "?" }})",
                lot.map(Long::toString).toTypedArray(),
                "${Data.RAW_CONTACT_ID}, ${Data._ID}",
            ).lisible().use { curseur ->
                while (curseur.moveToNext()) {
                    val valeurs = colonnes.mapIndexedNotNull { i, nom ->
                        curseur.getString(i + 3)?.let { nom to it }
                    }.toMap()
                    parContact.getOrPut(curseur.getLong(0)) { mutableListOf() } +=
                        LignePlacee(curseur.getLong(2), Ligne(curseur.getString(1), valeurs))
                }
            }
        }
        return parContact
    }

    private fun Cursor?.lisible(): Cursor = this ?: throw LectureImpossible()

    /** Titre des groupes que l'utilisateur a faits, par identifiant ; ceux du système (« Mes contacts ») n'en sont pas. */
    fun groupes(): Map<String, String> = buildMap {
        resolveur.query(
            Groups.CONTENT_URI,
            arrayOf(Groups._ID, Groups.TITLE),
            "${Groups.DELETED} = 0 AND ${Groups.SYSTEM_ID} IS NULL AND ${Groups.AUTO_ADD} = 0 AND ${Groups.FAVORITES} = 0",
            null,
            null,
        ).lisible().use { curseur ->
            while (curseur.moveToNext()) curseur.getString(1)?.let { put(curseur.getString(0), it) }
        }
    }

    /** Filtre d'un compte, valable aussi pour ses groupes : les colonnes ont le même nom. */
    fun filtre(compte: CompteTelephone): Pair<String, Array<String>?> = when {
        compte.local -> filtreLocal()
        else -> "${RawContacts.ACCOUNT_TYPE} = ? AND IFNULL(${RawContacts.ACCOUNT_NAME}, '') = ?" to arrayOf(compte.type, compte.nom)
    }

    /** Type du compte local que déclare le système, s'il en a un. */
    fun typeLocal(): String? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        RawContacts.getLocalAccountType(context)
    } else {
        null
    }

    /** Filtre des contacts bruts locaux : sans compte, ou du compte local du système. */
    private fun filtreLocal(): Pair<String, Array<String>?> {
        val type = typeLocal()
        return if (type == null) {
            "${RawContacts.ACCOUNT_TYPE} IS NULL" to null
        } else {
            "(${RawContacts.ACCOUNT_TYPE} IS NULL OR ${RawContacts.ACCOUNT_TYPE} = ?)" to arrayOf(type)
        }
    }

    private companion object {
        /** Taille des lots d'identifiants, sous la limite des paramètres SQLite. */
        const val LOT = 500
    }
}
