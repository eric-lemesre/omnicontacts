// Choix des coordonnées à partager : tout est coché, on retire ce qu'on tait.
// [impl->req~choix-des-champs-partages~1]
package fr.lemesre.unicontacts.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import fr.lemesre.unicontacts.partage.Partageable

/** [onPartager] reçoit les éléments retenus, puis ceux à taire. */
@Composable
fun DialoguePartage(elements: List<Partageable>, onAnnuler: () -> Unit, onPartager: (List<Partageable>, List<Partageable>) -> Unit) {
    // Les libellés tus, et non les rangs : la fiche peut changer sous le dialogue.
    var tus by rememberSaveable { mutableStateOf(emptyList<String>()) }
    AlertDialog(
        onDismissRequest = onAnnuler,
        title = { Text("Partager quoi ?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Le nom est toujours partagé ; la note, les groupes et les relations jamais.", Modifier.padding(bottom = 8.dp))
                elements.forEach { element ->
                    val coche = element.libelle !in tus
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(coche, role = Role.Checkbox) {
                            tus = if (coche) tus + element.libelle else tus - element.libelle
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(coche, onCheckedChange = null)
                        Text(element.libelle, Modifier.padding(start = 12.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val (tues, retenus) = elements.partition { it.libelle in tus }
                onPartager(retenus, tues)
            }) { Text("Partager") }
        },
        dismissButton = { TextButton(onClick = onAnnuler) { Text("Annuler") } },
    )
}
