// Réglage des rappels : interrupteur général, personnes concernées, heure et
// avance ; et l'exception d'une fiche.
// [impl->req~rappels-d-anniversaire~1]
// [impl->req~exception-de-rappel~1]
// [impl->req~personnes-rappelees-au-choix~1]
package fr.lemesre.omnicontacts.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import fr.lemesre.omnicontacts.coeur.PorteeRappelsFfi
import fr.lemesre.omnicontacts.coeur.RappelFfi
import fr.lemesre.omnicontacts.rappels.Rappels
import fr.lemesre.omnicontacts.rappels.ReglageRappels
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.launch

private fun libelle(portee: PorteeRappelsFfi) = when (portee) {
    PorteeRappelsFfi.TOUS -> "Tout le monde"
    PorteeRappelsFfi.CHOISIS -> "Selon mes choix"
}

private fun libelle(rappel: RappelFfi) = when (rappel) {
    RappelFfi.SUIVRE -> "Selon le réglage général"
    RappelFfi.TOUJOURS -> "Toujours rappeler"
    RappelFfi.JAMAIS -> "Ne jamais rappeler"
}

private fun lisible(heure: LocalTime) = "%d h %02d".format(heure.hour, heure.minute)

/** Appel au cœur dont le refus se dit au lieu d'arrêter l'application. */
suspend fun essayer(contexte: Context, appel: () -> Unit) = try {
    horsInterface(appel)
} catch (erreur: ErreurFfi) {
    Toast.makeText(contexte, erreur.message, Toast.LENGTH_LONG).show()
}

@Composable
fun EcranRappels(app: OmniContactsApp, retour: () -> Unit) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var reglage by remember { mutableStateOf(app.rappels) }
    var autorise by remember { mutableStateOf(Rappels.autorises(contexte)) }
    var signes by remember { mutableStateOf(app.signes) }
    var choixHeure by rememberSaveable { mutableStateOf(false) }
    var choixAvance by rememberSaveable { mutableStateOf(false) }
    var choixPersonnes by rememberSaveable { mutableStateOf(false) }
    var groupes by remember { mutableStateOf(emptyList<String>()) }
    var rappelees by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) { groupes = horsInterface { app.coeur.groupes() } }
    LaunchedEffect(reglage, choixPersonnes) {
        rappelees = horsInterface { app.coeur.datesRappelees(LocalDate.now().toEpochDay(), reglage.regle) }.distinctBy { it.ficheId }.size
    }
    // L'autorisation a pu changer dans les réglages du téléphone.
    LifecycleResumeEffect(Unit) {
        autorise = Rappels.autorises(contexte)
        onPauseOrDispose {}
    }
    fun regler(voulu: ReglageRappels) {
        reglage = voulu
        portee.launch { essayer(contexte) { app.reglerRappels(voulu) } }
    }
    val demande = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        autorise = Rappels.autorises(contexte)
        if (autorise) regler(reglage)
    }

    Cadre(titre = "Rappels d'anniversaire", retour = retour, panneau = false) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Bloc {
                LigneInterrupteur("Me rappeler les anniversaires", reglage.actif) {
                    regler(reglage.copy(actif = it))
                    if (it && !autorise) demande.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                if (reglage.actif && !autorise) {
                    Filet()
                    LigneReglage("Notifications refusées", "Aucun rappel ne s'affichera. Toucher pour les autoriser.") {
                        contexte.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, contexte.packageName),
                        )
                    }
                }
            }
            if (reglage.actif) {
                BlocChoix("Qui", PorteeRappelsFfi.entries, reglage.portee, ::libelle) { regler(reglage.copy(portee = it)) }
                if (reglage.portee == PorteeRappelsFfi.CHOISIS) ChoixPersonnes(reglage, groupes, ::regler)
                Bloc { LigneReglage("Personnes, une par une", personnes(rappelees)) { choixPersonnes = true } }
                TitreBloc("Quand")
                Bloc {
                    LigneReglage("Heure", lisible(reglage.heure)) { choixHeure = true }
                    Filet()
                    LigneReglage("Prévenir aussi à l'avance", avance(reglage.avance)) { choixAvance = true }
                    if (reglage.avance > 1) {
                        Filet()
                        LigneInterrupteur("Chaque jour jusqu'à la date", reglage.chaqueJour) { regler(reglage.copy(chaqueJour = it)) }
                    }
                }
                TitreBloc("Quoi")
                Bloc {
                    LigneInterrupteur("Aussi les fêtes, mariages et autres dates", reglage.toutesDates) {
                        regler(reglage.copy(toutesDates = it))
                    }
                }
            }
            // [impl->req~signes-de-naissance~1]
            TitreBloc("Sur les fiches et dans « À venir »")
            Bloc {
                LigneInterrupteur("Signes astrologique et chinois", signes) {
                    signes = it
                    app.signes = it
                }
            }
            Text(
                "Une seule notification par jour, à l'heure choisie ou dans l'heure qui suit. Une personne ajoutée ou " +
                    "enlevée une par une, ici ou sur sa fiche, le reste quand ce réglage change. Rien n'est écrit dans votre agenda.",
                Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 15.sp,
            )
        }
    }
    if (choixPersonnes) EcranPersonnesRappelees(app, reglage) { choixPersonnes = false }
    if (choixHeure) {
        DialogueHeure(reglage.heure, onFermer = { choixHeure = false }) { regler(reglage.copy(heure = it)) }
    }
    if (choixAvance) {
        DialogueAvance(reglage.avance, onFermer = { choixAvance = false }) { regler(reglage.copy(avance = it)) }
    }
}

private fun avance(jours: Int) = when (jours) {
    0 -> "Non, seulement le jour même"
    1 -> "La veille"
    else -> "$jours jours avant"
}

@Composable
fun LigneInterrupteur(titre: String, actif: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).toggleable(actif, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = MARGE_CONTENU),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(titre, Modifier.weight(1f).padding(end = 12.dp), fontSize = 18.sp)
        Switch(actif, onCheckedChange = null)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialogueHeure(heure: LocalTime, onFermer: () -> Unit, onChoix: (LocalTime) -> Unit) {
    val etat = rememberTimePickerState(heure.hour, heure.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text("Heure du rappel") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { TimePicker(etat) } },
        confirmButton = {
            TextButton(onClick = {
                onFermer()
                onChoix(LocalTime.of(etat.hour, etat.minute))
            }) { Text("Choisir") }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler") } },
    )
}

@Composable
private fun DialogueAvance(jours: Int, onFermer: () -> Unit, onChoix: (Int) -> Unit) {
    var saisie by rememberSaveable { mutableStateOf("$jours") }
    val lu = saisie.toIntOrNull()?.takeIf { it in 0..ReglageRappels.AVANCE_MAX }
    DialogueSaisie(
        onDismissRequest = onFermer,
        title = { Text("Prévenir à l'avance") },
        text = {
            OutlinedTextField(
                saisie,
                { saisie = it.filter(Char::isDigit).take(3) },
                label = { Text("Jours avant (0 : non)") },
                supportingText = { Text("De 0 à ${ReglageRappels.AVANCE_MAX}") },
                isError = lu == null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
        confirmButton = {
            TextButton(onClick = {
                onFermer()
                lu?.let(onChoix)
            }, enabled = lu != null) { Text("Choisir") }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler") } },
    )
}

/** Exception d'une fiche aux rappels, sous ses dates. */
@Composable
fun LigneRappel(app: OmniContactsApp, fiche: FicheFfi, recharger: suspend () -> Unit) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    val general = if (app.rappels.actif) "" else " (rappels éteints)"
    LigneChoix(
        "Rappel",
        libelle(fiche.rappel) + general,
        RappelFfi.entries.map { choix ->
            libelle(choix) to {
                portee.launch {
                    essayer(contexte) { 
                        app.coeur.reglerRappel(fiche.id, choix)
                        app.relireMarquees()
                    }
                    recharger()
                }
            }
        },
    )
}
