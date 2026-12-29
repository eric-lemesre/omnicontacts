// Sources : liste, réglages, synchronisation à la demande, et import des
// contacts du téléphone, carte SIM en lecture seule, compte Google.
// [impl->req~synchronisation-directe~1]
// [impl->req~source-sim-lecture-seule~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.SourceFfi
import fr.lemesre.omnicontacts.compte.Compte
import fr.lemesre.omnicontacts.stockage.CompteTelephone
import fr.lemesre.omnicontacts.stockage.ComptesTelephone
import kotlinx.coroutines.launch

@Composable
fun EcranSources(app: OmniContactsApp, ouvrir: (Ecran) -> Unit, retour: () -> Unit) {
    var sources by remember { mutableStateOf(emptyList<SourceFfi>()) }
    var aRegler by remember { mutableStateOf<SourceFfi?>(null) }
    var aReconnecter by remember { mutableStateOf<SourceFfi?>(null) }

    var ecartes by remember { mutableStateOf(emptyList<CompteTelephone>()) }
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()

    suspend fun charger() {
        sources = horsInterface { app.coeur.sources() }
        ecartes = horsInterface {
            try {
                ComptesTelephone(contexte.applicationContext).lister().filter(app.configurations::ecarte)
            } catch (_: SecurityException) {
                emptyList()
            }
        }
    }

    fun reprendre(compte: CompteTelephone) {
        portee.launch {
            try {
                horsInterface { app.configurations.reprendre(compte, app.coeur.ajouterSourceImport(compte.libelle)) }
                Compte.synchroniser()
            } catch (erreur: ErreurFfi) {
                app.signaler(compte.libelle, erreur.message.orEmpty())
            }
            charger()
        }
    }
    LaunchedEffect(app.synchronisations) { charger() }

    Cadre(
        titre = "Sources",
        retour = retour,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            sources.forEach { source ->
                Column {
                    Text(source.nom, style = MaterialTheme.typography.titleMedium)
                    val origine = app.configurations.carnet(source.id)
                        ?: if (app.configurations.lueSurLeTelephone(source.id)) {
                            "Lue sur ce téléphone, sans jamais y écrire"
                        } else {
                            "(sans paramètres de connexion)"
                        }
                    Text(origine, style = MaterialTheme.typography.bodySmall)
                    // Les sources d'import (téléphone, SIM) restent en lecture
                    // seule (ADR-0015, ADR-0016) : rien à y régler.
                    val reglable = app.configurations.carnet(source.id) != null
                    if (reglable) Text(resume(source), style = MaterialTheme.typography.bodySmall)
                    Row {
                        if (reglable) TextButton(onClick = { aRegler = source }) { Text("Régler") }
                        if (app.configurations.utilisateur(source.id) != null) {
                            TextButton(onClick = { aReconnecter = source }) { Text("Identifiants") }
                        }
                        TextButton(onClick = { ouvrir(Ecran.Retrait(source.id, source.nom)) }) { Text("Retirer…") }
                    }
                    app.echecs[source.nom]?.let {
                        Text("Dernier échec : $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
                HorizontalDivider()
            }
            // [impl->req~comptes-du-telephone~1]
            ecartes.forEach { compte ->
                Column {
                    Text(compte.libelle, style = MaterialTheme.typography.titleMedium)
                    Text("Présent sur ce téléphone, non repris", style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { reprendre(compte) }) { Text("Reprendre ses contacts") }
                }
                HorizontalDivider()
            }
            Button(onClick = { ouvrir(Ecran.AjoutCarnet) }) { Text("Ajouter un carnet…") }
            Button(onClick = { Compte.synchroniser() }, enabled = sources.isNotEmpty()) { Text("Synchroniser maintenant") }
            HorizontalDivider()
            SectionStockageLocal(app) { charger() }
            HorizontalDivider()
            SectionCarteSim(app, configuree = sources.any { it.id == app.configurations.sourceSim }) { charger() }
            HorizontalDivider()
            SectionGoogle(app)
        }
    }

    aReconnecter?.let { source ->
        DialogueIdentifiants(app, source, onFermer = { aReconnecter = null }) {
            aReconnecter = null
            Compte.synchroniser()
        }
    }
    aRegler?.let { source ->
        DialogueReglages(app, source, onFermer = { aRegler = null }) {
            aRegler = null
            charger()
        }
    }
}
