// Photos manquantes, une personne après l'autre : ouvrir son profil, partager
// l'image vers OmniContacts, cadrer, passer à la suivante.
// [impl->req~photos-manquantes-en-serie~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi
import fr.lemesre.omnicontacts.photos.Attente
import fr.lemesre.omnicontacts.photos.LienPhotos
import fr.lemesre.omnicontacts.photos.manquantes

private const val TOUS_LES_CONTACTS = "Tous les contacts"

@Composable
fun EcranPhotosManquantes(app: OmniContactsApp, ouvrir: (Ecran) -> Unit, retour: () -> Unit) {
    val contexte = LocalContext.current
    var perimetre by rememberSaveable { mutableStateOf(TOUS_LES_CONTACTS) }
    var groupes by remember { mutableStateOf(emptyList<String>()) }
    var restantes by remember { mutableStateOf<List<ResumeFicheFfi>?>(null) }
    var liens by remember { mutableStateOf<Pair<String, List<LienPhotos>>?>(null) }
    var passees by remember { mutableStateOf(app.serie.passees) }
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(perimetre, passees, app.synchronisations) {
        essayer(contexte) {
            groupes = app.coeur.groupes()
            val fiches = if (perimetre == TOUS_LES_CONTACTS) app.coeur.fiches() else app.coeur.fichesFiltrees(FILTRE_VIDE.copy(groupes = listOf(perimetre)))
            val proches = app.coeur.prochesParCategorie().flatMap { it.fiches }.map { it.id }.toSet()
            val favoris = app.coeur.favoris().map { it.id }.toSet()
            restantes = manquantes(fiches, app.photos.illustrees(app.synchronisations), passees, listOf(proches, favoris))
        }
    }
    val suivante = restantes?.firstOrNull()
    LaunchedEffect(suivante?.id) {
        if (suivante != null) essayer(contexte) { liens = suivante.id to liensDe(contexte, app.coeur.fiche(suivante.id)) }
    }
    fun passer(voulues: Set<String>) {
        app.serie.passees = voulues
        passees = voulues
        message = null
    }

    Cadre(titre = "Photos manquantes", retour = retour, panneau = false) {
        Blocs {
            if (groupes.isNotEmpty()) {
                Bloc { ListeDeroulante("Pour", listOf(TOUS_LES_CONTACTS) + groupes, perimetre, { it }) { perimetre = it } }
            }
            message?.let { Text(it, Modifier.padding(horizontal = MARGE_CONTENU), color = MaterialTheme.colorScheme.error) }
            when {
                restantes == null -> Unit
                suivante == null -> Aide("Tous ces contacts ont une photo, ou ont été passés.")
                else -> {
                    Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) { Portrait(suivante.id, suivante.nom, 120.dp) }
                    Text(suivante.nom, Modifier.fillMaxWidth(), fontSize = 24.sp, textAlign = TextAlign.Center)
                    Text(
                        "${restantes.orEmpty().size} sans photo",
                        Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Bloc {
                        liens?.takeIf { it.first == suivante.id }?.second.orEmpty().forEachIndexed { rang, lien ->
                            if (rang > 0) Filet()
                            LigneReglage(lien.service, lien.detail) {
                                app.serie.attente = Attente(suivante.id, lien.service, System.currentTimeMillis())
                                message = ouvrirLien(contexte, lien)
                            }
                        }
                    }
                    BoutonPilule("Autres façons d'ajouter sa photo") { ouvrir(Ecran.Photos(suivante.id)) }
                    BoutonPilule("Passer") { passer(passees + suivante.id) }
                    Aide(
                        "Dans l'application ouverte, partagez l'image, ou une capture d'écran, vers « Photo d'un contact ». " +
                            "Si Android signale que la capture a été détectée, elle est tout de même enregistrée. " +
                            "Elle s'ouvre ici, prête à cadrer pour ${suivante.nom}. Le service reçoit le nom cherché.",
                    )
                }
            }
            if (passees.isNotEmpty()) BoutonPilule("Reprendre les contacts passés (${passees.size})") { passer(emptySet()) }
        }
    }
}
