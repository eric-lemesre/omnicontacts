// Ajout ou réautorisation d'un compte Google (ADR-0017) : adresse et
// client OAuth de l'utilisateur, puis page d'autorisation de Google ouverte
// dans le navigateur ; le retour arrive à ConnexionGoogle (ADR-0028).
// [impl->req~source-google~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ClientGoogleFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.PorteeGoogleFfi
import java.io.IOException
import java.security.GeneralSecurityException
import kotlinx.coroutines.launch

@Composable
fun SectionGoogle(app: OmniContactsApp, acces: PorteeGoogleFfi = PorteeGoogleFfi.CONTACTS) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var adresse by remember { mutableStateOf("") }
    var client by remember { mutableStateOf(app.configurations.clientGoogle.orEmpty()) }
    // Jamais dans l'état sauvegardé, qui sort du processus.
    var secret by remember { mutableStateOf("") }
    var retour by remember { mutableStateOf("") }
    var refus by remember { mutableStateOf<String?>(null) }
    val connexion = app.connexionGoogle

    fun autoriser() = portee.launch {
        refus = try {
            val page = horsInterface {
                app.configurations.clientGoogle = client.trim()
                connexion.demander(adresse.trim(), ClientGoogleFfi(client.trim(), secret.trim().ifEmpty { null }), acces)
            }
            secret = ""
            ouvrirAdresse(contexte, page)
        } catch (erreur: ErreurFfi) {
            erreur.message
        } catch (erreur: GeneralSecurityException) {
            "Coffre indisponible (${erreur.javaClass.simpleName})"
        } catch (_: IOException) {
            "Le téléphone n'a pas pu ouvrir l'adresse de retour"
        }
    }

    TitreBloc(if (acces == PorteeGoogleFfi.CONTACTS) "Ajouter ou reconnecter un compte Google" else "Votre compte")
    Aide(
        "Il faut un client OAuth « Application de bureau », créé dans votre console Google Cloud. " +
            "Google affichera « application non vérifiée » : c'est la vôtre.",
    )
    Bloc {
        ChampBloc(adresse, "Adresse du compte (…@gmail.com)", clavier = ADRESSE) { adresse = it }
        Filet()
        ChampBloc(client, "Identifiant client (….apps.googleusercontent.com)", clavier = ADRESSE) { client = it }
    }
    ChampMotDePasse(secret, "Code secret du client") { secret = it }
    Bloc {
        (refus ?: connexion.message)?.let { Refus(it) }
        if (adresse.isNotBlank() && client.isNotBlank()) {
            LigneAction("Autoriser dans le navigateur", Icones.Lien) { autoriser() }
        }
    }
    if (connexion.enAttente) {
        Aide("Une fois l'accès accepté, revenez ici. Si le navigateur affiche une page introuvable, copiez son adresse et collez-la ci-dessous.")
        Bloc {
            ChampBloc(retour, "Adresse affichée (http://127.0.0.1…)", clavier = ADRESSE) { retour = it }
            if (retour.isNotBlank()) {
                Filet()
                LigneAction("Terminer avec cette adresse", Icones.Lien) {
                    portee.launch {
                        refus = null
                        horsInterface { connexion.coller(retour) }
                        retour = ""
                    }
                }
            }
        }
    }
}

/** Adresse ou identifiant : à la lettre. */
private val ADRESSE = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Email)
