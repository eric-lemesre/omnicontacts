// Écran « Corbeille » : contacts supprimés depuis moins de trente jours, à
// restaurer ou à effacer pour de bon.
// [impl->req~corbeille-de-trente-jours~1]
// [impl->req~restauration-d-une-fiche~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.FicheSupprimeeFfi
import fr.lemesre.omnicontacts.compte.Compte
import kotlinx.coroutines.launch

private const val JOUR = 24 * 60 * 60 * 1000L

/** Temps restant avant l'effacement, en jours entamés. */
fun resteEnCorbeille(expireLe: Long, maintenant: Long): String {
    val jours = (expireLe - maintenant + JOUR - 1) / JOUR
    return if (jours <= 1) "Effacé dans moins d'un jour" else "Effacé dans $jours jours"
}

@Composable
fun EcranCorbeille(app: OmniContactsApp, retour: () -> Unit) {
    var fiches by remember { mutableStateOf<List<FicheSupprimeeFfi>?>(null) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var choisie by rememberSaveable { mutableStateOf<String?>(null) }
    var vider by rememberSaveable { mutableStateOf(false) }
    val portee = rememberCoroutineScope()

    fun agir(fait: String?, action: () -> Unit) {
        portee.launch {
            message = try {
                horsInterface(action)
                fait
            } catch (erreur: ErreurFfi) {
                erreur.message
            }
            fiches = horsInterface { app.coeur.corbeille() }
        }
    }
    LaunchedEffect(app.synchronisations) {
        try {
            fiches = horsInterface { app.coeur.corbeille() }
        } catch (erreur: ErreurFfi) {
            message = erreur.message
        }
    }

    Cadre(titre = "Corbeille", retour = retour, panneau = false) {
        val lues = fiches ?: return@Cadre
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                Text(
                    message ?: if (lues.isEmpty()) {
                        "La corbeille est vide. Un contact supprimé y reste trente jours."
                    } else {
                        "Touchez un contact pour le restaurer."
                    },
                    Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 15.sp,
                )
            }
            itemsIndexed(lues, key = { _, fiche -> fiche.id }) { rang, fiche ->
                LigneContact(
                    fiche.id,
                    fiche.nom,
                    precision = resteEnCorbeille(fiche.expireLe, System.currentTimeMillis()),
                    filet = rang < lues.lastIndex,
                ) { choisie = fiche.id }
            }
            if (lues.isNotEmpty()) item { BoutonPilule("Vider la corbeille") { vider = true } }
        }
    }

    fiches?.firstOrNull { it.id == choisie }?.let { fiche ->
        AlertDialog(
            onDismissRequest = { choisie = null },
            title = { Text(fiche.nom) },
            text = {
                Text(
                    "Le contact revient avec ses groupes et ses relations. S'il a déjà été supprimé d'une source où " +
                        "l'application peut écrire, il y sera recréé à la prochaine synchronisation.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    choisie = null
                    agir("« ${fiche.nom} » restauré") {
                        app.coeur.restaurerFiche(fiche.id)
                        Compte.synchroniser()
                    }
                }) { Text("Restaurer") }
            },
            dismissButton = {
                TextButton(onClick = {
                    choisie = null
                    agir("« ${fiche.nom} » effacé") { app.coeur.effacerFiche(fiche.id) }
                }) { Text("Effacer définitivement", color = MaterialTheme.colorScheme.error) }
            },
        )
    }
    if (vider) {
        Confirmation(
            "Vider la corbeille ?",
            "Ces contacts seront effacés définitivement de ce téléphone.",
            "Vider",
            onFermer = { vider = false },
        ) { agir(null) { app.coeur.viderCorbeille() } }
    }
}
