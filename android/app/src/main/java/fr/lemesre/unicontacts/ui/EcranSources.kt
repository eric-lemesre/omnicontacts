// Sources : ajout d'un carnet CardDAV (URL, identifiant, mot de passe
// d'application chiffré au coffre), synchronisation à la demande, et import
// des contacts du téléphone, carte SIM en lecture seule, compte Google.
// [impl->req~synchronisation-directe~1]
// [impl->req~ajout-en-lecture-seule~1]
// [impl->req~source-sim-lecture-seule~1]
package fr.lemesre.unicontacts.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import fr.lemesre.unicontacts.UnicontactsApp
import fr.lemesre.unicontacts.coeur.SourceFfi
import fr.lemesre.unicontacts.compte.Compte
import fr.lemesre.unicontacts.sources.ConfigurationsSources
import kotlinx.coroutines.launch

@Composable
fun EcranSources(app: UnicontactsApp, ouvrir: (Ecran) -> Unit, retour: () -> Unit) {
    var sources by remember { mutableStateOf(emptyList<SourceFfi>()) }
    var nom by remember { mutableStateOf("") }
    var carnet by remember { mutableStateOf("") }
    var utilisateur by remember { mutableStateOf("") }
    var motDePasse by remember { mutableStateOf("") }
    var vcard4 by remember { mutableStateOf(false) }
    var lectureSeule by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf<String?>(null) }
    var aRegler by remember { mutableStateOf<SourceFfi?>(null) }
    var aReconnecter by remember { mutableStateOf<SourceFfi?>(null) }
    val portee = rememberCoroutineScope()

    suspend fun charger() {
        sources = horsInterface { app.coeur.sources() }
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
                    Text(app.configurations.carnet(source.id) ?: "(sans paramètres de connexion)", style = MaterialTheme.typography.bodySmall)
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
            Button(onClick = { Compte.synchroniser() }, enabled = sources.isNotEmpty()) { Text("Synchroniser maintenant") }
            HorizontalDivider()
            SectionStockageLocal(app) { charger() }
            HorizontalDivider()
            SectionCarteSim(app, configuree = sources.any { it.id == app.configurations.sourceSim }) { charger() }
            HorizontalDivider()
            SectionGoogle(app)
            HorizontalDivider()

            Text("Ajouter un carnet CardDAV", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(nom, { nom = it }, label = { Text("Nom (Murena, Nextcloud…)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                carnet,
                { carnet = it },
                label = { Text("Adresse du carnet (https://…)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(utilisateur, { utilisateur = it }, label = { Text("Identifiant") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                motDePasse,
                { motDePasse = it },
                label = { Text("Mot de passe d'application") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
            )
            Row {
                Checkbox(checked = vcard4, onCheckedChange = { vcard4 = it })
                Text("Le serveur sert du vCard 4.0", Modifier.padding(top = 12.dp))
            }
            Case("Lecture seule : ne rien modifier sur le serveur", lectureSeule) { lectureSeule = it }
            Text(
                "À garder le temps de vérifier le résultat ; « Régler » permet ensuite de synchroniser dans les deux sens.",
                style = MaterialTheme.typography.bodySmall,
            )
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(onClick = {
                val refus = ConfigurationsSources.refusCarnet(carnet)
                    ?: if (nom.isBlank() || utilisateur.isBlank() || motDePasse.isEmpty()) "Tous les champs sont requis" else null
                if (refus != null) {
                    message = refus
                    return@Button
                }
                portee.launch {
                    val id = horsInterface { app.coeur.ajouterSource(nom.trim(), vcard4, lectureSeule) }
                    horsInterface { app.configurations.enregistrer(id, carnet.trim(), utilisateur.trim(), motDePasse) }
                    nom = ""; carnet = ""; utilisateur = ""; motDePasse = ""; lectureSeule = true; message = null
                    charger()
                    Compte.synchroniser()
                }
            }) { Text("Ajouter et synchroniser") }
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
