// Paramètres de connexion des sources CardDAV et Google, gardés côté
// Android (ADR-0010, ADR-0017) : URL du carnet, identifiant, adresse et
// identifiant client en clair ; mot de passe et jeton de renouvellement
// chiffrés par le coffre. Le cœur ne connaît que l'identifiant de la source.
// [impl->req~synchronisation-directe~1]
// [impl->req~source-google~1]
package fr.lemesre.omnicontacts.sources

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import fr.lemesre.omnicontacts.coeur.SourceFfi
import fr.lemesre.omnicontacts.stockage.CompteTelephone

/** Source Google prête à synchroniser (ADR-0017). */
class SourceGoogle(
    val id: String,
    val nom: String,
    val adresse: String,
    val client: String,
    private val chiffre: Chiffre,
) {
    /** Jeton de renouvellement déchiffré, le temps d'un appel. */
    fun renouvellement(): String = Coffre.dechiffrer(chiffre)
}

/** Autorisation Google en attente du retour du navigateur. */
class AttenteGoogle(val adresse: String, val client: String, private val chiffre: Chiffre) {
    /** Vérificateur PKCE déchiffré. */
    fun verificateur(): String = Coffre.dechiffrer(chiffre)
}

/** Source CardDAV prête à synchroniser. */
class SourceCardDav(
    val id: String,
    val nom: String,
    val carnet: String,
    val utilisateur: String,
    private val chiffre: Chiffre,
) {
    /** Mot de passe déchiffré, le temps d'un appel. */
    fun motDePasse(): String = Coffre.dechiffrer(chiffre)
}

class ConfigurationsSources(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.getSharedPreferences("sources", Context.MODE_PRIVATE))

    fun enregistrer(id: String, carnet: String, utilisateur: String, motDePasse: String) {
        val chiffre = Coffre.chiffrer(motDePasse)
        preferences.edit {
            putString("$id.carnet", carnet)
            putString("$id.utilisateur", utilisateur)
            putString("$id.iv", chiffre.iv)
            putString("$id.mdp", chiffre.donnees)
        }
    }

    /** Identifiant de connexion d'une source CardDAV ; null pour une autre source. */
    fun utilisateur(id: String): String? = preferences.getString("$id.utilisateur", null)

    /**
     * Remplace l'identifiant et le mot de passe d'une source CardDAV. Son
     * carnet ne change pas : les fiches liées absentes d'un autre carnet
     * passeraient pour supprimées (OQ-008).
     */
    fun remplacerIdentifiants(id: String, utilisateur: String, motDePasse: String) {
        val carnet = requireNotNull(preferences.getString("$id.carnet", null)) { "source sans carnet" }
        enregistrer(id, carnet, utilisateur, motDePasse)
    }

    /** Oublie tout d'une source retirée : connexion, secrets, rôle d'import. */
    // [impl->req~retrait-d-une-source~1]
    @Synchronized
    fun oublier(id: String) {
        val comptes = preferences.all.filter { (cle, valeur) -> cle.startsWith(PREFIXE_COMPTE) && valeur == id }.keys
        val estLocale = sourceStockageLocal == id
        val estSim = sourceSim == id
        preferences.edit {
            preferences.all.keys.filter { it.startsWith("$id.") }.forEach { remove(it) }
            // Un compte retiré ne revient pas de lui-même à la synchronisation suivante.
            comptes.forEach { putString(it, ECARTE) }
            if (estLocale) putString(LOCAL, ECARTE)
            if (estSim) remove("sim.source")
        }
    }

    /** Sources configurées dont les paramètres de connexion sont connus. */
    fun toutes(sources: List<SourceFfi>): List<SourceCardDav> = sources.mapNotNull { source ->
        val carnet = preferences.getString("${source.id}.carnet", null) ?: return@mapNotNull null
        val utilisateur = preferences.getString("${source.id}.utilisateur", null) ?: return@mapNotNull null
        val iv = preferences.getString("${source.id}.iv", null) ?: return@mapNotNull null
        val mdp = preferences.getString("${source.id}.mdp", null) ?: return@mapNotNull null
        SourceCardDav(source.id, source.nom, carnet, utilisateur, Chiffre(iv, mdp))
    }

    /** Sources en ligne dont le mot de passe ou l'autorisation manque, comme après une restauration. */
    fun sansSecret(sources: List<SourceFfi>): List<SourceFfi> = sources.filter {
        carnet(it.id) != null && !preferences.contains("${it.id}.mdp") && !preferences.contains("${it.id}.jeton")
    }

    fun carnet(id: String): String? =
        preferences.getString("$id.carnet", null) ?: preferences.getString("$id.adresse", null)?.let { "Google : $it" }

    /**
     * Enregistre une source Google : adresse et identifiant client en clair,
     * jeton de renouvellement chiffré par le coffre (ADR-0010, ADR-0017).
     */
    fun enregistrerGoogle(id: String, adresse: String, client: String, renouvellement: String) {
        val chiffre = Coffre.chiffrer(renouvellement)
        preferences.edit {
            putString("$id.adresse", adresse)
            putString("$id.client", client)
            putString("$id.iv", chiffre.iv)
            putString("$id.jeton", chiffre.donnees)
        }
    }

    /** Sources Google configurées dont l'autorisation est connue. */
    fun toutesGoogle(sources: List<SourceFfi>): List<SourceGoogle> = sources.mapNotNull { source ->
        val adresse = preferences.getString("${source.id}.adresse", null) ?: return@mapNotNull null
        val client = preferences.getString("${source.id}.client", null) ?: return@mapNotNull null
        val iv = preferences.getString("${source.id}.iv", null) ?: return@mapNotNull null
        val jeton = preferences.getString("${source.id}.jeton", null) ?: return@mapNotNull null
        SourceGoogle(source.id, source.nom, adresse, client, Chiffre(iv, jeton))
    }

    /** Source Google déjà configurée pour une adresse, s'il en est une. */
    fun sourceGoogle(sources: List<SourceFfi>, adresse: String): String? =
        sources.firstOrNull { preferences.getString("${it.id}.adresse", null).equals(adresse, ignoreCase = true) }?.id

    /** Dernier identifiant client OAuth saisi, pour préremplir le formulaire. */
    var clientGoogle: String?
        get() = preferences.getString("google.client", null)
        set(valeur) = preferences.edit { putString("google.client", valeur) }

    /** Garde une autorisation en attente, le vérificateur chiffré. */
    fun attendreGoogle(etat: String, adresse: String, client: String, verificateur: String) {
        val chiffre = Coffre.chiffrer(verificateur)
        preferences.edit {
            putString("google.attente.etat", etat)
            putString("google.attente.adresse", adresse)
            putString("google.attente.client", client)
            putString("google.attente.iv", chiffre.iv)
            putString("google.attente.verificateur", chiffre.donnees)
        }
    }

    /**
     * Autorisation en attente dont l'état est celui reçu, retirée des
     * préférences ; null si l'état ne correspond pas (retour forgé ou
     * périmé).
     */
    fun reprendreGoogle(etat: String?): AttenteGoogle? {
        val attendu = preferences.getString("google.attente.etat", null)
        val attente = if (attendu != null && attendu == etat) {
            val adresse = preferences.getString("google.attente.adresse", null)
            val client = preferences.getString("google.attente.client", null)
            val iv = preferences.getString("google.attente.iv", null)
            val verificateur = preferences.getString("google.attente.verificateur", null)
            if (adresse != null && client != null && iv != null && verificateur != null) {
                AttenteGoogle(adresse, client, Chiffre(iv, verificateur))
            } else {
                null
            }
        } else {
            null
        }
        preferences.edit {
            listOf("etat", "adresse", "client", "iv", "verificateur").forEach { remove("google.attente.$it") }
        }
        return attente
    }

    /** Source d'import du stockage local, une fois créée (ADR-0015). */
    val sourceStockageLocal: String?
        get() = preferences.getString(LOCAL, null)?.takeIf { it != ECARTE }

    private fun cle(compte: CompteTelephone): String = if (compte.local) LOCAL else "$PREFIXE_COMPTE${compte.type}|${compte.nom}"

    /** Vrai pour une source lue dans les contacts du téléphone. */
    // [impl->req~comptes-du-telephone~1]
    fun lueSurLeTelephone(id: String): Boolean =
        id == sourceStockageLocal || preferences.all.any { (cle, valeur) -> cle.startsWith(PREFIXE_COMPTE) && valeur == id }

    /** Compte du téléphone que lit cette source, ou null. */
    // [impl->req~origines-en-icones~2]
    fun compteDe(id: String): CompteTelephone? {
        if (id == sourceStockageLocal) return CompteTelephone("", "")
        val cle = preferences.all.entries.firstOrNull { (cle, valeur) -> cle.startsWith(PREFIXE_COMPTE) && valeur == id }?.key ?: return null
        return CompteTelephone(cle.removePrefix(PREFIXE_COMPTE).substringBefore('|'), cle.removePrefix(PREFIXE_COMPTE).substringAfter('|'))
    }

    /** Vrai si l'utilisateur a retiré ce compte, ou s'il relie déjà ses carnets lui-même. */
    fun ecarte(compte: CompteTelephone): Boolean = preferences.getString(cle(compte), null) == ECARTE

    /**
     * Source d'un compte du téléphone, créée par [creer] à sa première vue ;
     * null s'il est écarté. Un compte découvert alors qu'un carnet est déjà
     * relié directement n'est pas repris d'office : ce serait le même deux fois.
     */
    // [impl->req~comptes-du-telephone~1]
    @Synchronized
    fun sourceDuCompte(compte: CompteTelephone, creer: (String) -> String): String? {
        val connue = preferences.getString(cle(compte), null)
        val id = connue ?: if (relieDirectement(preferences.all.keys)) ECARTE else creer(compte.libelle)
        if (connue == null) preferences.edit { putString(cle(compte), id) }
        return id.takeIf { it != ECARTE }
    }

    /** Source d'un compte que l'utilisateur demande, fût-il écarté : la sienne, ou une nouvelle, jamais deux. */
    @Synchronized
    fun reprendre(compte: CompteTelephone, creer: (String) -> String): String =
        preferences.getString(cle(compte), null)?.takeIf { it != ECARTE }
            ?: creer(compte.libelle).also { id -> preferences.edit { putString(cle(compte), id) } }

    /** Source de la carte SIM, une fois ajoutée (ADR-0016). */
    var sourceSim: String?
        get() = preferences.getString("sim.source", null)
        set(id) = preferences.edit { putString("sim.source", id) }

    companion object {
        private const val LOCAL = "stockage-local.source"

        /** Valeur d'un compte dont l'utilisateur ne veut pas. */
        private const val ECARTE = ""

        /** Début de la clé d'un compte du téléphone, suivi de son type et de son nom. */
        const val PREFIXE_COMPTE = "compte|"

        /** Vrai si une source en ligne est configurée, d'après les clés des réglages. */
        fun relieDirectement(cles: Set<String>): Boolean =
            cles.any { !it.startsWith(PREFIXE_COMPTE) && (it.endsWith(".carnet") || (it.endsWith(".adresse") && !it.startsWith("google."))) }

        /** Motif du refus d'identifiants saisis, ou null s'ils conviennent. */
        fun refusIdentifiants(utilisateur: String, motDePasse: String): String? =
            if (utilisateur.isBlank() || motDePasse.isEmpty()) "L'identifiant et le mot de passe sont requis" else null

        /**
         * Motif du refus d'une URL de carnet, ou null si elle convient :
         * https seulement (http pour un serveur local de test), sans
         * identifiants dans l'URL.
         */
        fun refusCarnet(url: String): String? {
            val adresse = url.trim()
            val hote = adresse.substringAfter("://", "").substringBefore('/')
            val chiffree = adresse.startsWith("https://")
            val locale = adresse.startsWith("http://") && hote.substringBefore(':') in setOf("localhost", "127.0.0.1")
            return when {
                !chiffree && !locale -> "L'adresse doit commencer par https://"
                hote.isEmpty() -> "L'adresse doit nommer un serveur"
                '@' in hote -> "L'identifiant se saisit à part, pas dans l'adresse"
                else -> null
            }
        }
    }
}
