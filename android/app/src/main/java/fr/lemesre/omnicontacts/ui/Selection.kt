// Choix de plusieurs contacts dans la liste, et ce qu'on fait pour eux.
// [impl->req~ecrire-a-plusieurs~1]
package fr.lemesre.omnicontacts.ui

import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.canaux.Destinataires
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import kotlinx.coroutines.launch
import java.io.Serializable

/** Noms cités dans une phrase avant de compter les autres. */
private const val NOMS_CITES = 3

/** Au-delà, Android peut refuser de transmettre la liste à l'autre application. */
private const val DESTINATAIRES_MAX = 200

/** « Alix, Basile, Chloé et 2 autres ». */
fun citer(noms: List<String>): String {
    val cites = noms.take(NOMS_CITES).map { it.ifBlank { "(sans nom)" } }
    val autres = noms.size - cites.size
    return when {
        autres > 0 -> cites.joinToString(", ") + " et $autres autre" + (if (autres > 1) "s" else "")
        cites.size > 1 -> cites.dropLast(1).joinToString(", ") + " et " + cites.last()
        else -> cites.joinToString()
    }
}

/** Ce qu'il faut savoir avant d'écrire ; null s'il n'y a rien à dire. */
fun avertissement(geste: Geste, destinataires: Destinataires): String? {
    val phrases = buildList {
        if (destinataires.sans.isNotEmpty()) {
            val quoi = if (geste == Geste.COURRIEL) "d'adresse e-mail" else "de numéro"
            add("Pas $quoi pour ${citer(destinataires.sans)}.")
        }
        if (geste == Geste.ECRIRE && destinataires.adresses.size > 1) {
            add("Selon votre application de messages, chacun peut voir les numéros des autres.")
        }
    }
    return phrases.joinToString(" ").ifEmpty { null }
}

private data class Envoi(val geste: Geste, val destinataires: Destinataires, val avertissement: String, val suivies: ArrayList<String>) :
    Serializable

/** Barre d'actions de la sélection. */
@Composable
fun BarreSelection(app: OmniContactsApp, choisis: Set<String>, onFait: () -> Unit) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var attente by rememberSaveable { mutableStateOf<Envoi?>(null) }
    var copie by rememberSaveable { mutableStateOf(false) }

    fun dire(texte: String) = Toast.makeText(contexte, texte, Toast.LENGTH_LONG).show()

    fun ouvrir(geste: Geste, adresses: List<String>, suivies: List<String>) {
        val echec = if (geste == Geste.COURRIEL) {
            Destinataires.ecrireCourriel(contexte, adresses)
        } else {
            Destinataires.ecrireSms(contexte, adresses)
        }
        if (echec == null) {
            suivies.forEach { noterEchange(app, it) }
            onFait()
        } else {
            dire(echec)
        }
    }

    fun ecrire(geste: Geste) {
        portee.launch {
            try {
                val fiches = horsInterface { choisis.map { app.coeur.fiche(it) } }
                val destinataires = Destinataires.de(fiches) { canalDuGeste(it, geste) }
                val avertissement = avertissement(geste, destinataires)
                val suivies = fiches.filter { it.rythme != null && canalDuGeste(it, geste) != null }.map { it.id }
                when {
                    destinataires.adresses.isEmpty() -> dire(geste.manque)
                    destinataires.adresses.size > DESTINATAIRES_MAX -> dire("Choisissez au plus $DESTINATAIRES_MAX destinataires")
                    avertissement == null -> ouvrir(geste, destinataires.adresses, suivies)
                    else -> attente = Envoi(geste, destinataires, avertissement, ArrayList(suivies))
                }
            } catch (erreur: ErreurFfi) {
                dire(erreur.message.orEmpty())
            }
        }
    }

    BarreBasse {
        ActionBasse(Icones.Message, "SMS", actif = choisis.isNotEmpty()) { ecrire(Geste.ECRIRE) }
        ActionBasse(Icones.Email, "E-mail", actif = choisis.isNotEmpty()) { ecrire(Geste.COURRIEL) }
        // [impl->req~copie-en-masse~1]
        ActionBasse(Icones.Ajouter, "Copier", actif = choisis.isNotEmpty()) { copie = true }
    }
    if (copie) {
        DialogueCopie(app, choisis.toList(), onFermer = { copie = false }) {
            copie = false
            dire(it)
            onFait()
        }
    }
    attente?.let { envoi ->
        val nombre = envoi.destinataires.adresses.size
        AlertDialog(
            onDismissRequest = { attente = null },
            title = { Text(if (nombre > 1) "Écrire à $nombre destinataires ?" else "Écrire à un destinataire ?") },
            text = { Text(envoi.avertissement) },
            confirmButton = {
                TextButton(onClick = {
                    attente = null
                    ouvrir(envoi.geste, envoi.destinataires.adresses, envoi.suivies)
                }) { Text("Continuer") }
            },
            dismissButton = { TextButton(onClick = { attente = null }) { Text("Annuler") } },
        )
    }
}
