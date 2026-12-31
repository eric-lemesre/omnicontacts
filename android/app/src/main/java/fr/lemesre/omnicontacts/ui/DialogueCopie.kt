// Copie de plusieurs contacts dans un autre compte, en une fois : depuis la
// sélection de la liste, ou depuis un compte qui n'envoie rien.
// [impl->req~copie-en-masse~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.DestinationFfi
import fr.lemesre.omnicontacts.compte.Compte
import kotlinx.coroutines.launch

private fun contacts(nombre: UInt) = if (nombre == 1u) "1 contact" else "$nombre contacts"

/** Ce que la copie ferait dans cette destination. */
fun effetDeLaCopie(destination: DestinationFfi): String = when {
    destination.aAjouter == 0u -> "Tous y sont déjà"
    destination.presentes == 0u -> "${contacts(destination.aAjouter)} à ajouter"
    else -> "${contacts(destination.aAjouter)} à ajouter, ${destination.presentes} déjà présent" + if (destination.presentes > 1u) "s" else ""
}

/** Choix du compte, puis copie des [fiches] qui n'y sont pas ; [onFait] reçoit ce qu'il faut en dire. */
@Composable
fun DialogueCopie(app: OmniContactsApp, fiches: List<String>, onFermer: () -> Unit, onFait: (String) -> Unit) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var destinations by remember { mutableStateOf<List<DestinationFfi>?>(null) }
    var choisie by remember { mutableStateOf<String?>(null) }
    var enCours by remember { mutableStateOf(false) }
    LaunchedEffect(fiches) {
        essayer(contexte) { destinations = app.coeur.destinationsDeCopie(fiches) }
        choisie = destinations.orEmpty().filter { it.aAjouter > 0u }.singleOrNull()?.sourceId
    }
    val lues = destinations ?: return
    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text("Copier dans un compte") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (lues.isEmpty()) {
                    Text("Aucun compte ne reçoit vos modifications. Dans « Sources », réglez le compte voulu et activez l'envoi, puis revenez.")
                } else {
                    lues.forEach { destination ->
                        LigneOption("${destination.nom}\n${effetDeLaCopie(destination)}", destination.sourceId == choisie) { choisie = destination.sourceId }
                    }
                    Aide("Les contacts y seront créés à la prochaine synchronisation. Ils restent aussi où ils sont.")
                }
            }
        },
        confirmButton = {
            val voulue = lues.firstOrNull { it.sourceId == choisie && it.aAjouter > 0u }
            if (lues.isNotEmpty()) {
                TextButton(
                    enabled = voulue != null && !enCours,
                    onClick = {
                        val source = voulue ?: return@TextButton
                        enCours = true
                        portee.launch {
                            var ajoutes: UInt? = null
                            essayer(contexte) { ajoutes = app.coeur.copierVersLaSource(fiches, source.sourceId) }
                            enCours = false
                            ajoutes?.let {
                                Compte.synchroniser()
                                onFait("${contacts(it)} en route vers « ${source.nom} »")
                            }
                        }
                    },
                ) { Text("Copier") }
            }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text(if (lues.isEmpty()) "Fermer" else "Annuler") } },
    )
}
