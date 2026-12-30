// Appui long : il ouvre le réglage de ce qu'on touche. Le même réglage reste
// dans le menu ; l'appui long n'en est que le raccourci.
// [impl->req~appui-long-regle~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics

/** Ce qui se règle d'un appui long. */
enum class Reglable { CATEGORIE, GROUPE, MOYEN, RELATION, DATE, SOURCE }

/** Écran qui règle [element] ; [id] est la fiche affichée, dont dépendent les moyens préférés. */
fun reglageDe(element: Reglable, id: String = ""): Ecran = when (element) {
    Reglable.CATEGORIE, Reglable.RELATION -> Ecran.Noms
    Reglable.GROUPE -> Ecran.Groupes
    Reglable.MOYEN -> Ecran.MoyensPreferes(id)
    Reglable.DATE -> Ecran.Rappels
    Reglable.SOURCE -> Ecran.Sources
}

/** Nom du geste, pour les lecteurs d'écran. */
const val REGLER = "Régler"

/** Appui long sur un élément que rien d'autre ne rend touchable, tel un titre. */
@Composable
fun Modifier.appuiLong(action: (() -> Unit)?): Modifier {
    if (action == null) return this
    val courante by rememberUpdatedState(action)
    val vibration = LocalHapticFeedback.current
    return pointerInput(Unit) {
        detectTapGestures(
            onLongPress = {
                vibration.performHapticFeedback(HapticFeedbackType.LongPress)
                courante()
            },
        )
    }.semantics {
        onLongClick(REGLER) {
            courante()
            true
        }
    }
}
