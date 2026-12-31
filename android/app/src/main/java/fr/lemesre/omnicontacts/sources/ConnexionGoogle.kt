// Autorisation d'un compte Google, de la demande au jeton gardé chiffré
// (ADR-0017, ADR-0028). Si le retour local n'aboutit pas — application arrêtée
// pendant que le navigateur est ouvert —, l'adresse qu'il affiche se colle.
// [impl->req~source-google~1]
package fr.lemesre.omnicontacts.sources

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ClientGoogleFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.PorteeGoogleFfi
import fr.lemesre.omnicontacts.compte.Compte
import java.security.GeneralSecurityException
import kotlin.concurrent.thread

class ConnexionGoogle(private val app: OmniContactsApp) {
    /** Issue de la dernière autorisation. */
    var message by mutableStateOf<String?>(null)
        private set

    /** Vrai tant qu'un retour est attendu. */
    var enAttente by mutableStateOf(app.configurations.attendGoogle)
        private set
    private var ecoute: EcouteGoogle? = null

    /** Prépare une autorisation et en rend la page ; hors du fil de l'interface. */
    @Synchronized
    fun demander(adresse: String, client: ClientGoogleFfi, portee: PorteeGoogleFfi): String {
        ecoute?.close()
        val nouvelle = EcouteGoogle.ouvrir()
        try {
            val demande = app.coeur.googleDemande(client, nouvelle.adresse, adresse, portee)
            app.configurations.attendreGoogle(demande.etat, adresse, client, nouvelle.adresse, portee, demande.verificateur)
            thread(isDaemon = true, name = "retour-google") {
                var attente: AttenteGoogle? = null
                val retour = nouvelle.use { it.attendre { recu -> app.configurations.reprendreGoogle(recu.etat).also { a -> attente = a } != null } }
                val reconnue = attente
                if (retour != null && reconnue != null) terminer(reconnue, retour)
            }
            ecoute = nouvelle
            message = null
            enAttente = true
            return demande.url
        } catch (erreur: ErreurFfi) {
            nouvelle.close()
            throw erreur
        } catch (erreur: GeneralSecurityException) {
            nouvelle.close()
            throw erreur
        }
    }

    /** Reçoit l'adresse que montre le navigateur ; hors du fil de l'interface. */
    fun coller(adresse: String) {
        val retour = RetourGoogle.lire(adresse)
        val attente = retour?.let { app.configurations.reprendreGoogle(it.etat) }
        if (retour == null || attente == null) {
            message = "Cette adresse n'est pas celle du retour attendu : elle commence par http://127.0.0.1"
        } else {
            ecoute?.close()
            terminer(attente, retour)
        }
    }

    private fun terminer(attente: AttenteGoogle, retour: RetourGoogle) {
        message = when (val code = retour.code) {
            null -> "Google n'a pas accordé l'accès (${retour.refus.orEmpty().take(60)})"
            else -> try {
                enregistrer(attente, code)
            } catch (erreur: ErreurFfi) {
                erreur.message
            } catch (erreur: GeneralSecurityException) {
                "Coffre indisponible (${erreur.javaClass.simpleName})"
            }
        }
        enAttente = false
    }

    /** Échange le code, garde le jeton, crée ou réautorise la source. */
    private fun enregistrer(attente: AttenteGoogle, code: String): String {
        val client = attente.client.ouvrir()
        val renouvellement = app.coeur.googleEchanger(client, attente.retour, code, attente.verificateur())
        // [impl->req~groupes-suivis~1]
        if (attente.portee == PorteeGoogleFfi.LIBELLES) {
            app.groupesSuivis.relierGoogle(attente.adresse, client, renouvellement)
            return "Compte relié : choisissez les groupes à suivre."
        }
        val nom = "Google (${attente.adresse})"
        val existante = app.configurations.sourceGoogle(app.coeur.sources(), attente.adresse)
        val id = existante ?: app.coeur.ajouterSource(nom, false, false)
        app.configurations.enregistrerGoogle(id, attente.adresse, client, renouvellement)
        app.echecs.remove(nom)
        Compte.synchroniser()
        return if (existante == null) "Compte Google ajouté ; synchronisation lancée." else "Compte Google réautorisé ; synchronisation lancée."
    }
}
