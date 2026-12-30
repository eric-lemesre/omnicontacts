// Saisie en plein écran et composants communs des formulaires : liste
// déroulante, crayon, poubelle. Tout écran où l'on crée, modifie ou retire
// quelque chose les emploie, pour garder partout le même aspect.
// [impl->req~saisie-homogene~1]
package fr.lemesre.omnicontacts.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

/** Écran posé par-dessus celui qui l'ouvre, sans passer par la pile : il peut lui rendre une valeur. */
@Composable
fun PleinEcran(onFermer: () -> Unit, contenu: @Composable () -> Unit) {
    Dialog(onFermer, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val vue = LocalView.current
        val sombre = isSystemInDarkTheme()
        SideEffect {
            // La fenêtre du dialogue a ses propres barres : leurs icônes suivent le thème.
            (vue.parent as? DialogWindowProvider)?.window?.let {
                WindowCompat.getInsetsController(it, vue).isAppearanceLightStatusBars = !sombre
            }
        }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { contenu() }
    }
}

/**
 * Formulaire en plein écran, fermé par « Annuler » ou [action] ; quitter une
 * saisie [modifiee] demande confirmation.
 */
@Composable
fun EcranSaisie(
    titre: String,
    valide: Boolean,
    modifiee: Boolean,
    onAnnuler: () -> Unit,
    action: String = "Enregistrer",
    message: String? = null,
    onValider: () -> Unit,
    contenu: @Composable () -> Unit,
) {
    var abandon by rememberSaveable { mutableStateOf(false) }
    val quitter = { if (modifiee) abandon = true else onAnnuler() }
    PleinEcran(quitter) {
        BackHandler(onBack = quitter)
        Cadre(
            titre = titre,
            retour = quitter,
            panneau = false,
            barre = {
                BarreBasse {
                    TextButton(onClick = quitter, Modifier.weight(1f)) {
                        Text("Annuler", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = onValider, Modifier.weight(1f), enabled = valide) {
                        Text(action, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
        ) {
            Blocs {
                message?.let { Refus(it) }
                contenu()
            }
        }
        if (abandon) DialogueAbandon(onContinuer = { abandon = false }, onAbandonner = onAnnuler)
    }
}

/** Choix d'une valeur dans une liste déroulante, sur toute la largeur d'un bloc. */
@Composable
fun <T> ListeDeroulante(titre: String, choix: List<T>, choisi: T?, nom: (T) -> String, onChoix: (T) -> Unit) =
    LigneChoix(titre, choisi?.let(nom), choix.map { valeur -> nom(valeur) to { onChoix(valeur) } })

/** Champ de texte d'un bloc, sans cadre propre. */
@Composable
fun ChampBloc(
    valeur: String,
    nom: String,
    modifier: Modifier = Modifier,
    clavier: KeyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
    uneLigne: Boolean = true,
    changer: (String) -> Unit,
) {
    TextField(
        valeur,
        changer,
        label = { Text(nom) },
        singleLine = uneLigne,
        keyboardOptions = clavier,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp),
    )
}

/** Crayon : modifier ce que dit la ligne. */
@Composable
fun BoutonModifier(libelle: String, onClick: () -> Unit) = BoutonIcone(Icones.Modifier, libelle, onClick = onClick)

/** Explication au-dessus ou au-dessous d'un bloc. */
@Composable
fun Aide(texte: String) {
    Text(texte, Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
}

/** Refus ou échec, au-dessus des blocs. */
@Composable
fun Refus(texte: String) {
    Text(texte, Modifier.padding(horizontal = MARGE_CONTENU), color = MaterialTheme.colorScheme.error)
}

/** Blocs d'un écran, qui défilent ensemble. */
@Composable
fun Blocs(contenu: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { contenu() }
}

/** Case à cocher sur toute la largeur d'un bloc. */
@Composable
fun LigneCase(texte: String, cochee: Boolean, changer: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(cochee, role = Role.Checkbox, onValueChange = changer)
            .padding(horizontal = MARGE_CONTENU, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(cochee, onCheckedChange = null, Modifier.padding(end = 16.dp))
        Text(texte, fontSize = 17.sp)
    }
}

/** Un choix parmi d'autres, sur toute la largeur d'un bloc. */
@Composable
fun LigneOption(texte: String, choisie: Boolean, choisir: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(choisie, role = Role.RadioButton, onClick = choisir)
            .padding(horizontal = MARGE_CONTENU, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(choisie, onClick = null, Modifier.padding(end = 16.dp))
        Text(texte, fontSize = 17.sp)
    }
}
