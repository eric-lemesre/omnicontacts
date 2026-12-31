// Comptes dont les contacts sont déjà sur le téléphone (Murena, Google,
// DAVx⁵…) : chacun se lit avec la seule permission des contacts, sans
// identifiant ni mot de passe, et devient une source en lecture seule
// (ADR-0024).
// [impl->req~comptes-du-telephone~2]
package fr.lemesre.omnicontacts.stockage

import android.content.ContentResolver
import android.content.Context
import android.provider.ContactsContract
import android.provider.ContactsContract.RawContacts
import fr.lemesre.omnicontacts.compte.Compte

/** Compte du téléphone, désigné comme Android le fait ; sans type ni nom, le stockage local. */
data class CompteTelephone(val type: String, val nom: String) {
    val local: Boolean get() = type.isEmpty()

    /** Service du compte : Murena, Google… */
    val service: String
        get() = SERVICES.firstOrNull { (partie, _) -> type.contains(partie) }?.second
            ?: (type.split('.').lastOrNull { it !in GENERIQUES } ?: type).replaceFirstChar(Char::uppercase)

    /** Nom de la source, lisible : le service, puis le compte. */
    val libelle: String
        get() = when {
            local -> "Stockage local"
            nom.isBlank() -> service
            else -> "$service ($nom)"
        }

    /** Ce qui gère le compte sur le téléphone : deux d'un même service s'y distinguent. */
    // [impl->req~contacts-jamais-envoyes~1]
    val gestion: String?
        get() = when {
            type.startsWith("foundation.e.") -> "Compte géré par /e/OS"
            type == "com.google" -> "Compte Google d'Android"
            else -> null
        }

    private companion object {
        /** Service reconnu à une partie du type de compte, du plus précis au plus général. */
        val SERVICES = listOf(
            "e.accountmanager.eelo" to "Murena",
            "e.accountmanager.google" to "Google",
            "e.accountmanager.yahoo" to "Yahoo",
            "davdroid" to "DAVx⁵",
            "com.google" to "Google",
            "com.osp.app.signin" to "Samsung",
            "microsoft.office.outlook" to "Outlook",
            "exchange" to "Exchange",
        )

        /** Mots d'un type de compte qui ne nomment pas le service. */
        val GENERIQUES = setOf("com", "org", "account", "accounts", "address_book", "contacts", "sync")
    }
}

class ComptesTelephone(private val context: Context) {
    private val resolveur: ContentResolver = context.contentResolver

    /** Comptes à reprendre, présents avec au moins un contact ; les plus fournis d'abord. */
    fun lister(): List<CompteTelephone> {
        val locaux = StockageLocal(context).typeLocal()
        val nombres = mutableMapOf<CompteTelephone, Int>()
        resolveur.query(
            RawContacts.CONTENT_URI,
            arrayOf(RawContacts.ACCOUNT_TYPE, RawContacts.ACCOUNT_NAME),
            "${RawContacts.DELETED} = 0",
            null,
            null,
        )?.use { curseur ->
            while (curseur.moveToNext()) {
                nombres.merge(compte(curseur.getString(0), curseur.getString(1), locaux), 1, Int::plus)
            }
        }
        val sansEnvoi = ContentResolver.getSyncAdapterTypes()
            .filter { it.authority == ContactsContract.AUTHORITY && !it.supportsUploading() }
            .map { it.accountType }.toSet()
        return retenus(nombres, sansEnvoi)
    }

    companion object {
        /** Messageries et appels : leurs contacts recopient ceux des autres comptes. */
        private val MESSAGERIES = setOf(
            "com.whatsapp", "com.whatsapp.w4b", "org.thoughtcrime.securesms", "org.telegram.messenger",
            "org.telegram.messenger.web", "com.facebook.messenger", "com.viber.voip", "ch.threema.app",
            "im.vector.app", "io.element.android.x", "com.google.android.apps.tachyon", "com.microsoft.teams",
        )

        fun compte(type: String?, nom: String?, typeLocal: String?): CompteTelephone =
            if (type.isNullOrEmpty() || type == typeLocal) CompteTelephone("", "") else CompteTelephone(type, nom.orEmpty())

        /**
         * Comptes retenus : ni le nôtre, ni une messagerie, ni un compte dont
         * l'application ne renvoie rien à un carnet ([sansEnvoi]).
         */
        fun retenus(nombres: Map<CompteTelephone, Int>, sansEnvoi: Set<String>): List<CompteTelephone> =
            nombres.entries
                .filter { (compte, _) -> compte.type != Compte.TYPE && compte.type !in MESSAGERIES && compte.type !in sansEnvoi }
                .sortedByDescending { it.value }.map { it.key }
    }
}
