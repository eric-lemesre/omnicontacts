// Réglages d'une source : direction, autorité générale et par champ,
// traitement des suppressions et des conflits. Le cœur refuse une seconde
// source de référence au même niveau, en nommant celle qui est en place.
// [impl->req~reglages-par-source~1]
// [impl->req~autorite-par-champ~1]
// [impl->req~source-de-reference-unique~2]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ChampFfi
import fr.lemesre.omnicontacts.coeur.ConflitsFfi
import fr.lemesre.omnicontacts.coeur.DirectionFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.SourceFfi
import fr.lemesre.omnicontacts.coeur.SuppressionsFfi
import kotlinx.coroutines.launch

private fun libelle(direction: DirectionFfi): String = when (direction) {
    DirectionFfi.BIDIRECTIONNELLE -> "Dans les deux sens"
    DirectionFfi.LECTURE_SEULE -> "Lecture seule"
    DirectionFfi.ECRITURE_SEULE -> "Écriture seule"
}

private fun libelle(suppressions: SuppressionsFfi): String = when (suppressions) {
    SuppressionsFfi.DEMANDER -> "Demander"
    SuppressionsFfi.PROPAGER -> "Supprimer partout"
    SuppressionsFfi.IGNORER -> "Garder la fiche, la détacher"
}

private fun libelle(conflits: ConflitsFfi): String = when (conflits) {
    ConflitsFfi.DEMANDER -> "Demander"
    ConflitsFfi.AUTORITE_GAGNE -> "Retenir la valeur de qui fait foi"
}

/** Nom court d'un champ, sans la consigne de saisie. */
fun nomCourt(champ: ChampFfi): String = when (champ) {
    ChampFfi.NOM_AFFICHE -> "Nom affiché"
    ChampFfi.NOM_STRUCTURE -> "Nom et prénoms"
    ChampFfi.ORGANISATION -> "Organisation"
    ChampFfi.FONCTION -> "Fonction"
    ChampFfi.NOTE -> "Note"
    ChampFfi.ANNIVERSAIRE -> "Date de naissance"
    ChampFfi.TELEPHONE -> "Téléphone"
    ChampFfi.EMAIL -> "E-mail"
    ChampFfi.ADRESSE -> "Adresse"
    ChampFfi.URL -> "Site web"
    ChampFfi.RELATION -> "Relations"
    ChampFfi.GROUPES -> "Groupes"
    ChampFfi.DATES -> "Dates"
}

/** Réglages d'une source en une ligne. */
fun resume(source: SourceFfi): String = listOfNotNull(
    libelle(source.reglages.direction),
    "source de référence".takeIf { source.reglages.faitFoi },
    source.champsAutorite.takeIf { it.isNotEmpty() }?.joinToString(prefix = "fait foi pour : ") { nomCourt(it) },
).joinToString(" · ")

@Composable
fun DialogueReglages(app: OmniContactsApp, source: SourceFfi, onFermer: () -> Unit, onRegle: suspend () -> Unit) {
    var reglages by remember { mutableStateOf(source.reglages) }
    var champs by remember { mutableStateOf(source.champsAutorite.toSet()) }
    var message by remember { mutableStateOf<String?>(null) }
    val portee = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text("Régler « ${source.nom} »") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Choix("Synchroniser", DirectionFfi.entries, reglages.direction, ::libelle) {
                    reglages = reglages.copy(direction = it)
                }
                Choix("Contact supprimé sur la source", SuppressionsFfi.entries, reglages.suppressions, ::libelle) {
                    reglages = reglages.copy(suppressions = it)
                }
                Choix("Valeurs en conflit", ConflitsFfi.entries, reglages.conflits, ::libelle) {
                    reglages = reglages.copy(conflits = it)
                }
                Text("Autorité", style = MaterialTheme.typography.titleSmall)
                Case("Source de référence, pour tous les champs", reglages.faitFoi) {
                    reglages = reglages.copy(faitFoi = it)
                }
                Text("Fait foi, quelle que soit la source de référence, pour :", style = MaterialTheme.typography.bodySmall)
                ChampFfi.entries.forEach { champ ->
                    Case(nomCourt(champ), champ in champs) { champs = if (it) champs + champ else champs - champ }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                portee.launch {
                    try {
                        horsInterface { app.coeur.reglerSource(source.id, reglages, champs.toList()) }
                        onRegle()
                    } catch (erreur: ErreurFfi) {
                        message = erreur.message
                    }
                }
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler") } },
    )
}

@Composable
private fun <T> Choix(titre: String, valeurs: List<T>, choisie: T, nom: (T) -> String, onChoix: (T) -> Unit) {
    Text(titre, style = MaterialTheme.typography.titleSmall)
    valeurs.forEach { valeur ->
        Row(
            Modifier.fillMaxWidth().selectable(selected = valeur == choisie, role = Role.RadioButton) { onChoix(valeur) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = valeur == choisie, onClick = null, modifier = Modifier.padding(12.dp))
            Text(nom(valeur))
        }
    }
}

@Composable
internal fun Case(nom: String, cochee: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = cochee, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = cochee, onCheckedChange = null, modifier = Modifier.padding(12.dp))
        Text(nom)
    }
}
