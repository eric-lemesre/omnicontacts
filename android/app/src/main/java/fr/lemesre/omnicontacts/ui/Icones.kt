// Icônes de l'interface, dessinées pour elle au trait sur une grille de 24 :
// aucune ressource reprise d'une autre application, aucune dépendance.
// Exigence servie : req~presentation-des-contacts~1
package fr.lemesre.omnicontacts.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Icône au trait ; [plein] la remplit. */
private fun icone(nom: String, trace: String, plein: Boolean = false): ImageVector =
    ImageVector.Builder(nom, 24.dp, 24.dp, 24f, 24f).addPath(
        pathData = PathParser().parsePathString(trace).toNodes(),
        fill = if (plein) SolidColor(Color.Black) else null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = if (plein) 0.5f else 1.7f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).build()

object Icones {
    val Retour by lazy { icone("retour", "M15 4 L7 12 L15 20") }
    val Ajouter by lazy { icone("ajouter", "M12 4 V20 M4 12 H20") }
    val Rechercher by lazy { icone("rechercher", "M4 10.5 A6.5 6.5 0 1 0 17 10.5 A6.5 6.5 0 1 0 4 10.5 M15.3 15.3 L20 20") }
    val Plus by lazy {
        icone(
            "plus",
            "M10.7 5 A1.3 1.3 0 1 0 13.3 5 A1.3 1.3 0 1 0 10.7 5 Z M10.7 12 A1.3 1.3 0 1 0 13.3 12 " +
                "A1.3 1.3 0 1 0 10.7 12 Z M10.7 19 A1.3 1.3 0 1 0 13.3 19 A1.3 1.3 0 1 0 10.7 19 Z",
            plein = true,
        )
    }
    val Haut by lazy { icone("haut", "M6 5 H18 M6 16 L12 10 L18 16") }
    val Deplier by lazy { icone("deplier", "M5 9 L12 16 L19 9") }
    val Replier by lazy { icone("replier", "M5 16 L12 9 L19 16") }
    val Fermer by lazy { icone("fermer", "M6 6 L18 18 M18 6 L6 18") }
    val Filtrer by lazy { icone("filtrer", "M4 6 H20 M7 12 H17 M10 18 H14") }
    val Modifier by lazy { icone("modifier", "M4 20 L5.2 15.6 L16 4.8 L19.2 8 L8.4 18.8 Z M13.6 7.2 L16.8 10.4") }
    val Etoile by lazy {
        icone("etoile", "M12 3.5 L14.6 9 L20.5 9.7 L16.1 13.7 L17.3 19.6 L12 16.7 L6.7 19.6 L7.9 13.7 L3.5 9.7 L9.4 9 Z")
    }
    val Corbeille by lazy {
        icone("corbeille", "M4 6.5 H20 M9 6.5 V4 H15 V6.5 M6 6.5 L7 20 H17 L18 6.5 M10 10.5 V16.5 M14 10.5 V16.5")
    }
    val Nuage by lazy { icone("nuage", "M7 18.5 A4 4 0 0 1 6.6 10.6 A5.5 5.5 0 0 1 17 9.6 A4.5 4.5 0 0 1 17 18.5 Z") }
    val Sim by lazy { icone("sim", "M6 3.5 H14 L18.5 8 V20.5 H6 Z M9 12 H15.5 V17.5 H9 Z") }
    val Appareil by lazy { icone("appareil", "M7 3 H17 V21 H7 Z M10.5 18 H13.5") }
    val Synchroniser by lazy {
        icone("synchroniser", "M19.5 10 A8 8 0 0 0 5 8 M5 4 V8 H9 M4.5 14 A8 8 0 0 0 19 16 M19 20 V16 H15")
    }
    /** Gâteau à une bougie, plein pour rester lisible en tout petit. */
    val Gateau by lazy {
        icone(
            "gateau",
            "M12 2.5 C13.8 4.6 13.8 6.6 12 6.6 C10.2 6.6 10.2 4.6 12 2.5 Z M11.2 7.8 H12.8 V11 H11.2 Z " +
                "M6 11 H18 A2.5 2.5 0 0 1 20.5 13.5 V14.5 C18.6 16.6 16.9 16.6 15 14.9 C13 16.6 11 16.6 9 14.9 " +
                "C7.1 16.6 5.4 16.6 3.5 14.5 V13.5 A2.5 2.5 0 0 1 6 11 Z " +
                "M3.5 17.3 C5.4 18.5 7.3 18.3 9 17.2 C11 18.5 13 18.5 15 17.2 C16.7 18.3 18.6 18.5 20.5 17.3 V21 H3.5 Z",
            plein = true,
        )
    }
    /** Clé inclinée, au trait épais pour rester lisible en tout petit. */
    val Cle by lazy {
        icone(
            "cle",
            "M8 9 A5.5 5.5 0 1 0 13.2 16.2 L14.6 14.8 H17 V12.4 H19.4 V10 L21.5 7.9 V2.5 H16.1 L9.7 8.9 A5.5 5.5 0 0 0 8 9 Z " +
                "M7 15.2 A1.9 1.9 0 1 1 7 19 A1.9 1.9 0 1 1 7 15.2 Z",
            plein = true,
        )
    }
    val Calendrier by lazy { icone("calendrier", "M4 6 H20 V20 H4 Z M4 10.5 H20 M8 3.5 V7 M16 3.5 V7") }
    val Relation by lazy {
        icone(
            "relation",
            "M12 20 C4.5 14.8 3.5 11 3.5 8.7 A4.4 4.4 0 0 1 12 7 A4.4 4.4 0 0 1 20.5 8.7 C20.5 11 19.5 14.8 12 20 Z",
        )
    }
    val Personne by lazy { icone("personne", "M8 7.5 A4 4 0 1 0 16 7.5 A4 4 0 1 0 8 7.5 M4 20 C4 11.8 20 11.8 20 20 Z") }
    val Groupe by lazy {
        icone(
            "groupe",
            "M5.5 8 A3.5 3.5 0 1 0 12.5 8 A3.5 3.5 0 1 0 5.5 8 M2.5 19.5 C2.5 12 15.5 12 15.5 19.5 Z " +
                "M15.5 5 A3 3 0 0 1 15.5 11 M17.5 14.2 C20 14.8 21.5 16.6 21.5 19.5 H18.5",
        )
    }
    val Telephone by lazy {
        icone(
            "telephone",
            "M6 3.5 L9 4 L10.3 8.3 L8.2 10.2 C9.3 12.6 11.4 14.7 13.8 15.8 L15.7 13.7 L20 15 L20.5 18 " +
                "C20.5 19.5 19.3 20.5 18 20.5 C10 20 4 14 3.5 6 C3.5 4.7 4.5 3.5 6 3.5 Z",
        )
    }
    /** Flèche qui tourne à droite. */
    val Itineraire by lazy { icone("itineraire", "M6 20 V13 A4 4 0 0 1 10 9 H19 M14.5 4.5 L19 9 L14.5 13.5") }
    val Partager by lazy {
        icone(
            "partager",
            "M8.3 10.7 L15.2 6.8 M8.3 13.3 L15.2 17.2 M3.5 12 A2.5 2.5 0 1 0 8.5 12 A2.5 2.5 0 1 0 3.5 12 Z " +
                "M15 5.5 A2.5 2.5 0 1 0 20 5.5 A2.5 2.5 0 1 0 15 5.5 Z M15 18.5 A2.5 2.5 0 1 0 20 18.5 A2.5 2.5 0 1 0 15 18.5 Z",
        )
    }
    val Message by lazy {
        icone("message", "M7 4.5 H17 A3.5 3.5 0 0 1 20.5 8 V13 A3.5 3.5 0 0 1 17 16.5 H11 L6.5 20 V16.5 A3.5 3.5 0 0 1 3.5 13 V8 A3.5 3.5 0 0 1 7 4.5 Z")
    }
    val Email by lazy { icone("email", "M5 5.5 H19 A1.5 1.5 0 0 1 20.5 7 V17 A1.5 1.5 0 0 1 19 18.5 H5 A1.5 1.5 0 0 1 3.5 17 V7 A1.5 1.5 0 0 1 5 5.5 Z M4 7 L12 13 L20 7") }
    val Lieu by lazy { icone("lieu", "M12 21 C8 16.5 5.5 13 5.5 9.8 A6.5 6.5 0 0 1 18.5 9.8 C18.5 13 16 16.5 12 21 Z M9.8 9.8 A2.2 2.2 0 1 0 14.2 9.8 A2.2 2.2 0 1 0 9.8 9.8") }
    val Travail by lazy { icone("travail", "M4 8 H20 V19 H4 Z M9 8 V5 H15 V8 M4 13 H20") }
    val Lien by lazy { icone("lien", "M3.5 12 A8.5 8.5 0 1 0 20.5 12 A8.5 8.5 0 1 0 3.5 12 M3.5 12 H20.5 M12 3.5 C7.5 8 7.5 16 12 20.5 C16.5 16 16.5 8 12 3.5") }
    val Note by lazy { icone("note", "M6 3.5 H18 V20.5 H6 Z M9 8 H15 M9 12 H15 M9 16 H12.5") }
}
