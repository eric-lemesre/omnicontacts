// LinkedIn : reprendre les profils de ses relations, depuis le fichier que
// LinkedIn remet à son utilisateur.
// [impl->req~assistants-de-services~1]
// [impl->req~relations-de-linkedin~1]
package fr.lemesre.omnicontacts.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.photos.EXPORT_LINKEDIN_MAX
import fr.lemesre.omnicontacts.photos.Rapprochement
import fr.lemesre.omnicontacts.photos.rapprocher
import fr.lemesre.omnicontacts.photos.relationsDuFichier
import fr.lemesre.omnicontacts.photos.relationsLinkedIn
import java.io.IOException
import kotlinx.coroutines.launch

private const val DONNEES = "https://www.linkedin.com/psettings/data-privacy/"
private const val LINKEDIN = "LinkedIn"

private fun lire(contexte: Context, adresse: Uri): String? = try {
    contexte.contentResolver.openInputStream(adresse)?.use { it.readNBytes(EXPORT_LINKEDIN_MAX + 1) }
        ?.takeIf { it.size <= EXPORT_LINKEDIN_MAX }?.let(::relationsDuFichier)
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null
}

@Composable
fun EcranLinkedIn(app: OmniContactsApp, ouvrir: (Ecran) -> Unit, retour: () -> Unit) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var trouves by remember { mutableStateOf<Rapprochement?>(null) }
    var ajoutes by remember { mutableStateOf<Int?>(null) }
    val fichier = rememberLauncherForActivityResult(OpenDocument()) { adresse ->
        if (adresse != null) {
            portee.launch {
                message = null
                ajoutes = null
                try {
                    val lus = horsInterface { relationsLinkedIn(lire(contexte, adresse).orEmpty()) }
                    if (lus.isEmpty()) {
                        message = "Aucune relation dans ce fichier : choisissez l'archive reçue de LinkedIn, ou Connections.csv"
                    } else {
                        trouves = horsInterface {
                            val rapproches = rapprocher(lus, app.coeur.fiches())
                            rapproches.copy(surs = rapproches.surs.filterValues { fiche -> app.coeur.fiche(fiche.id).canaux.none { it.code == LINKEDIN } })
                        }
                    }
                } catch (erreur: ErreurFfi) {
                    message = erreur.message
                }
            }
        }
    }
    Cadre(titre = LINKEDIN, retour = retour, panneau = false) {
        Blocs {
            message?.let { Text(it, Modifier.padding(horizontal = MARGE_CONTENU), color = MaterialTheme.colorScheme.error) }
            Aide("LinkedIn vous remet la liste de vos relations : leur nom et l'adresse de leur profil, sans photo. OmniContacts lit ce fichier sur ce téléphone et n'envoie rien.")
            Etape(
                1,
                "Demander le fichier à LinkedIn",
                "Sur un ordinateur : « Vous », « Préférences et confidentialité », « Confidentialité des données », « Télécharger vos données ». Cochez « Relations » seulement, puis demandez l'archive.",
            ) {
                Filet()
                LigneReglage("Ouvrir cette page", "L'application LinkedIn du téléphone ne propose pas ce téléchargement") { message = ouvrirAdresse(contexte, DONNEES) }
            }
            Etape(2, "Attendre le message de LinkedIn", "Il arrive par e-mail, au plus tard sous deux jours. Son lien ne sert que trois jours : téléchargez le fichier, puis mettez-le sur ce téléphone.")
            Etape(3, "Ouvrir le fichier", "L'archive ZIP telle quelle, ou le fichier Connections.csv.") {
                Filet()
                LigneReglage("Choisir le fichier") { fichier.launch(arrayOf("*/*")) }
            }
            trouves?.let { resultat ->
                if (resultat.surs.isNotEmpty()) {
                    TitreBloc("Contacts reconnus")
                    Bloc {
                        resultat.surs.entries.sortedBy { it.value.nom.lowercase() }.forEachIndexed { rang, (relation, fiche) ->
                            if (rang > 0) Filet()
                            Text(fiche.nom, Modifier.padding(start = MARGE_CONTENU, end = MARGE_CONTENU, top = 8.dp), fontSize = 18.sp)
                            Text(
                                relation.id,
                                Modifier.padding(start = MARGE_CONTENU, end = MARGE_CONTENU, bottom = 8.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 14.sp,
                            )
                        }
                    }
                    BoutonPilule("Ajouter ces profils (${resultat.surs.size})") {
                        trouves = resultat.copy(surs = emptyMap())
                        portee.launch {
                            try {
                                ajoutes = horsInterface { app.coeur.declarerComptes(LINKEDIN, resultat.surs.entries.associate { it.value.id to it.key.id }) }.toInt()
                            } catch (erreur: ErreurFfi) {
                                trouves = resultat
                                message = erreur.message
                            }
                        }
                    }
                } else if (ajoutes == null) {
                    Aide("Aucun nouveau profil : ces relations sont déjà notées, ou ne portent pas exactement le nom d'un contact.")
                }
                if (resultat.autres.isNotEmpty()) Aide("${resultat.autres.size} relations ne correspondent à aucun contact, ou à plusieurs : elles sont laissées de côté.")
            }
            ajoutes?.let { nombre ->
                Aide("$nombre profils ajoutés. Leur page s'ouvre maintenant d'un toucher, pour y prendre la photo.")
                BoutonPilule("Passer aux photos manquantes") { ouvrir(Ecran.PhotosManquantes) }
            }
        }
    }
}
