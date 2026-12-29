// Champs d'un compte : déclarés comme tels au système, pour qu'un
// gestionnaire de mots de passe remplisse ceux-là et eux seuls ; ni
// correction ni majuscule automatiques, qui altéreraient l'identifiant.
// [impl->req~decouverte-du-carnet~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation

@Composable
fun ChampIdentifiant(valeur: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        valeur,
        onChange,
        label = { Text("Identifiant") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Email),
        modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.Username },
    )
}

@Composable
fun ChampMotDePasse(valeur: String, libelle: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        valeur,
        onChange,
        label = { Text(libelle) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.Password },
    )
}
