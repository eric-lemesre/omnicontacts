// Dialogue qui porte un champ de texte : il se tient au-dessus du clavier, qui
// couvrirait sinon ses boutons.
// [impl->req~edition-par-blocs~1]
package fr.lemesre.unicontacts.ui

import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.window.DialogProperties

@Composable
fun DialogueSaisie(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = Modifier.imePadding(),
        properties = DialogProperties(decorFitsSystemWindows = false),
        title = title,
        text = text,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
    )
}

/** Donne le foyer au champ dès qu'il paraît, si [actif] : la frappe y va sans autre toucher. */
@Composable
fun Modifier.foyerInitial(actif: Boolean = true): Modifier {
    if (!actif) return this
    val foyer = remember { FocusRequester() }
    LaunchedEffect(Unit) { foyer.requestFocus() }
    return focusRequester(foyer)
}
