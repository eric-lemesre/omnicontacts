// Identifiants d'une source CardDAV : ressaisie après un changement de mot de
// passe, ou quand la clé du coffre est perdue (ADR-0010).
// [impl->req~synchronisation-directe~1]
package fr.lemesre.unicontacts.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import fr.lemesre.unicontacts.UnicontactsApp
import fr.lemesre.unicontacts.coeur.SourceFfi
import fr.lemesre.unicontacts.sources.ConfigurationsSources
import java.security.GeneralSecurityException
import kotlinx.coroutines.launch

@Composable
fun DialogueIdentifiants(app: UnicontactsApp, source: SourceFfi, onFermer: () -> Unit, onChange: () -> Unit) {
    var utilisateur by remember { mutableStateOf(app.configurations.utilisateur(source.id).orEmpty()) }
    var motDePasse by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    val portee = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text("Identifiants de « ${source.nom} »") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(app.configurations.carnet(source.id).orEmpty(), style = MaterialTheme.typography.bodySmall)
                message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                OutlinedTextField(
                    utilisateur,
                    { utilisateur = it },
                    label = { Text("Identifiant") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    motDePasse,
                    { motDePasse = it },
                    label = { Text("Nouveau mot de passe d'application") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                message = ConfigurationsSources.refusIdentifiants(utilisateur, motDePasse)
                if (message != null) return@TextButton
                portee.launch {
                    try {
                        horsInterface {
                            app.configurations.remplacerIdentifiants(source.id, utilisateur.trim(), motDePasse)
                        }
                        onChange()
                    } catch (erreur: GeneralSecurityException) {
                        message = "Coffre indisponible (${erreur.javaClass.simpleName})"
                    }
                }
            }) { Text("Enregistrer et synchroniser") }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler") } },
    )
}
