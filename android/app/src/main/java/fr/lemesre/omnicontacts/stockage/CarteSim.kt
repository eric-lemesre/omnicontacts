// Lecture de la carte SIM : nom et numéro de chaque enregistrement ADN, par
// SimPhonebookContract (ADR-0016), ou par le fournisseur historique quand le
// contrat refuse l'annuaire ADN de la SIM (ADR-0018). Rien n'y est jamais
// écrit.
// [impl->req~source-sim-lecture-seule~1]
package fr.lemesre.omnicontacts.stockage

import android.content.ContentResolver
import android.content.Context
import android.provider.SimPhonebookContract.ElementaryFiles
import android.provider.SimPhonebookContract.SimRecords
import androidx.core.net.toUri
import fr.lemesre.omnicontacts.coeur.ChampFfi
import fr.lemesre.omnicontacts.coeur.ContactLuFfi
import fr.lemesre.omnicontacts.coeur.ValeurLueFfi

/** Voie par laquelle l'annuaire ADN d'un abonnement se lit. */
enum class VoieSim {
    /** `SimPhonebookContract`, qui déclare l'annuaire ADN de la SIM. */
    CONTRAT,

    /** Fournisseur historique `content://icc/adn`, quand le contrat ne déclare pas l'ADN. */
    HISTORIQUE,
}

/** Traduction d'un enregistrement SIM, sans classe Android, éprouvée sur la JVM. */
object EntreesSim {
    /** Contact à importer : nom et numéro seulement ; null pour un enregistrement vide. */
    fun contact(abonnement: Int, enregistrement: Int, nom: String?, numero: String?): ContactLuFfi? {
        val valeurs = listOfNotNull(
            nom?.trim()?.takeIf { it.isNotEmpty() }?.let { ValeurLueFfi(ChampFfi.NOM_AFFICHE, it, emptyList()) },
            numero?.trim()?.takeIf { it.isNotEmpty() }?.let { ValeurLueFfi(ChampFfi.TELEPHONE, it, emptyList()) },
        )
        if (valeurs.isEmpty()) return null
        return ContactLuFfi("sim-$abonnement-$enregistrement", valeurs, emptyList())
    }

    /**
     * Voie de lecture de chaque abonnement présent, d'après les fichiers
     * élémentaires que déclare le contrat, donnés en (abonnement, est ADN) :
     * le contrat quand il déclare l'ADN de l'abonnement, le fournisseur
     * historique sinon (ADR-0018).
     */
    fun voies(fichiers: List<Pair<Int, Boolean>>): Map<Int, VoieSim> =
        fichiers.groupBy({ it.first }, { it.second }).mapValues { (_, adn) ->
            if (adn.any { it }) VoieSim.CONTRAT else VoieSim.HISTORIQUE
        }

    /**
     * Entrées de toutes les SIM, ou null si aucune n'est présente ou si l'une
     * n'a pas pu se lire : une lecture partielle ferait passer ses entrées
     * pour supprimées.
     */
    fun reunir(lues: List<List<ContactLuFfi>?>): List<ContactLuFfi>? =
        if (lues.isEmpty() || lues.any { it == null }) null else lues.filterNotNull().flatten()
}

class CarteSim(context: Context) {
    private val resolveur: ContentResolver = context.contentResolver

    /**
     * Entrées de toutes les SIM présentes ; null si l'un des annuaires ADN n'est
     * pas lisible (SIM retirée ou verrouillée) : une lecture vide ne vaut pas
     * disparition des entrées.
     */
    fun lire(): List<ContactLuFfi>? {
        val fichiers = mutableListOf<Pair<Int, Boolean>>()
        resolveur.query(
            ElementaryFiles.CONTENT_URI,
            arrayOf(ElementaryFiles.SUBSCRIPTION_ID, ElementaryFiles.EF_TYPE),
            null,
            null,
            null,
        )?.use { curseur ->
            while (curseur.moveToNext()) fichiers += curseur.getInt(0) to (curseur.getInt(1) == ElementaryFiles.EF_ADN)
        }
        val lues = EntreesSim.voies(fichiers).map { (abonnement, voie) ->
            when (voie) {
                VoieSim.CONTRAT -> parContrat(abonnement)
                VoieSim.HISTORIQUE -> parFournisseurHistorique(abonnement)
            }
        }
        return EntreesSim.reunir(lues)
    }

    private fun parContrat(abonnement: Int): List<ContactLuFfi>? = resolveur.query(
        SimRecords.getContentUri(abonnement, ElementaryFiles.EF_ADN),
        arrayOf(SimRecords.RECORD_NUMBER, SimRecords.NAME, SimRecords.PHONE_NUMBER),
        null,
        null,
        null,
    )?.use { curseur ->
        buildList {
            while (curseur.moveToNext()) {
                EntreesSim.contact(abonnement, curseur.getInt(0), curseur.getString(1), curseur.getString(2))
                    ?.let { add(it) }
            }
        }
    }

    /**
     * Annuaire ADN par le fournisseur historique, celui de l'import SIM des
     * applications Contacts : `_id` y est le rang de l'enregistrement. Le
     * fournisseur ignore la projection demandée, d'où la lecture des
     * colonnes par leur nom. Null si le fournisseur refuse la lecture.
     */
    private fun parFournisseurHistorique(abonnement: Int): List<ContactLuFfi>? = try {
        resolveur.query("content://icc/adn/subId/$abonnement".toUri(), null, null, null, null)
            ?.use { curseur ->
                val rang = curseur.getColumnIndexOrThrow("_id")
                val nom = curseur.getColumnIndexOrThrow("name")
                val numero = curseur.getColumnIndexOrThrow("number")
                buildList {
                    while (curseur.moveToNext()) {
                        EntreesSim.contact(abonnement, curseur.getInt(rang), curseur.getString(nom), curseur.getString(numero))
                            ?.let { add(it) }
                    }
                }
            }
    } catch (refus: IllegalArgumentException) {
        // Fournisseur absent ou abonnement inconnu de lui : SIM illisible.
        null
    } catch (refus: UnsupportedOperationException) {
        null
    }
}
