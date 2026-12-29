// Retrait d'une source : sort commun des contacts venus d'elle seule,
// exceptions contact par contact, récapitulatif et confirmation. Rien ne
// change avant celle-ci, et le serveur de la source n'est jamais touché.
// [impl->req~retrait-d-une-source~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ApercuRetraitFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.SortFfi
import fr.lemesre.omnicontacts.compte.Compte
import kotlinx.coroutines.launch

/** Gardent les choix à la rotation : ils peuvent porter sur des centaines de contacts. */
private val SORT_GARDE = Saver<SortFfi, String>(save = { codeDe(it) }, restore = { sortDe(it) })
private val EXCEPTIONS_GARDEES = Saver<Map<String, SortFfi>, HashMap<String, String>>(
    save = { HashMap(it.mapValues { (_, sort) -> codeDe(sort) }) },
    restore = { it.mapValues { (_, code) -> sortDe(code) } },
)

@Composable
fun EcranRetrait(app: OmniContactsApp, id: String, nom: String, retour: () -> Unit) {
    var apercu by remember { mutableStateOf<ApercuRetraitFfi?>(null) }
    var commun by rememberSaveable(stateSaver = SORT_GARDE) { mutableStateOf<SortFfi>(SortFfi.Garder) }
    var exceptions by rememberSaveable(stateSaver = EXCEPTIONS_GARDEES) { mutableStateOf(emptyMap<String, SortFfi>()) }
    var recherche by rememberSaveable { mutableStateOf("") }
    var aExcepter by rememberSaveable { mutableStateOf<String?>(null) }
    var aConfirmer by rememberSaveable { mutableStateOf(false) }
    var enCours by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val portee = rememberCoroutineScope()

    LaunchedEffect(app.synchronisations) {
        try {
            apercu = horsInterface {
                val lu = app.coeur.apercuRetrait(id)
                // Créer un contact chez Google n'a pas été éprouvé : seul un
                // carnet CardDAV s'offre à l'arrivée (D-2026-12-02).
                lu.copy(arrivees = lu.arrivees.filter { app.configurations.utilisateur(it.id) != null })
            }
        } catch (erreur: ErreurFfi) {
            message = erreur.message
        }
    }

    val lu = apercu
    val possibles = listOf(SortFfi.Garder, SortFfi.Retirer) + lu?.arrivees.orEmpty().map { SortFfi.Affecter(it.id) }
    val contacts = lu?.contacts.orEmpty()
    val arrivees = lu?.arrivees.orEmpty()

    Cadre(
        titre = "Retirer « $nom »",
        retour = retour,
        barre = {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(onClick = { aConfirmer = true }, enabled = lu != null && !enCours) { Text("Vérifier et retirer…") }
            }
        },
    ) {
        LazyColumn(Modifier.fillMaxSize()) {
            if (contacts.isNotEmpty()) {
                item(key = "commun") {
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        Text(
                            "${contacts.size} contact(s) ne viennent que de cette source. Que deviennent-ils ?",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        possibles.forEach { sort ->
                            LigneSort(libelle(sort, arrivees), sort == commun) { commun = sort }
                        }
                        HorizontalDivider()
                        Text("Exceptions", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Touchez un contact pour lui donner un autre sort.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedTextField(
                            recherche,
                            { recherche = it },
                            label = { Text("Rechercher un contact") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            } else if (lu != null) {
                item(key = "aucun") {
                    Text("Aucun contact ne vient que de cette source.", Modifier.padding(16.dp))
                }
            }
            items(contacts.filter { it.nom.contains(recherche.trim(), ignoreCase = true) }, key = { it.id }) { contact ->
                Column(
                    Modifier.fillMaxWidth().clickable { aExcepter = contact.id }.heightIn(min = 48.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(contact.nom)
                    exceptions[contact.id]?.let {
                        Text(
                            "Exception : ${libelle(it, arrivees)}",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }

    contacts.firstOrNull { it.id == aExcepter }?.let { contact ->
        val choisir: (SortFfi?) -> Unit = { sort ->
            exceptions = if (sort == null) exceptions - contact.id else exceptions + (contact.id to sort)
            aExcepter = null
        }
        AlertDialog(
            onDismissRequest = { aExcepter = null },
            title = { Text(contact.nom) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    LigneSort("Comme les autres", exceptions[contact.id] == null) { choisir(null) }
                    possibles.forEach { sort ->
                        LigneSort(libelle(sort, arrivees), exceptions[contact.id] == sort) { choisir(sort) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { aExcepter = null }) { Text("Fermer") } },
        )
    }

    if (aConfirmer && lu != null) {
        val sorts = sorts(contacts, commun, exceptions)
        AlertDialog(
            onDismissRequest = { aConfirmer = false },
            title = { Text("Retirer « $nom » ?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    recapitulatif(contacts, sorts, arrivees).forEach { Text("• $it") }
                    if (lu.partages > 0u) Text("• Aussi dans une autre source, ils y restent : ${lu.partages}")
                    if (lu.decisions > 0u) Text("• Décisions en attente abandonnées : ${lu.decisions}")
                    Text("Rien n'est supprimé sur « $nom ».", Modifier.padding(top = 12.dp))
                    if (sorts.values.any { it == SortFfi.Retirer }) {
                        Text("Pour les contacts retirés, les modifications pas encore envoyées sont perdues.")
                    }
                    if (sorts.values.any { it == SortFfi.Garder }) {
                        Text("Les contacts gardés perdent leur photo, qu'OmniContacts ne conserve que pour leur source.")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    aConfirmer = false
                    enCours = true
                    portee.launch {
                        try {
                            horsInterface {
                                app.coeur.retirerSource(id, sorts)
                                app.configurations.oublier(id)
                            }
                            app.echecs.remove(nom)
                            // Publie le retrait dans les contacts, et crée les
                            // contacts affectés dans leur nouvelle source.
                            Compte.synchroniser()
                            retour()
                        } catch (erreur: ErreurFfi) {
                            message = erreur.message
                            enCours = false
                        }
                    }
                }) { Text("Retirer") }
            },
            dismissButton = { TextButton(onClick = { aConfirmer = false }) { Text("Annuler") } },
        )
    }
}

@Composable
private fun LigneSort(nom: String, choisi: Boolean, onChoix: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = choisi, role = Role.RadioButton, onClick = onChoix),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = choisi, onClick = null, modifier = Modifier.padding(12.dp))
        Text(nom)
    }
}
