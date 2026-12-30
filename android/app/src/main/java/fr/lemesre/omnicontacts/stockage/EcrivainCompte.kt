// Écriture d'un contact dans un compte du téléphone (ADR-0027) : les lignes
// changées partent en un seul lot, qui échoue si le contact a bougé depuis sa
// lecture. L'application du compte (Google, /e/, DAVx⁵) voit le contact
// modifié et l'envoie elle-même à son serveur.
// [impl->req~ecriture-vers-les-comptes~1]
package fr.lemesre.omnicontacts.stockage

import android.content.ContentProviderOperation
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.OperationApplicationException
import android.os.RemoteException
import android.provider.ContactsContract
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.Groups
import android.provider.ContactsContract.RawContacts
import fr.lemesre.omnicontacts.coeur.EcritureContactFfi
import fr.lemesre.omnicontacts.coeur.EcrivainDeCompte
import fr.lemesre.omnicontacts.coeur.GesteFfi
import fr.lemesre.omnicontacts.synchro.Mime

/** Compte ou contact que le téléphone interdit de modifier. */
private class NonModifiable : IllegalStateException("ce contact ne se modifie pas")

/** [versions] : version de chaque contact brut, relevée avant la lecture du compte. */
class EcrivainCompte(
    private val resolveur: ContentResolver,
    private val stockage: StockageLocal,
    private val compte: CompteTelephone,
    private val versions: Map<Long, Long>,
) : EcrivainDeCompte {
    /** Motif du dernier refus, sans aucune donnée du contact. */
    var refus: String? = null
        private set

    override fun ecrire(ecriture: EcritureContactFfi): String? = try {
        when (ecriture.geste) {
            GesteFfi.CREER -> creer(ecriture)
            GesteFfi.MODIFIER -> modifier(ecriture)
            GesteFfi.SUPPRIMER -> supprimer(ecriture)
        }
    } catch (erreur: OperationApplicationException) {
        refuser(erreur)
    } catch (erreur: RemoteException) {
        refuser(erreur)
    } catch (erreur: RuntimeException) {
        // Le fournisseur de contacts lève aussi bien IllegalArgument que
        // SQLite ; rien ne doit traverser le cœur (EcrivainDeCompte).
        refuser(erreur)
    }

    private fun refuser(erreur: Exception): String? {
        refus = when (erreur) {
            is ContactChange, is OperationApplicationException -> "un contact a changé pendant l'écriture"
            is NonModifiable -> "un contact ne se modifie pas"
            else -> erreur.javaClass.simpleName
        }
        return null
    }

    private fun creer(ecriture: EcritureContactFfi): String {
        val operations = arrayListOf(
            ContentProviderOperation.newInsert(RawContacts.CONTENT_URI)
                .withValue(RawContacts.ACCOUNT_TYPE, compte.type.takeUnless { compte.local })
                .withValue(RawContacts.ACCOUNT_NAME, compte.nom.takeUnless { compte.local })
                .build(),
        )
        PlanEnvoi.gestes(emptyList(), ecriture.changements, emptyMap()).forEach { geste ->
            insertion(geste)?.let { operations += it.withValueBackReference(Data.RAW_CONTACT_ID, 0).build() }
        }
        val uri = resolveur.applyBatch(ContactsContract.AUTHORITY, operations).first().uri
        return ContactsLocaux.uid(ContentUris.parseId(checkNotNull(uri)))
    }

    private fun modifier(ecriture: EcritureContactFfi): String {
        val id = id(ecriture)
        val gestes = PlanEnvoi.gestes(stockage.lignesPlacees(id), ecriture.changements, stockage.groupes())
        val operations = arrayListOf(inchange(id))
        gestes.forEach { geste ->
            operations += when (geste) {
                is Geste.Modifier -> ContentProviderOperation.newUpdate(ligne(geste.id))
                    .apply { geste.colonnes.forEach { (colonne, texte) -> withValue(colonne, texte) } }
                is Geste.Supprimer -> ContentProviderOperation.newDelete(ligne(geste.id))
                else -> checkNotNull(insertion(geste)).withValue(Data.RAW_CONTACT_ID, id)
            }.build()
        }
        if (operations.size > 1) resolveur.applyBatch(ContactsContract.AUTHORITY, operations)
        return ecriture.uid
    }

    private fun supprimer(ecriture: EcritureContactFfi): String {
        val id = id(ecriture)
        val suppression = ContentProviderOperation.newDelete(ContentUris.withAppendedId(RawContacts.CONTENT_URI, id)).build()
        resolveur.applyBatch(ContactsContract.AUTHORITY, arrayListOf(inchange(id), suppression))
        return ecriture.uid
    }

    private fun insertion(geste: Geste): ContentProviderOperation.Builder? {
        val nouvelle = ContentProviderOperation.newInsert(Data.CONTENT_URI)
        return when (geste) {
            is Geste.Inserer -> nouvelle.withValue(Data.MIMETYPE, geste.ligne.mimetype)
                .apply { geste.ligne.colonnes.forEach { (colonne, texte) -> withValue(colonne, texte) } }
            is Geste.Ranger -> nouvelle.withValue(Data.MIMETYPE, Mime.GROUPE)
                .withValue(Data.DATA1, groupe(geste.groupe))
            else -> null
        }
    }

    /** Refuse tout le lot si le contact a changé, ou s'il a disparu. */
    private fun inchange(id: Long): ContentProviderOperation =
        ContentProviderOperation.newAssertQuery(ContentUris.withAppendedId(RawContacts.CONTENT_URI, id))
            .withValue(RawContacts.VERSION, versions[id] ?: throw ContactChange())
            .withValue(RawContacts.DELETED, 0)
            .withExpectedCount(1)
            .build()

    private fun id(ecriture: EcritureContactFfi): Long {
        val id = ContactsLocaux.idBrut(ecriture.uid) ?: throw ContactChange()
        resolveur.query(
            ContentUris.withAppendedId(RawContacts.CONTENT_URI, id),
            arrayOf(RawContacts.RAW_CONTACT_IS_READ_ONLY),
            null,
            null,
            null,
        )?.use { if (it.moveToFirst() && it.getInt(0) != 0) throw NonModifiable() }
        return id
    }

    private fun ligne(id: Long) = ContentUris.withAppendedId(Data.CONTENT_URI, id)

    /** Groupe du compte qui porte ce titre, créé au besoin. */
    private fun groupe(titre: String): Long {
        val (filtre, arguments) = stockage.filtre(compte)
        resolveur.query(Groups.CONTENT_URI, arrayOf(Groups._ID, Groups.TITLE), "$filtre AND ${Groups.DELETED} = 0", arguments, Groups._ID)?.use {
            while (it.moveToNext()) if (it.getString(1) == titre) return it.getLong(0)
        }
        val valeurs = ContentValues().apply {
            put(Groups.TITLE, titre)
            put(Groups.GROUP_VISIBLE, 1)
            if (!compte.local) {
                put(Groups.ACCOUNT_TYPE, compte.type)
                put(Groups.ACCOUNT_NAME, compte.nom)
            }
        }
        return ContentUris.parseId(checkNotNull(resolveur.insert(Groups.CONTENT_URI, valeurs)))
    }
}
