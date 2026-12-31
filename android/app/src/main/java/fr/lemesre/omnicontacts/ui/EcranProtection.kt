// Écran « Protection » et écran montré tant que l'application est verrouillée.
// [impl->req~verrouillage~1]
// [impl->req~captures-interdites~1]
package fr.lemesre.omnicontacts.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.protection.Protection
import fr.lemesre.omnicontacts.protection.ReglageProtection

@Composable
fun EcranProtection(app: OmniContactsApp, retour: () -> Unit) {
    val activite = LocalActivity.current ?: return
    var reglage by remember { mutableStateOf(app.protection) }
    val possible = remember { Protection.possible(activite) }
    fun regler(voulu: ReglageProtection) {
        reglage = voulu
        app.protection = voulu
        Protection.appliquer(activite, voulu)
    }
    Cadre(titre = "Protection", retour = retour, panneau = false) {
        Column {
            Bloc {
                LigneCase("Verrouiller l'application", reglage.verrou) { voulu ->
                    when {
                        !voulu -> regler(reglage.copy(verrou = false))
                        // Éprouvé avant d'être activé.
                        possible -> Protection.verifier(activite, "Verrouiller OmniContacts") { regler(reglage.copy(verrou = true)) }
                    }
                }
            }
            Aide(
                if (possible) {
                    "L'empreinte, le visage ou le code du téléphone est demandé à l'ouverture, et après une minute d'absence."
                } else {
                    "Choisissez d'abord un code ou une empreinte dans les réglages du téléphone."
                },
            )
            Bloc { LigneCase("Interdire les captures d'écran", reglage.sansCapture) { regler(reglage.copy(sansCapture = it)) } }
            Aide(
                "Ces réglages protègent cette application seulement. Vos contacts restent lisibles par les applications du téléphone " +
                    "que vous y avez autorisées, et les rappels et widgets montrent toujours des noms.",
            )
        }
    }
}

/** Tient lieu de tous les écrans ; la vérification s'ouvre d'elle-même, puis par le bouton. */
@Composable
fun EcranVerrouille(onOuvrir: () -> Unit) {
    val activite = LocalActivity.current ?: return
    val cycle = LocalLifecycleOwner.current.lifecycle
    val demander = { Protection.verifier(activite, "Ouvrir OmniContacts", onOuvrir) }
    // Une seule fois : la page du code met l'écran en pause, et redemander à
    // chaque reprise empêcherait d'y renoncer.
    LaunchedEffect(Unit) { cycle.withResumed { demander() } }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), Arrangement.Center, Alignment.CenterHorizontally) {
        Text("OmniContacts est verrouillé", color = MaterialTheme.colorScheme.onBackground, fontSize = 20.sp)
        BoutonPilule("Déverrouiller", demander)
    }
}
