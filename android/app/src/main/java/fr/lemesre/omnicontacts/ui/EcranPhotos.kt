// Photos d'une fiche : candidates, dont une retenue ; ajout depuis la galerie,
// par l'appareil photo ou par une image partagée, et cadrage.
// [impl->req~photos-candidates~1]
// [impl->req~photo-manuelle~2]
package fr.lemesre.omnicontacts.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.canaux.ActionsCanaux
import fr.lemesre.omnicontacts.coeur.ChampFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import fr.lemesre.omnicontacts.coeur.PhotoFfi
import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi
import fr.lemesre.omnicontacts.photos.Cadrage
import fr.lemesre.omnicontacts.photos.Images
import fr.lemesre.omnicontacts.photos.LienPhotos
import fr.lemesre.omnicontacts.photos.APPLICATIONS_DE_PROFILS
import fr.lemesre.omnicontacts.photos.PHOTOTHEQUES
import fr.lemesre.omnicontacts.photos.decoder
import fr.lemesre.omnicontacts.photos.liensPhotos
import java.io.File
import java.text.DateFormat
import java.text.Normalizer
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

/** Provenances d'une photo ajoutée à la main. */
const val GALERIE = "Galerie"
const val PRISE_DE_VUE = "Appareil photo"
const val PARTAGE = "Image partagée"

/** Côté des vignettes, en points d'image. */
private const val COTE_VIGNETTE = 192

@Composable
fun EcranPhotos(app: OmniContactsApp, id: String, ouvrir: (Ecran) -> Unit, retour: () -> Unit) {
    var photos by remember { mutableStateOf<List<PhotoFfi>?>(null) }
    var nom by remember { mutableStateOf("") }
    var liens by remember { mutableStateOf(emptyList<LienPhotos>()) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    // Fichier que l'appareil photo remplit : l'application peut être arrêtée entre-temps.
    var prise by rememberSaveable { mutableStateOf<String?>(null) }
    val contexte = LocalContext.current

    LaunchedEffect(id, app.synchronisations) {
        try {
            photos = horsInterface { app.coeur.photos(id) }
            val fiche = horsInterface { app.coeur.fiche(id) }
            nom = fiche.nom
            liens = horsInterface { liensDe(contexte, fiche) }
        } catch (erreur: ErreurFfi) {
            photos = null
            message = erreur.message
        }
    }
    fun agir(action: () -> Unit) {
        // Au-delà de l'écran : quitté aussitôt, le choix doit quand même partir.
        app.portee.launch {
            message = try {
                horsInterface(action)
                app.photoChangee()
                null
            } catch (erreur: ErreurFfi) {
                erreur.message
            }
        }
    }
    val galerie = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { adresse ->
        if (adresse != null) app.preparerImage(adresse) { Ecran.Cadrer(id, it, GALERIE) }
    }
    val appareil = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { reussie ->
        prise?.let { fichier -> if (reussie) ouvrir(Ecran.Cadrer(id, fichier, PRISE_DE_VUE)) else File(fichier).delete() }
        prise = null
    }

    Cadre(titre = "Photos", retour = retour, panneau = false) {
        val lues = photos
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            message?.let { Text(it, Modifier.padding(MARGE_CONTENU), color = MaterialTheme.colorScheme.error) }
            if (lues == null) return@Column
            Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) { Portrait(id, nom, 160.dp) }
            BoutonPilule("Choisir dans la galerie") {
                galerie.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            BoutonPilule("Prendre une photo") {
                val fichier = Images.nouveau(contexte)
                prise = fichier.path
                try {
                    appareil.launch(Images.adresse(contexte, fichier))
                } catch (_: ActivityNotFoundException) {
                    prise = null
                    message = "Aucun appareil photo sur ce téléphone"
                }
            }
            BoutonPilule("Chercher en ligne") { ouvrir(Ecran.RecherchePhotos(id)) }
            if (liens.isNotEmpty()) {
                TitreBloc("Aller la chercher")
                Bloc {
                    liens.forEachIndexed { rang, lien ->
                        if (rang > 0) Filet()
                        LigneReglage(lien.service, lien.detail) { message = ouvrirLien(contexte, lien) }
                    }
                }
                Aide("Enregistrez ou partagez-y l'image vers « Photo d'un contact » : $nom sera proposé. OmniContacts ne lit rien dans ces services ; ils reçoivent le nom cherché.")
            }
            if (lues.isNotEmpty()) {
                TitreBloc("Photo retenue")
                Bloc {
                    LignePhoto("Celle du téléphone", null, lues.none { it.retenue }, null, onRetenir = { agir { app.coeur.retenirPhoto(id, null) } })
                    lues.forEach { photo ->
                        Filet()
                        LignePhoto(
                            photo.provenance,
                            "Ajoutée le " + DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.FRENCH).format(Date(photo.date)),
                            photo.retenue,
                            vignette(app, id, photo.id),
                            onRetenir = { agir { app.coeur.retenirPhoto(id, photo.id) } },
                            onRetirer = { agir { app.coeur.retirerPhoto(id, photo.id) } },
                        )
                    }
                }
            }
        }
    }
}

/** Services où chercher la photo de cette fiche. À appeler hors du fil de l'interface. */
fun liensDe(contexte: Context, fiche: FicheFfi): List<LienPhotos> {
    // Une adresse ou un numéro qui tient lieu de nom ne part pas dans une recherche.
    val nomme = fiche.champs.any { it.champ == ChampFfi.NOM_AFFICHE || it.champ == ChampFfi.NOM_STRUCTURE }
    val sites = fiche.champs.filter { it.champ == ChampFfi.URL }.flatMap { it.valeurs }.map { it.texte } +
        fiche.canaux.filter { it.declare }.mapNotNull { ActionsCanaux.uri(it.code, it.identifiant) }
    val installes = (PHOTOTHEQUES.keys + APPLICATIONS_DE_PROFILS).filter { contexte.packageManager.getLaunchIntentForPackage(it) != null }.toSet()
    return liensPhotos(fiche.nom.takeIf { nomme }, sites, installes)
}

/** Ouvre le service ; rend le motif d'un échec, ou null. */
// [impl->req~liens-vers-les-services-de-photos~2]
fun ouvrirLien(contexte: Context, lien: LienPhotos): String? {
    if (lien.navigateur && lien.adresse != null) return ouvrirAdresse(contexte, lien.adresse, navigateur = true)
    val intention = lien.adresse?.let { Intent(Intent.ACTION_VIEW, it.toUri()) } ?: lien.paquet?.let(contexte.packageManager::getLaunchIntentForPackage)
    return try {
        intention?.let(contexte::startActivity) ?: return "${lien.service} ne s'ouvre pas"
        null
    } catch (_: ActivityNotFoundException) {
        "Aucune application pour ouvrir ${lien.service}"
    }
}

@Composable
fun vignette(app: OmniContactsApp, fiche: String, photo: String): Bitmap? {
    val image by produceState<Bitmap?>(null, fiche, photo) {
        value = try {
            horsInterface { app.coeur.imagePhoto(fiche, photo)?.let { decoder(it, COTE_VIGNETTE) } }
        } catch (_: ErreurFfi) {
            null
        }
    }
    return image
}

@Composable
private fun LignePhoto(
    titre: String,
    detail: String?,
    retenue: Boolean,
    image: Bitmap?,
    onRetenir: () -> Unit,
    onRetirer: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp)
            .selectable(selected = retenue, role = Role.RadioButton, onClick = onRetenir)
            .padding(start = MARGE_CONTENU, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(selected = retenue, onClick = null)
        if (image != null) {
            Image(image.asImageBitmap(), contentDescription = null, Modifier.size(52.dp).clip(CircleShape), contentScale = ContentScale.Crop)
        }
        Column(Modifier.weight(1f)) {
            Text(titre, fontSize = 18.sp)
            if (detail != null) Text(detail, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onRetirer != null) BoutonIcone(Icones.Corbeille, "Retirer la photo : $titre", onClick = onRetirer)
    }
}

private val CADRAGE_GARDE = listSaver<Cadrage, Float>(
    save = { listOf(it.x, it.y, it.zoom) },
    restore = { (x, y, zoom) -> Cadrage(x, y, zoom) },
)

/** Cadrage en carré de l'image [fichier] pour la fiche [id]. */
@Composable
fun EcranCadrage(
    app: OmniContactsApp,
    id: String,
    fichier: String,
    provenance: String,
    retour: () -> Unit,
    onAutre: (() -> Unit)? = null,
    onFait: () -> Unit,
) {
    // Une image attendue s'ouvre sans demander à qui elle est : on dit pour qui.
    var nom by remember { mutableStateOf<String?>(null) }
    val contexte = LocalContext.current
    LaunchedEffect(id) { if (onAutre != null) essayer(contexte) { nom = app.coeur.fiche(id).nom } }
    var image by remember { mutableStateOf<Bitmap?>(null) }
    var cadrage by rememberSaveable(stateSaver = CADRAGE_GARDE) { mutableStateOf(Cadrage()) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    val enregistrement = app.enregistrementPhoto?.takeIf { it.saisie == fichier }
    LaunchedEffect(fichier) {
        if (enregistrement?.fiche != null) return@LaunchedEffect
        image = horsInterface { Images.lire(File(fichier)) }
        if (image == null && app.enregistrementPhoto?.saisie != fichier) message = "Cette image n'a pas pu être lue"
    }
    LaunchedEffect(enregistrement) {
        if (enregistrement?.fiche != null) onFait()
        enregistrement?.refus?.let { message = it }
    }

    // Couché, le téléphone laisse peu de hauteur : l'image y tient entière.
    val hauteur = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    Cadre(titre = nom ?: "Cadrer la photo", retour = retour, panneau = false, barre = {
        image?.let { lue -> BoutonPilule("Enregistrer") { app.enregistrerPhoto(id, fichier, lue, cadrage, provenance) } }
    }) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            message?.let { Text(it, Modifier.padding(MARGE_CONTENU), color = MaterialTheme.colorScheme.error) }
            val lue = image ?: return@Column
            Text(
                "Déplacez et agrandissez l'image avec les doigts.",
                Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (onAutre != null) BoutonPilule("Pour quelqu'un d'autre", onAutre)
            val dessin = remember(lue) { lue.asImageBitmap() }
            Canvas(
                Modifier.widthIn(max = minOf(420.dp, hauteur * 0.4f)).fillMaxWidth().aspectRatio(1f).clip(FORME_BLOC)
                    .semantics { contentDescription = "Aperçu de la photo cadrée" }
                    .pointerInput(lue) {
                        detectTransformGestures { _, glissement, zoom, _ ->
                            cadrage = cadrage.deplace(glissement.x / size.width, glissement.y / size.height, zoom, lue.width, lue.height)
                        }
                    },
            ) {
                val (gauche, haut, cote) = cadrage.carre(lue.width, lue.height)
                drawImage(
                    dessin,
                    srcOffset = IntOffset(gauche, haut),
                    srcSize = IntSize(cote, cote),
                    dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                    filterQuality = FilterQuality.Medium,
                )
                // Ce que montre un portrait rond.
                drawCircle(Color.White.copy(alpha = 0.8f), style = Stroke(2.dp.toPx()))
            }
        }
    }
}

/** Mots d'un texte, sans casse ni accents. */
fun mots(texte: String): Set<String> =
    Normalizer.normalize(texte.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        .split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.toSet()

/**
 * Fiches proposées d'emblée à une image reçue : celles dont le nom entier, d'au
 * moins deux mots, figure dans le texte qui l'accompagne, puis la dernière ouverte.
 */
fun proposees(fiches: List<ResumeFicheFfi>, texte: String, derniere: String?): List<ResumeFicheFfi> {
    val recus = mots(texte)
    val nommees = fiches.filter { fiche -> mots(fiche.nom).let { it.size > 1 && recus.containsAll(it) } }
    return (nommees + fiches.filter { it.id == derniere }).distinctBy { it.id }.take(PROPOSEES)
}

private const val PROPOSEES = 3

/** Choix du contact auquel va ce qui est partagé, accompagné de [texte] ; [precision] dit ce que c'est. */
@Composable
fun EcranDestinataire(app: OmniContactsApp, texte: String, retour: () -> Unit, precision: String? = null, onChoix: (String) -> Unit) {
    var toutes by remember { mutableStateOf(emptyList<ResumeFicheFfi>()) }
    var trouvees by remember { mutableStateOf(emptyList<ResumeFicheFfi>()) }
    var recherche by rememberSaveable { mutableStateOf("") }
    val foyer = remember { FocusRequester() }
    val contexte = LocalContext.current
    LaunchedEffect(recherche, app.synchronisations) {
        try {
            toutes = horsInterface { app.coeur.fiches() }
            trouvees = if (recherche.isBlank()) toutes else horsInterface { app.coeur.fichesFiltrees(FILTRE_VIDE.copy(recherche = recherche)) }
        } catch (erreur: ErreurFfi) {
            Toast.makeText(contexte, erreur.message, Toast.LENGTH_LONG).show()
        }
    }
    val demblee = remember(toutes, recherche) { if (recherche.isBlank()) proposees(toutes, texte, app.derniereFiche) else emptyList() }

    Cadre(titre = "", panneau = false, actions = { ChampRecherche(recherche, foyer, retour) { recherche = it } }) {
        LazyColumn(Modifier.fillMaxSize()) {
            if (precision != null) item(key = "precision") { Aide(precision) }
            fun groupe(titre: String, cle: String, fiches: List<ResumeFicheFfi>) {
                item(key = cle) { TitreBloc(titre) }
                itemsIndexed(fiches, key = { _, fiche -> cle + fiche.id }) { rang, fiche ->
                    Box(
                        Modifier.clip(formeLigne(rang == 0, rang == fiches.lastIndex))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow),
                    ) {
                        LigneContact(fiche.id, fiche.nom, precision = null, filet = rang != fiches.lastIndex) { onChoix(fiche.id) }
                    }
                }
            }
            if (demblee.isNotEmpty()) groupe("Contact proposé", "proposee", demblee)
            groupe(if (trouvees.isEmpty()) "Aucun contact" else "À qui est cette photo ?", "fiche", trouvees)
        }
    }
}
