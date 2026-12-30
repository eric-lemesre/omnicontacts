// Services dont les groupes se relisent d'eux-mêmes : les libellés d'un compte
// Google, les catégories d'un carnet comme celui de Murena. Le téléphone ne
// les reçoit pas de leurs applications (ADR-0029). Rien n'y est écrit.
// [impl->req~groupes-suivis~1]
package fr.lemesre.omnicontacts.sources

import android.content.SharedPreferences
import androidx.core.content.edit
import fr.lemesre.omnicontacts.coeur.AccesGroupesFfi
import fr.lemesre.omnicontacts.coeur.BilanGroupesFfi
import fr.lemesre.omnicontacts.coeur.ClientGoogleFfi
import fr.lemesre.omnicontacts.coeur.Coeur
import fr.lemesre.omnicontacts.coeur.GroupeLuFfi

/** Un service au plus de chaque sorte. */
enum class ServiceGroupes(val code: String, val libelle: String) {
    GOOGLE("google", "Google"),
    CARNET("carnet", "Murena, Nextcloud ou autre carnet"),
}

class GroupesSuivis(private val preferences: SharedPreferences, private val configurations: ConfigurationsSources, private val coeur: () -> Coeur) {
    private fun cle(service: ServiceGroupes, nom: String) = "$PREFIXE${service.code}.$nom"

    private fun lire(service: ServiceGroupes, nom: String): String? = preferences.getString(cle(service, nom), null)

    /** Compte ou carnet relié, tel qu'on le montre ; null s'il n'y en a pas. */
    fun compte(service: ServiceGroupes): String? = when (service) {
        ServiceGroupes.GOOGLE -> lire(service, "adresse")
        ServiceGroupes.CARNET -> lire(service, "nom")
    }

    /** Groupes que l'utilisateur ne veut pas suivre ; null tant qu'il n'a pas choisi. */
    fun ecartes(service: ServiceGroupes): Set<String>? = lire(service, "ecartes")?.split('\n')?.filter { it.isNotEmpty() }?.toSet()

    fun choisir(service: ServiceGroupes, ecartes: Set<String>) = preferences.edit { putString(cle(service, "ecartes"), ecartes.joinToString("\n")) }

    /** Dernière relecture aboutie, en millisecondes. */
    fun derniere(service: ServiceGroupes): Long? = lire(service, "relu")?.toLongOrNull()

    fun relierGoogle(adresse: String, client: ClientGoogleFfi, renouvellement: String) {
        changerDeCompte(ServiceGroupes.GOOGLE, lire(ServiceGroupes.GOOGLE, "adresse")?.equals(adresse, ignoreCase = true) == true)
        configurations.garderClient(PREFIXE + ServiceGroupes.GOOGLE.code, client)
        val jeton = Coffre.chiffrer(renouvellement)
        preferences.edit {
            putString(cle(ServiceGroupes.GOOGLE, "adresse"), adresse)
            putString(cle(ServiceGroupes.GOOGLE, "jeton"), jeton.donnees)
            putString(cle(ServiceGroupes.GOOGLE, "iv"), jeton.iv)
        }
    }

    fun relierCarnet(nom: String, carnet: String, utilisateur: String, motDePasse: String) {
        changerDeCompte(ServiceGroupes.CARNET, lire(ServiceGroupes.CARNET, "carnet") == carnet)
        val secret = Coffre.chiffrer(motDePasse)
        preferences.edit {
            putString(cle(ServiceGroupes.CARNET, "nom"), nom)
            putString(cle(ServiceGroupes.CARNET, "carnet"), carnet)
            putString(cle(ServiceGroupes.CARNET, "utilisateur"), utilisateur)
            putString(cle(ServiceGroupes.CARNET, "mdp"), secret.donnees)
            putString(cle(ServiceGroupes.CARNET, "iv"), secret.iv)
        }
    }

    /** Un autre compte n'a pas retiré ce que portait le précédent : on repart sans mémoire. */
    private fun changerDeCompte(service: ServiceGroupes, meme: Boolean) {
        if (!meme) oublier(service)
    }

    /** Efface la connexion ; les contacts gardent leurs groupes. */
    fun oublier(service: ServiceGroupes) {
        coeur().oublierGroupes(service.code)
        preferences.edit { preferences.all.keys.filter { it.startsWith(cle(service, "")) }.forEach { remove(it) } }
    }

    /** Accès au service, secrets déchiffrés le temps d'un appel ; null s'ils manquent, comme après une restauration. */
    private fun acces(service: ServiceGroupes): AccesGroupesFfi? {
        fun secret(nom: String): String? {
            val (iv, donnees) = lire(service, "iv") to lire(service, nom)
            return if (iv != null && donnees != null) Coffre.dechiffrer(Chiffre(iv, donnees)) else null
        }
        return when (service) {
            ServiceGroupes.GOOGLE -> {
                val client = configurations.clientGarde(PREFIXE + service.code) ?: return null
                AccesGroupesFfi.Google(client.ouvrir(), secret("jeton") ?: return null)
            }
            ServiceGroupes.CARNET -> AccesGroupesFfi.Carnet(
                lire(service, "carnet") ?: return null,
                lire(service, "utilisateur") ?: return null,
                secret("mdp") ?: return null,
            )
        }
    }

    /** Groupes que porte aujourd'hui le service ; null s'il est à relier de nouveau. */
    fun groupes(service: ServiceGroupes): List<GroupeLuFfi>? = acces(service)?.let { coeur().groupesDuService(it) }

    /** Relit le service et reporte ce qui a changé ; null s'il est à relier de nouveau. */
    fun relire(service: ServiceGroupes): BilanGroupesFfi? = acces(service)?.let { acces ->
        coeur().suivreGroupes(service.code, acces, ecartes(service).orEmpty().toList()).also {
            preferences.edit { putString(cle(service, "relu"), System.currentTimeMillis().toString()) }
        }
    }

    /** Services choisis dont la relecture du jour est due. */
    fun dus(maintenant: Long): List<ServiceGroupes> = ServiceGroupes.entries.filter { service ->
        compte(service) != null && ecartes(service) != null && derniere(service).let { it == null || maintenant - it !in 0 until PERIODE }
    }

    companion object {
        /** Début des clés de ces réglages : ce ne sont pas des sources de contacts. */
        const val PREFIXE = "groupes."

        /** Une fois par jour : tout le carnet se relit. */
        private const val PERIODE = 24 * 60 * 60 * 1000L
    }
}
