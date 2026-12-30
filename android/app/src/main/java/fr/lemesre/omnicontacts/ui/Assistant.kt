// Assistant pas à pas : des étapes numérotées, chacune avec son geste.
// [impl->req~assistants-de-services~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.photos.manquantes

/** Une étape : son rang, ce qu'elle demande, et ses gestes. */
@Composable
fun Etape(rang: Int, titre: String, texte: String, gestes: @Composable ColumnScope.() -> Unit = {}) {
    Bloc {
        Row(Modifier.fillMaxWidth().padding(MARGE_CONTENU)) {
            Box(Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                Text("$rang", color = MaterialTheme.colorScheme.onPrimary, fontSize = 15.sp)
            }
            Column(Modifier.padding(start = 12.dp)) {
                Text(titre, fontSize = 18.sp)
                Text(texte, Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
            }
        }
        gestes()
    }
}

/** Google Photos : rien à relier, l'image vient par le partage. */
@Composable
fun EcranGooglePhotos(app: OmniContactsApp, ouvrir: (Ecran) -> Unit, retour: () -> Unit) {
    val contexte = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    var sansPhoto by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(app.synchronisations) {
        essayer(contexte) {
            val illustrees = app.photos.illustrees(app.synchronisations)
            // Le même compte que l'écran où mène « Commencer ».
            sansPhoto = manquantes(app.coeur.fiches(), illustrees, app.serie.passees, emptyList()).size
        }
    }
    Cadre(titre = "Google Photos", retour = retour, panneau = false) {
        Blocs {
            message?.let { Text(it, Modifier.padding(horizontal = MARGE_CONTENU), color = MaterialTheme.colorScheme.error) }
            Aide("Aucun compte à relier : vous choisissez l'image dans Google Photos et vous la partagez. OmniContacts ne lit rien d'autre.")
            Etape(1, "Ouvrir Google Photos", "Vérifiez que vous y êtes connecté. Si vous y avez nommé des visages, la recherche par nom les trouvera.") {
                Filet()
                LigneReglage("Ouvrir photos.google.com") { message = ouvrirAdresse(contexte, "https://photos.google.com/") }
            }
            Etape(2, "Prendre les contacts un par un", "Pour chacun, « Google Photos » ouvre la recherche de son nom.${sansPhoto?.let { " $it contacts n'ont pas de photo." }.orEmpty()}") {
                Filet()
                LigneReglage("Commencer") { ouvrir(Ecran.PhotosManquantes) }
            }
            Etape(3, "Partager l'image", "Ouvrez une photo, « Partager », puis « Photo d'un contact ». Sinon, une capture d'écran se partage de même. Il reste à cadrer, et le contact suivant s'affiche.")
        }
    }
}
