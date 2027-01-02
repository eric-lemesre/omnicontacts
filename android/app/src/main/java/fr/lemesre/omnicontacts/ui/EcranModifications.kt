// Écran « Modifications récentes » : ce qui a changé depuis trente jours, dans
// tous les contacts ou dans un seul, et l'annulation d'une modification.
// [impl->req~modifications-recentes~1]
// [impl->req~annuler-une-modification~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ChampModifieFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.ModificationFfi
import fr.lemesre.omnicontacts.compte.Compte
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private fun quand(le: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.FRENCH).format(Date(le))

/** Un changement en deux lignes : ce que le champ portait, ce qu'il porte ensuite. */
fun changementLisible(champ: ChampModifieFfi): String {
    fun dire(valeurs: List<String>) = valeurs.joinToString(", ") { valeurLisible(champ.champ, it) }.ifBlank { "vide" }
    return "${nomCourt(champ.champ)}\nAvant : ${dire(champ.avant)}\nAprès : ${dire(champ.apres)}"
}

/** Champs touchés, en une ligne. */
fun champsTouches(modification: ModificationFfi): String = modification.champs.joinToString(", ") { nomCourt(it.champ) }

@Composable
fun EcranModifications(app: OmniContactsApp, id: String?, retour: () -> Unit) {
    var lues by remember { mutableStateOf<List<ModificationFfi>?>(null) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var choisie by rememberSaveable { mutableStateOf<Long?>(null) }
    val portee = rememberCoroutineScope()
    suspend fun charger() {
        try {
            lues = horsInterface { app.coeur.modifications(id) }
        } catch (erreur: ErreurFfi) {
            message = erreur.message
        }
    }
    LaunchedEffect(app.synchronisations) { charger() }

    Cadre(titre = "Modifications récentes", retour = retour, panneau = false) {
        val modifications = lues
        if (modifications == null) {
            message?.let { Refus(it) }
            return@Cadre
        }
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                Aide(
                    message ?: if (modifications.isEmpty()) {
                        "Aucune modification depuis trente jours. Les relations et les groupes se corrigent sur leur propre écran."
                    } else {
                        "Touchez une modification pour la voir et l'annuler. Elles sont gardées trente jours, sur ce téléphone."
                    },
                )
            }
            itemsIndexed(modifications, key = { _, m -> m.numero }) { rang, m ->
                LigneContact(m.fiche, m.nom, precision = "${quand(m.le)} · ${champsTouches(m)}", filet = rang < modifications.lastIndex) {
                    choisie = m.numero
                }
            }
        }
    }

    lues?.firstOrNull { it.numero == choisie }?.let { m ->
        AlertDialog(
            onDismissRequest = { choisie = null },
            title = { Text(m.nom) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(quand(m.le))
                    m.champs.forEach { Text(changementLisible(it)) }
                    Text("Annuler rend à ces champs leur valeur d'avant, même s'ils ont encore changé depuis, et l'envoie aux comptes qui reçoivent ce contact.")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    choisie = null
                    portee.launch {
                        message = try {
                            horsInterface { app.coeur.annulerModification(m.numero) }
                            Compte.synchroniser()
                            "Modification annulée pour « ${m.nom} »."
                        } catch (erreur: ErreurFfi) {
                            erreur.message
                        }
                        charger()
                    }
                }) { Text("Annuler la modification") }
            },
            dismissButton = { TextButton(onClick = { choisie = null }) { Text("Fermer") } },
        )
    }
}
