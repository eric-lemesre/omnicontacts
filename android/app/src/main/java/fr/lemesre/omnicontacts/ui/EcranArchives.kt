// Écran « Archives » : contacts gardés hors de la liste ; en toucher un ouvre
// sa fiche, d'où il se remet dans la liste.
// [impl->req~archives~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi

@Composable
fun EcranArchives(app: OmniContactsApp, ouvrir: (Ecran) -> Unit, retour: () -> Unit) {
    var fiches by remember { mutableStateOf<List<ResumeFicheFfi>?>(null) }
    LaunchedEffect(app.synchronisations) { fiches = horsInterface { app.coeur.archives() } }
    Cadre(titre = "Archives", retour = retour, panneau = false) {
        val lues = fiches ?: return@Cadre
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                Aide(
                    if (lues.isEmpty()) {
                        "Aucun contact archivé. Pour en archiver un : sa fiche, « Plus », « Archiver »."
                    } else {
                        "Ces contacts restent dans la recherche et dans leurs comptes, et leur nom s'affiche encore quand ils appellent."
                    },
                )
            }
            itemsIndexed(lues, key = { _, fiche -> fiche.id }) { rang, fiche ->
                LigneContact(fiche.id, fiche.nom, filet = rang < lues.lastIndex) { ouvrir(Ecran.Fiche(fiche.id)) }
            }
        }
    }
}
