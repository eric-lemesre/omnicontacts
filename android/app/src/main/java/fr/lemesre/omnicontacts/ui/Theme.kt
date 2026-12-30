// Couleurs et proportions de l'interface, relevées sur l'application de
// contacts de Samsung (D-2026-12-03) : fond uni, blocs arrondis, texte
// secondaire gris ; clair ou sombre selon le réglage du téléphone.
// [impl->req~presentation-des-contacts~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Marge de part et d'autre des blocs. */
val MARGE_BLOC = 10.dp

/** Marge du contenu à l'intérieur d'un bloc. */
val MARGE_CONTENU = 24.dp

/** Rayon des blocs. */
val RAYON_BLOC = 26.dp

val FORME_BLOC = RoundedCornerShape(RAYON_BLOC)

private val SOMBRE = darkColorScheme(
    primary = Color(0xFF8FB4FF),
    onPrimary = Color(0xFF00214F),
    secondaryContainer = Color(0xFF2B3F63),
    onSecondaryContainer = Color(0xFFDCE7FF),
    background = Color.Black,
    onBackground = Color(0xFFFAFAFC),
    surface = Color.Black,
    onSurface = Color(0xFFFAFAFC),
    onSurfaceVariant = Color(0xFF9C9CA1),
    surfaceContainerLow = Color(0xFF17171A),
    surfaceContainer = Color(0xFF2D2D30),
    surfaceContainerHigh = Color(0xFF2D2D30),
    surfaceContainerHighest = Color(0xFF3A3A3D),
    outline = Color(0xFF8D8D90),
    outlineVariant = Color(0xFF3A3A3D),
    error = Color(0xFFFF5A4F),
)

private val CLAIR = lightColorScheme(
    primary = Color(0xFF2A5FC4),
    onPrimary = Color.White,
    secondaryContainer = Color(0xFFD8E4FC),
    onSecondaryContainer = Color(0xFF0E2F6B),
    background = Color(0xFFF2F2F5),
    onBackground = Color(0xFF0A0A0C),
    surface = Color(0xFFF2F2F5),
    onSurface = Color(0xFF0A0A0C),
    onSurfaceVariant = Color(0xFF66666B),
    surfaceContainerLow = Color(0xFFFCFCFF),
    surfaceContainer = Color(0xFFFCFCFF),
    surfaceContainerHigh = Color(0xFFFCFCFF),
    surfaceContainerHighest = Color(0xFFE4E4E8),
    outline = Color(0xFF77777C),
    outlineVariant = Color(0xFFDCDCE0),
    error = Color(0xFFC62828),
)

/** Hauteur d'une ligne, proportionnée au texte : une hauteur fixe laissait du vide autour des petits. */
// [impl->req~textes-sans-vide~1]
val HAUTEUR_LIGNE = 1.2.em

/** Texte courant sans l'interlettrage de Material, pour des noms plus compacts. */
val TEXTES = Typography().run {
    copy(
        bodyLarge = bodyLarge.copy(letterSpacing = 0.sp, lineHeight = HAUTEUR_LIGNE),
        bodyMedium = bodyMedium.copy(letterSpacing = 0.sp, lineHeight = HAUTEUR_LIGNE),
        bodySmall = bodySmall.copy(letterSpacing = 0.sp, lineHeight = HAUTEUR_LIGNE),
    )
}

/** Thème de l'application. */
@Composable
fun ThemeOmniContacts(contenu: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) SOMBRE else CLAIR, typography = TEXTES, content = contenu)
}
