// Photos en ligne : services activés un par un, recherche lancée à la main
// pour une personne, un groupe ou tous, puis revue des photos trouvées.
// [impl->req~fournisseurs-desactives-par-defaut~1]
// [impl->req~lancement-recuperation~1]
// [impl->req~revue-des-photos-recuperees~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.DemandesFfi
import fr.lemesre.omnicontacts.coeur.PhotoFfi
import fr.lemesre.omnicontacts.coeur.fournisseursPhotos
import fr.lemesre.omnicontacts.photos.Avancement
import fr.lemesre.omnicontacts.photos.Trouvaille
import kotlinx.coroutines.launch

/** Périmètre d'une recherche portant sur plusieurs fiches. */
private const val TOUS = "Tous les contacts"

@Composable
private fun Explication(texte: String) =
    Text(texte, Modifier.padding(horizontal = 18.dp, vertical = 14.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)

/** Activation des services : aucun ne l'est au départ. */
@Composable
fun EcranServicesPhotos(app: OmniContactsApp, retour: () -> Unit) {
    var actifs by remember { mutableStateOf(app.recuperation.actifs) }
    Cadre(titre = "Services de photos", retour = retour, panneau = false) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Explication("Activer un service n'envoie rien. Il n'est interrogé que lorsque vous lancez une recherche.")
            Bloc {
                fournisseursPhotos().forEachIndexed { rang, service ->
                    if (rang > 0) Filet()
                    LigneInterrupteur(service.nom, service.code in actifs) { voulu ->
                        actifs = if (voulu) actifs + service.code else actifs - service.code
                        app.recuperation.actifs = actifs
                    }
                }
            }
            Explication(
                "Gravatar et Libravatar reçoivent une empreinte de l'adresse e-mail, qui peut permettre de reconnaître une adresse " +
                    "qu'ils connaissent déjà. Les autres reçoivent le nom du compte, pris dans les sites de la fiche " +
                    "(par exemple github.com/nom ou bsky.app/profile/nom) ; pour Mastodon, la demande va au serveur que nomme ce site. Chaque service voit aussi l'adresse internet du téléphone.",
            )
        }
    }
}

/** Lancement d'une recherche, pour la fiche [id] ou pour plusieurs. */
@Composable
fun EcranRecherchePhotos(app: OmniContactsApp, id: String?, ouvrir: (Ecran) -> Unit, retour: () -> Unit) {
    val recuperation = app.recuperation
    val actifs = remember { recuperation.actifs }
    val services = remember { fournisseursPhotos().filter { it.code in actifs } }
    // Les services écartés, et non les choisis : ceux qu'on vient d'activer sont cochés.
    var ecartes by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val choisis = services.map { it.code } - ecartes.toSet()
    var groupes by remember { mutableStateOf(emptyList<String>()) }
    var perimetre by rememberSaveable { mutableStateOf(TOUS) }
    var fiches by remember { mutableStateOf<List<String>?>(null) }
    var demandes by remember { mutableStateOf<DemandesFfi?>(null) }
    val contexte = LocalContext.current
    val avancement = recuperation.avancement
    val aRevoir = recuperation.aRevoir.size

    LaunchedEffect(perimetre, choisis) {
        demandes = null
        var visees = emptyList<String>()
        var tous = emptyList<String>()
        var prevues: DemandesFfi? = null
        essayer(contexte) {
            tous = app.coeur.groupes()
            visees = when {
                id != null -> listOf(id)
                perimetre == TOUS -> app.coeur.fiches().map { it.id }
                else -> app.coeur.fichesFiltrees(FILTRE_VIDE.copy(groupes = listOf(perimetre))).map { it.id }
            }
            prevues = app.coeur.demandesPhotos(visees, choisis)
        }
        // Après l'appel seulement : un choix changé entre-temps l'a abandonné.
        groupes = tous
        fiches = visees
        demandes = prevues
    }

    Cadre(titre = "Photos en ligne", retour = retour, panneau = false) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            if (avancement != null && !avancement.finie) {
                EnCours(avancement) { recuperation.arreter() }
                return@Column
            }
            if (avancement != null) Bilan(avancement)
            if (aRevoir > 0) BoutonPilule("Revoir les photos trouvées ($aRevoir)") { ouvrir(Ecran.RevuePhotos) }
            if (services.isEmpty()) {
                Explication("Aucun service n'est activé. Choisissez ceux à qui l'application peut demander des photos.")
            } else {
                if (id == null) BlocChoix("Chercher pour", listOf(TOUS) + groupes, perimetre, { it }) { perimetre = it }
                TitreBloc("Demander à")
                Bloc {
                    services.forEachIndexed { rang, service ->
                        if (rang > 0) Filet()
                        LigneCase(service.nom, service.code in choisis) { voulu ->
                            ecartes = if (voulu) ecartes - service.code else ecartes + service.code
                        }
                    }
                }
                demandes?.let { prevues ->
                    Explication(annonce(prevues))
                    if (prevues.nombre > 0u) BoutonPilule("Chercher") { recuperation.lancer(fiches.orEmpty(), choisis.toSet()) }
                }
            }
            BoutonPilule("Choisir les services") { ouvrir(Ecran.ServicesPhotos) }
        }
    }
}

/** Hôtes nommés avant « et N autres ». */
private const val HOTES_NOMMES = 8

/** Ce qui partira du téléphone, et vers qui. */
fun annonce(prevues: DemandesFfi): String {
    if (prevues.nombre == 0u) return "Aucune adresse e-mail ni aucun profil à chercher sur ces services."
    val autres = prevues.hotes.size - HOTES_NOMMES
    val hotes = prevues.hotes.take(HOTES_NOMMES).joinToString(", ") + when {
        autres <= 0 -> ""
        autres == 1 -> " et un autre"
        else -> " et $autres autres"
    }
    return if (prevues.nombre == 1u) "Une demande partira de ce téléphone vers $hotes." else "Jusqu'à ${prevues.nombre} demandes partiront de ce téléphone vers $hotes."
}

@Composable
private fun EnCours(avancement: Avancement, arreter: () -> Unit) {
    Explication("${avancement.faites} sur ${avancement.total} · ${photosTrouvees(avancement.trouvees)}")
    LinearProgressIndicator(
        progress = { avancement.faites.toFloat() / avancement.total.coerceAtLeast(1) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
    )
    Explication("Vous pouvez quitter cet écran : la recherche continue tant que l'application reste ouverte. Ce qui est trouvé est gardé.")
    if (avancement.arret) Explication("Arrêt en cours…") else BoutonPilule("Arrêter", arreter)
}

@Composable
private fun Bilan(avancement: Avancement) {
    val noms = remember { fournisseursPhotos().associate { it.code to it.nom } }
    val arret = if (avancement.faites < avancement.total) " (recherche arrêtée à ${avancement.faites} sur ${avancement.total})" else ""
    Explication("Dernière recherche : ${photosTrouvees(avancement.trouvees)}$arret.")
    avancement.echecs.forEach { (code, echecs) ->
        val suite = if (echecs.abandonne) " ; service abandonné pour cette recherche" else ""
        val fois = if (echecs.nombre > 1) " (${echecs.nombre} échecs)" else ""
        Text("${noms[code] ?: code} : ${echecs.motif}$fois$suite", Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.error)
    }
}

/** « aucune nouvelle photo », « 1 nouvelle photo », « 3 nouvelles photos ». */
fun photosTrouvees(nombre: Int): String = when (nombre) {
    0 -> "aucune nouvelle photo"
    1 -> "1 nouvelle photo"
    else -> "$nombre nouvelles photos"
}

@Composable
private fun LigneCase(titre: String, cochee: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).toggleable(cochee, role = Role.Checkbox, onValueChange = onChange)
            .padding(horizontal = MARGE_CONTENU),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(cochee, onCheckedChange = null)
        Text(titre, Modifier.padding(start = 16.dp), fontSize = 18.sp)
    }
}

/** Photo trouvée, et ce qu'il faut pour en juger. */
data class ARevoir(val trouvaille: Trouvaille, val nom: String, val provenance: String, val dejaRetenue: Boolean)

/** Cochées d'emblée : la première trouvaille de chaque fiche sans photo retenue. */
fun cocheesDEmblee(photos: List<ARevoir>): List<String> =
    photos.filter { !it.dejaRetenue }.distinctBy { it.trouvaille.fiche }.map { it.trouvaille.texte }

/** Une seule photo cochée par fiche : cocher l'une décoche l'autre. */
fun basculer(cochees: List<String>, choisie: Trouvaille): List<String> =
    if (choisie.texte in cochees) cochees - choisie.texte else cochees.filter { Trouvaille.lire(it)?.fiche != choisie.fiche } + choisie.texte

@Composable
fun EcranRevuePhotos(app: OmniContactsApp, retour: () -> Unit) {
    var photos by remember { mutableStateOf<List<ARevoir>?>(null) }
    var cochees by rememberSaveable { mutableStateOf<List<String>?>(null) }
    val contexte = LocalContext.current
    LaunchedEffect(Unit) {
        essayer(contexte) {
            val trouvailles = app.recuperation.aRevoir
            val noms = app.coeur.fiches().associate { it.id to it.nom }
            val candidates = HashMap<String, List<PhotoFfi>>()
            val lues = trouvailles.mapNotNull { trouvaille ->
                val nom = noms[trouvaille.fiche] ?: return@mapNotNull null
                val connues = candidates.getOrPut(trouvaille.fiche) { app.coeur.photos(trouvaille.fiche) }
                val photo = connues.firstOrNull { it.id == trouvaille.photo } ?: return@mapNotNull null
                ARevoir(trouvaille, nom, photo.provenance, connues.any { it.retenue })
            }.sortedBy { it.nom.lowercase() }
            // Fiche supprimée ou réunie à une autre : la photo reste proposée là où elle est passée.
            app.recuperation.oublier(trouvailles - lues.map { it.trouvaille }.toSet())
            photos = lues
            if (cochees == null) cochees = cocheesDEmblee(lues)
        }
    }
    val lues = photos.orEmpty()
    val retenues = cochees.orEmpty()

    Cadre(titre = "Photos trouvées", retour = retour, panneau = false, barre = {
        if (lues.isNotEmpty()) {
            BoutonPilule(if (retenues.isEmpty()) "N'en retenir aucune" else "Retenir les photos cochées (${retenues.size})") {
                // Au-delà de l'écran : quitté aussitôt, le choix doit quand même aboutir.
                app.portee.launch {
                    essayer(contexte) {
                        app.recuperation.clore(lues.map { it.trouvaille }.filter { it.texte in retenues }, lues.map { it.trouvaille })
                    }
                    app.photoChangee()
                }
                retour()
            }
        }
    }) {
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                Explication(
                    if (photos != null && lues.isEmpty()) {
                        "Aucune photo à revoir."
                    } else {
                        "Vérifiez que chaque photo est bien celle de la personne. Une photo non cochée reste proposée sur sa fiche."
                    },
                )
            }
            items(lues, key = { it.trouvaille.texte }) { photo -> LigneTrouvaille(app, photo, photo.trouvaille.texte in retenues) { cochees = basculer(retenues, photo.trouvaille) } }
        }
    }
}

@Composable
private fun LigneTrouvaille(app: OmniContactsApp, photo: ARevoir, cochee: Boolean, onBasculer: () -> Unit) {
    val image = vignette(app, photo.trouvaille.fiche, photo.trouvaille.photo)
    Bloc(Modifier.padding(bottom = 8.dp)) {
        Row(
            Modifier.fillMaxWidth().toggleable(cochee, role = Role.Checkbox) { onBasculer() }.padding(horizontal = MARGE_CONTENU, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Checkbox(cochee, onCheckedChange = null)
            if (image != null) {
                Image(image.asImageBitmap(), contentDescription = null, Modifier.size(72.dp).clip(CircleShape), contentScale = ContentScale.Crop)
            }
            Column(Modifier.weight(1f)) {
                Text(photo.nom, fontSize = 18.sp)
                Text(
                    photo.provenance + if (photo.dejaRetenue) " · une photo est déjà retenue" else "",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
