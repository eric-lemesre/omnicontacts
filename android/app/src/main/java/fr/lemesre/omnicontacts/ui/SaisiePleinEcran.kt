// Saisie en plein écran et composants communs des formulaires : liste
// déroulante, crayon, poubelle. Tout écran où l'on crée, modifie ou retire
// quelque chose les emploie, pour garder partout le même aspect.
// [impl->req~saisie-homogene~1]
package fr.lemesre.omnicontacts.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                message?.let { Text(it, Modifier.padding(horizontal = MARGE_CONTENU), color = MaterialTheme.colorScheme.error) }
                contenu()
            }
        }
        if (abandon) DialogueAbandon(onContinuer = { abandon = false }, onAbandonner = onAnnuler)
    }
}

/** Valeur choisie dans une liste déroulante, sur toute la largeur d'un bloc. */
@Composable
fun <T> ListeDeroulante(titre: String?, choix: List<T>, choisi: T?, nom: (T) -> String, onChoix: (T) -> Unit) {
    var ouverte by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp)
                .clickable(role = Role.DropdownList, onClickLabel = "Choisir") { ouverte = true }
                .padding(horizontal = MARGE_CONTENU, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                titre?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp) }
                Text(
                    choisi?.let(nom) ?: "Choisir",
                    fontSize = 18.sp,
                    color = if (choisi == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
            Icon(Icones.Deplier, contentDescription = null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        EntreesMenu(ouverte, choix.map { valeur -> nom(valeur) to { onChoix(valeur) } }) { ouverte = false }
    }
}

/** Champ de texte d'un bloc, sans cadre propre. */
@Composable
fun ChampBloc(valeur: String, nom: String, modifier: Modifier = Modifier, changer: (String) -> Unit) {
    TextField(
        valeur,
        changer,
        label = { Text(nom) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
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

/** Confirmation d'un retrait qui s'applique aussitôt. */
@Composable
fun DialogueRetrait(question: String, precision: String?, onAnnuler: () -> Unit, action: String = "Retirer", onRetirer: () -> Unit) {
    AlertDialog(
        onDismissRequest = onAnnuler,
        title = { Text(question) },
        text = precision?.let { { Text(it) } },
        confirmButton = { TextButton(onClick = onRetirer) { Text(action, color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onAnnuler) { Text("Annuler") } },
    )
}
