// Code QR d'une fiche : montré à l'écran, à scanner par l'appareil photo d'un
// autre téléphone. Rien ne passe par un réseau.
// [impl->req~code-qr-d-un-contact~1]
package fr.lemesre.omnicontacts.ui

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.coeur.CodeQrFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.codeQr

/** Marge claire qu'exige la norme autour du code, en cases. */
private const val MARGE = 4

/** Au-delà de ce côté, en cases, un appareil photo peine à lire le code sur un téléphone. */
private const val COTE_LISIBLE = 97

/** Suites de cases noires d'un code : colonne, ligne, longueur. Tracées d'un trait, elles ne laissent pas de fente. */
fun traits(code: CodeQrFfi): List<Triple<Int, Int, Int>> {
    val cote = code.cote.toInt()
    return (0 until cote).flatMap { ligne ->
        val traits = mutableListOf<Triple<Int, Int, Int>>()
        var debut = -1
        for (colonne in 0..cote) {
            val noire = colonne < cote && code.cases[ligne * cote + colonne]
            if (noire && debut < 0) debut = colonne
            if (!noire && debut >= 0) {
                traits += Triple(debut, ligne, colonne - debut)
                debut = -1
            }
        }
        traits
    }
}

@Composable
fun EcranCodeQr(nom: String, carte: String, retour: () -> Unit) {
    var code by remember { mutableStateOf<CodeQrFfi?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(carte) {
        try {
            code = horsInterface { codeQr(carte) }
        } catch (_: ErreurFfi) {
            message = "Trop d'informations pour un code QR. Revenez en arrière et décochez-en."
        }
    }
    // Écran au plus clair et allumé tant que le code est montré.
    val activite = LocalActivity.current
    DisposableEffect(activite) {
        val fenetre = activite?.window
        fun regler(clarte: Float) {
            fenetre?.attributes = fenetre.attributes.apply { screenBrightness = clarte }
        }
        regler(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL)
        fenetre?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            regler(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
            fenetre?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    Cadre(titre = "Code QR", retour = retour, panneau = false) {
        val hauteur = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(MARGE_CONTENU),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(nom, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = 18.dp))
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            val lu = code ?: return@Column
            val traits = remember(lu) { traits(lu) }
            // Noir sur blanc dans les deux thèmes : inversé, bien des lecteurs ne le voient pas.
            Canvas(
                Modifier.widthIn(max = minOf(420.dp, hauteur * 0.6f)).fillMaxWidth().clip(FORME_BLOC).background(Color.White).padding(12.dp).aspectRatio(1f)
                    .semantics { contentDescription = "Code QR de $nom" },
            ) {
                val case = size.width / (lu.cote.toInt() + 2 * MARGE)
                traits.forEach { (colonne, ligne, longueur) ->
                    // Un léger recouvrement évite un filet clair entre deux lignes.
                    drawRect(Color.Black, Offset((colonne + MARGE) * case, (ligne + MARGE) * case), Size(longueur * case, case + 0.5f))
                }
            }
            Text(
                if (lu.cote.toInt() > COTE_LISIBLE) {
                    "Ce code est très dense : s'il ne se lit pas, revenez en arrière et décochez des informations."
                } else {
                    "À scanner avec l'appareil photo d'un autre téléphone, qui proposera d'ajouter le contact."
                },
                Modifier.padding(top = 18.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
