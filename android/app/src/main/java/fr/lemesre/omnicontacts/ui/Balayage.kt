// Balayage d'une ligne de la liste : appeler ou écrire sans ouvrir la fiche.
// Les mêmes actions s'offrent sans geste aux lecteurs d'écran.
// [impl->req~balayage~1]
package fr.lemesre.omnicontacts.ui

import android.content.SharedPreferences
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.CanalFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Ce que fait un balayage ; [code] est le canal ouvert, null pour ne rien faire. */
enum class Geste(val code: String?, val libelle: String, val manque: String) {
    RIEN(null, "Ne rien faire", ""),
    APPELER("appel", "Appeler", "Aucun numéro à appeler"),
    ECRIRE("sms", "Envoyer un SMS", "Aucun numéro où écrire"),
    COURRIEL("email", "Envoyer un e-mail", "Aucune adresse e-mail"),
}

/** Gestes de la liste, vers la droite et vers la gauche. */
data class ReglageBalayage(val droite: Geste = Geste.APPELER, val gauche: Geste = Geste.ECRIRE) {
    fun enregistrer(preferences: SharedPreferences) = preferences.edit {
        putString(DROITE, droite.name)
        putString(GAUCHE, gauche.name)
    }

    companion object {
        private const val DROITE = "balayage.droite"
        private const val GAUCHE = "balayage.gauche"

        /** Geste retenu sous ce nom ; celui [d'origine][origine] s'il manque ou n'est pas connu. */
        fun geste(nom: String?, origine: Geste): Geste = Geste.entries.firstOrNull { it.name == nom } ?: origine

        fun lire(preferences: SharedPreferences) = ReglageBalayage(
            geste(preferences.getString(DROITE, null), Geste.APPELER),
            geste(preferences.getString(GAUCHE, null), Geste.ECRIRE),
        )
    }
}

/** Part de la ligne à parcourir pour agir : au-delà d'un défilement oblique. */
private const val PART_UTILE = 0.3f

/** Geste d'un déplacement achevé ; [Geste.RIEN] s'il est trop court. */
fun gesteDe(deplacement: Float, largeur: Int, reglage: ReglageBalayage): Geste = when {
    largeur <= 0 || abs(deplacement) < largeur * PART_UTILE -> Geste.RIEN
    deplacement > 0 -> reglage.droite
    else -> reglage.gauche
}

/** Canal qu'ouvre un geste : le mieux classé en perso, puis en pro, puis le premier de la fiche. */
fun canalDuGeste(fiche: FicheFfi, geste: Geste): CanalFfi? {
    val possibles = fiche.canaux.filter { it.code == geste.code }
    return (fiche.classementPerso + fiche.classementPro).firstNotNullOfOrNull { cle -> possibles.firstOrNull { it.cle == cle } }
        ?: possibles.firstOrNull()
}

private fun icone(geste: Geste): ImageVector = when (geste) {
    Geste.ECRIRE -> Icones.Message
    Geste.COURRIEL -> Icones.Email
    else -> Icones.Telephone
}

private fun fond(geste: Geste): Color = when (geste) {
    Geste.ECRIRE -> BLEU
    Geste.COURRIEL -> Color(0xFF6B6B70)
    else -> VERT
}

/**
 * Ligne à balayer : [contenu] glisse et découvre l'action. Il pose sur sa
 * partie touchable le modificateur reçu, qui offre les mêmes actions aux
 * lecteurs d'écran : posées ailleurs, ils ne les liraient pas.
 */
@Composable
fun LigneBalayable(reglage: ReglageBalayage, onGeste: (Geste) -> Unit, contenu: @Composable (Modifier) -> Unit) {
    val gestes = listOf(reglage.droite, reglage.gauche).filter { it != Geste.RIEN }.distinct()
    if (gestes.isEmpty()) {
        contenu(Modifier)
        return
    }
    val portee = rememberCoroutineScope()
    val vibreur = LocalHapticFeedback.current
    val agir by rememberUpdatedState(onGeste)
    var ecart by remember { mutableFloatStateOf(0f) }
    val actions = Modifier.semantics {
        customActions = gestes.map { geste ->
            CustomAccessibilityAction(geste.libelle) {
                agir(geste)
                true
            }
        }
    }
    Box(
        Modifier.pointerInput(reglage) {
            var retour: Job? = null
            fun revenir() {
                retour = portee.launch { animate(ecart, 0f) { valeur, _ -> ecart = valeur } }
            }
            detectHorizontalDragGestures(
                onDragStart = { retour?.cancel() },
                onDragEnd = {
                    val geste = gesteDe(ecart, size.width, reglage)
                    revenir()
                    if (geste != Geste.RIEN) agir(geste)
                },
                // Geste interrompu par le système : rien ne s'ouvre.
                onDragCancel = { revenir() },
            ) { doigt, pas ->
                doigt.consume()
                // Un sens sans action ne bouge pas.
                val min = if (reglage.gauche == Geste.RIEN) 0f else -size.width.toFloat()
                val max = if (reglage.droite == Geste.RIEN) 0f else size.width.toFloat()
                val avant = gesteDe(ecart, size.width, reglage)
                ecart = (ecart + pas).coerceIn(min, max)
                if (avant == Geste.RIEN && gesteDe(ecart, size.width, reglage) != Geste.RIEN) {
                    vibreur.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                }
            }
        },
    ) {
        if (ecart != 0f) {
            val geste = if (ecart > 0) reglage.droite else reglage.gauche
            Row(
                Modifier.matchParentSize().background(fond(geste)).padding(horizontal = 22.dp).clearAndSetSemantics {},
                horizontalArrangement = if (ecart > 0) Arrangement.Start else Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icone(geste), contentDescription = null, Modifier.size(22.dp), tint = Color.White)
                Text(geste.libelle, Modifier.padding(start = 10.dp), color = Color.White, fontSize = 16.sp)
            }
        }
        Box(Modifier.offset { IntOffset(ecart.roundToInt(), 0) }.background(MaterialTheme.colorScheme.surfaceContainerLow)) { contenu(actions) }
    }
}

@Composable
fun EcranGestes(app: OmniContactsApp, retour: () -> Unit) {
    var reglage by remember { mutableStateOf(app.balayage) }
    val portee = rememberCoroutineScope()
    fun regler(voulu: ReglageBalayage) {
        reglage = voulu
        portee.launch { horsInterface { app.reglerBalayage(voulu) } }
    }
    Cadre(titre = "Balayer un contact", retour = retour, panneau = false) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            BlocChoix("Vers la droite", Geste.entries, reglage.droite, { it.libelle }) { regler(reglage.copy(droite = it)) }
            BlocChoix("Vers la gauche", Geste.entries, reglage.gauche, { it.libelle }) { regler(reglage.copy(gauche = it)) }
            Text(
                "Dans la liste, balayer un contact ouvre le composeur ou le message ; rien ne part sans vous. Pour une personne " +
                    "à plusieurs numéros, son moyen préféré l'emporte, sinon le premier.",
                Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 15.sp,
            )
        }
    }
}
