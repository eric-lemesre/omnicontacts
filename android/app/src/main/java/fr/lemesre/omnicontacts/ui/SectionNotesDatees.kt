// Section « Notes datées » d'une fiche : ce dont on a parlé, et quand. Ces notes
// ne quittent pas l'application : aucun compte ne les reçoit.
// [impl->req~notes-datees~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.NoteDateeFfi
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Rang d'une note qui n'existe pas encore. */
private const val NOUVELLE = -1

fun jourLisible(jour: Long): String = DateChoisie.depuis(LocalDate.ofEpochDay(jour).toString()).lisible

/** Les [notes], celle de ce [rang] remplacée par [note], ou retirée si [note] est null ; un rang absent l'ajoute. */
fun notesApres(notes: List<NoteDateeFfi>, rang: Int, note: NoteDateeFfi?): List<NoteDateeFfi> =
    notes.filterIndexed { place, _ -> place != rang } + listOfNotNull(note)

@Composable
fun SectionNotesDatees(app: OmniContactsApp, id: String) {
    var notes by remember(id) { mutableStateOf(emptyList<NoteDateeFfi>()) }
    var ouverte by rememberSaveable(id) { mutableStateOf<Int?>(null) }
    var refus by remember(id) { mutableStateOf<String?>(null) }
    val portee = rememberCoroutineScope()
    suspend fun charger() {
        try {
            notes = horsInterface { app.coeur.notesDatees(id) }
        } catch (erreur: ErreurFfi) {
            refus = erreur.message
        }
    }
    LaunchedEffect(id, app.synchronisations) { charger() }

    TitreBloc("Notes datées")
    Bloc {
        notes.forEachIndexed { rang, note ->
            Column(
                Modifier.fillMaxWidth().clickable(onClickLabel = "Modifier", role = Role.Button) { ouverte = rang }
                    .padding(horizontal = MARGE_CONTENU, vertical = 12.dp),
            ) {
                Text(jourLisible(note.jour), fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(note.texte, fontSize = 18.sp)
            }
            Filet()
        }
        LigneAction("Ajouter une note datée", Icones.Ajouter) { ouverte = NOUVELLE }
    }
    refus?.let { Refus(it) }

    ouverte?.let { rang ->
        fun enregistrer(note: NoteDateeFfi?) {
            ouverte = null
            portee.launch {
                refus = try {
                    horsInterface { app.coeur.definirNotesDatees(id, notesApres(notes, rang, note)) }
                    null
                } catch (erreur: ErreurFfi) {
                    erreur.message
                }
                charger()
            }
        }
        DialogueNote(notes.getOrNull(rang), onAnnuler = { ouverte = null }, onRetirer = { enregistrer(null) }, onEnregistrer = ::enregistrer)
    }
}

@Composable
private fun DialogueNote(initiale: NoteDateeFfi?, onAnnuler: () -> Unit, onRetirer: () -> Unit, onEnregistrer: (NoteDateeFfi) -> Unit) {
    var texte by rememberSaveable { mutableStateOf(initiale?.texte.orEmpty()) }
    var jour by rememberSaveable { mutableStateOf(initiale?.jour ?: LocalDate.now().toEpochDay()) }
    var choixDuJour by rememberSaveable { mutableStateOf(false) }
    DialogueSaisie(
        onDismissRequest = onAnnuler,
        title = { Text(if (initiale == null) "Nouvelle note" else "Note") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { choixDuJour = true }) { Text(jourLisible(jour)) }
                OutlinedTextField(
                    texte,
                    { texte = it },
                    Modifier.fillMaxWidth(),
                    label = { Text("Note") },
                    minLines = 3,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                Text(
                    "Cette note reste dans l'application et ses sauvegardes : aucun compte ne la reçoit.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(enabled = texte.isNotBlank(), onClick = { onEnregistrer(NoteDateeFfi(jour, texte)) }) { Text("Enregistrer") }
        },
        dismissButton = {
            if (initiale != null) TextButton(onClick = onRetirer) { Text("Supprimer", color = MaterialTheme.colorScheme.error) }
            TextButton(onClick = onAnnuler) { Text("Annuler") }
        },
    )
    if (choixDuJour) {
        DialogueRoues(LocalDate.ofEpochDay(jour).toString(), onAnnuler = { choixDuJour = false }) { date ->
            choixDuJour = false
            // Sans année, une note ne se situe pas : celle d'aujourd'hui.
            jour = (if (date.avecAnnee) date else date.copy(annee = LocalDate.now().year, avecAnnee = true).ajustee())
                .let { LocalDate.of(it.annee, it.mois, it.jour).toEpochDay() }
        }
    }
}
