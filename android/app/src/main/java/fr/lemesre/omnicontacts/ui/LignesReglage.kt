// Lignes des écrans de réglage : une action, ou un choix dans un menu, et la
// confirmation d'un geste qui remplace ou retire.
// [impl->req~presentation-des-contacts~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Ligne qui agit au toucher, avec une précision facultative. */
@Composable
fun LigneReglage(titre: String, precision: String? = null, role: Role = Role.Button, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable(role = role, onClick = onClick).heightIn(min = 60.dp)
            .padding(horizontal = MARGE_CONTENU, vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(titre, fontSize = 18.sp)
        precision?.let { Text(it, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** Ligne qui montre sa valeur et en propose d'autres dans une liste déroulante ; [valeur] nulle : rien de choisi. */
@Composable
fun LigneChoix(titre: String, valeur: String?, entrees: List<Pair<String, () -> Unit>>) {
    var ouvert by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.DropdownList, onClickLabel = "Choisir") { ouvert = true }
                .heightIn(min = 60.dp).padding(horizontal = MARGE_CONTENU, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(titre, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
                Text(
                    valeur ?: "Choisir",
                    fontSize = 18.sp,
                    color = if (valeur == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
            Icon(Icones.Deplier, contentDescription = null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        EntreesMenu(ouvert, entrees) { ouvert = false }
    }
}

/** Demande confirmation, puis agit ; l'action d'un [retrait] est en rouge. */
@Composable
fun Confirmation(
    titre: String,
    texte: String,
    action: String,
    onFermer: () -> Unit,
    retrait: Boolean = false,
    onConfirmer: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text(titre) },
        text = { Text(texte) },
        confirmButton = {
            TextButton(onClick = {
                onFermer()
                onConfirmer()
            }) { Text(action, color = if (retrait) MaterialTheme.colorScheme.error else Color.Unspecified) }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler") } },
    )
}
