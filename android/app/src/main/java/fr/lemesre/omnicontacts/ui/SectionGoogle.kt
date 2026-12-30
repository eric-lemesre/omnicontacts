// Ajout ou réautorisation d'un compte Google (ADR-0017) : adresse et
// identifiant client OAuth de l'utilisateur, puis page d'autorisation de
// Google ouverte dans le navigateur ; le retour arrive dans RetourGoogle.
// [impl->req~source-google~1]
package fr.lemesre.omnicontacts.ui

import android.content.ActivityNotFoundException
import android.content.Intent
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
import androidx.core.net.toUri
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import java.security.GeneralSecurityException
import kotlinx.coroutines.launch

@Composable
fun SectionGoogle(app: OmniContactsApp) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var adresse by remember { mutableStateOf("") }
    var client by remember { mutableStateOf(app.configurations.clientGoogle.orEmpty()) }
    var message by remember { mutableStateOf<String?>(null) }

    TitreBloc("Ajouter ou reconnecter un compte Google")
    Aide(
        "L'identifiant client est celui du client OAuth « Android » que vous avez créé dans la console " +
            "Google Cloud. Google affichera « application non vérifiée » : c'est la vôtre.",
    )
    Bloc {
        ChampBloc(adresse, "Adresse du compte (…@gmail.com)", clavier = ADRESSE) { adresse = it }
        Filet()
        ChampBloc(client, "Identifiant client OAuth (….apps.googleusercontent.com)", clavier = ADRESSE) { client = it }
        message?.let { Refus(it) }
        if (adresse.isNotBlank() && client.isNotBlank()) {
            Filet()
            LigneAction("Autoriser dans le navigateur", Icones.Lien) {
                portee.launch {
                    message = try {
                        val demande = horsInterface {
                            val demande = app.coeur.googleDemande(client.trim(), adresse.trim())
                            app.configurations.clientGoogle = client.trim()
                            app.configurations.attendreGoogle(demande.etat, adresse.trim(), client.trim(), demande.verificateur)
                            demande
                        }
                        contexte.startActivity(Intent(Intent.ACTION_VIEW, demande.url.toUri()))
                        null
                    } catch (erreur: ErreurFfi) {
                        erreur.message
                    } catch (erreur: GeneralSecurityException) {
                        "Coffre indisponible (${erreur.javaClass.simpleName})"
                    } catch (erreur: ActivityNotFoundException) {
                        "Aucun navigateur pour ouvrir la page d'autorisation"
                    }
                }
            }
        }
    }
}

/** Adresse ou identifiant : à la lettre. */
private val ADRESSE = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Email)
