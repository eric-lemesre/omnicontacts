// Liste des contacts : décisions en attente, profil, « Proches », puis tous
// les contacts par initiale, avec un index à parcourir du doigt ; recherche
// et filtre sur leur propre écran.
// [impl->req~boite-de-decisions~1]
// [impl->req~section-proches~2]
// [impl->req~filtre-par-groupes~2]
// [impl->req~presentation-des-contacts~1]
package fr.lemesre.omnicontacts.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.canaux.Numeros.avecDrapeau
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi
import fr.lemesre.omnicontacts.partage.Partage
import kotlinx.coroutines.launch

/** Nombre de contacts à partir duquel l'index des initiales s'affiche. */
private const val SEUIL_INDEX = 20

/** Contenu lu du cœur pour la liste. */
private data class ContenuListe(val elements: List<ElementListe>, val decisions: UInt, val groupes: List<String>, val moi: String?)

@Composable
fun EcranListe(app: OmniContactsApp, ouvrir: (Ecran) -> Unit) {
    var contenu by remember { mutableStateOf<ContenuListe?>(null) }
    var choisis by rememberSaveable { mutableStateOf(emptyList<String>()) }
    // Fiches cochées ; null hors de la sélection.
    var coches by rememberSaveable { mutableStateOf<List<String>?>(null) }
    BackHandler(enabled = coches != null) { coches = null }
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    // Ma fiche, le temps de choisir ce que mon code QR en dit.
    // [impl->req~code-qr-d-un-contact~1]
    var maFiche by remember { mutableStateOf<FicheFfi?>(null) }
    maFiche?.let { mienne ->
        DialoguePartage(Partage.elements(mienne, true), "Afficher", onAnnuler = { maFiche = null }) { retenus ->
            maFiche = null
            portee.launch {
                var carte: String? = null
                essayer(contexte) { carte = app.coeur.carteAPartager(mienne.id, retenus.mapNotNull { it.valeur }, retenus.mapNotNull { it.date }) }
                carte?.let { ouvrir(Ecran.CodeQr(Partage.nom(mienne), it)) }
            }
        }
    }
    LaunchedEffect(app.synchronisations, choisis) {
        contenu = horsInterface {
            val moi = app.coeur.moi()
            val tri = app.tri()
            // [impl->req~archives~1]
            val archives = app.coeur.archives().map { it.id }.toSet()
            val elements = if (choisis.isEmpty()) {
                val proches = if (tri.parRelation) emptyList() else app.coeur.prochesParCategorie().filter { it.categorie in app.categories }
                elementsListe(moi, app.coeur.favoris(), proches, app.coeur.fiches().filter { it.id !in archives }, tri)
            } else {
                val rangees = app.coeur.fichesFiltrees(FILTRE_VIDE.copy(groupes = choisis)).filter { it.id !in archives }
                elementsListe(null, emptyList(), emptyList(), rangees, tri.parmi(choisis))
            }
            ContenuListe(elements, app.coeur.nombreDecisions(), app.coeur.groupes(), moi?.id)
        }
        // Ce qui n'est plus montré n'est plus choisi : on n'écrit à personne sans le voir.
        coches = coches?.let { voulus -> aChoisir(contenu?.elements.orEmpty(), contenu?.moi).filter { it in voulus } }
    }
    val lu = contenu
    val decisions = lu?.decisions ?: 0u
    val montres = aChoisir(lu?.elements.orEmpty(), lu?.moi)
    val retenus = coches?.let { voulus -> montres.filter { it in voulus }.toSet() }
    Cadre(
        titre = titreAccueil(retenus?.size, deplie = false),
        grandTitre = true,
        titreDeplie = titreAccueil(retenus?.size, deplie = true),
        panneau = false,
        barre = { if (retenus != null) BarreSelection(app, retenus) { coches = null } },
        actions = {
            if (retenus != null) {
                val tous = retenus.size == montres.size
                TextButton(onClick = { coches = if (tous) emptyList() else montres }) {
                    Text(if (tous) "Aucun" else "Tous", fontSize = 17.sp)
                }
                BoutonIcone(Icones.Fermer, "Quitter la sélection") { coches = null }
                return@Cadre
            }
            BoutonIcone(Icones.Ajouter, "Créer un contact") { ouvrir(Ecran.Edition(null)) }
            BoutonIcone(Icones.Rechercher, "Rechercher") { ouvrir(Ecran.Recherche(filtrer = false)) }
            MenuPlus(
                listOf<Pair<String, () -> Unit>>(
                    "Choisir des contacts" to { coches = emptyList() },
                    "Mon code QR" to {
                        portee.launch {
                            maFiche = horsInterface { app.coeur.moi()?.let { app.coeur.fiche(it.id) } }
                            if (maFiche == null) Toast.makeText(contexte, "Ouvrez d'abord votre fiche, puis « Plus », « C'est moi »", Toast.LENGTH_LONG).show()
                        }
                    },
                    "Groupes" to { ouvrir(Ecran.Groupes) },
                    "Dates à venir" to { ouvrir(Ecran.AVenir) },
                    "Qui recontacter ?" to { ouvrir(Ecran.Recontacter) },
                    "Corbeille" to { ouvrir(Ecran.Corbeille) },
                    // [impl->req~parametres-reunis~1]
                    "Paramètres" to { ouvrir(Ecran.Parametres) },
                ),
                aPart = 2,
            )
        },
    ) {
        // Rien n'est posé avant la lecture : la position retrouvée au retour
        // d'une fiche se perdrait sur une liste vide.
        if (lu != null) {
            ListeContacts(app, lu, choisis, onGroupes = { choisis = it }, retenus, onCocher = { id ->
                val avant = retenus.orEmpty()
                coches = (if (id in avant) avant - id else avant + id).toList()
            }, ouvrir)
        }
    }
}

@Composable
private fun ListeContacts(
    app: OmniContactsApp,
    contenu: ContenuListe,
    choisis: List<String>,
    onGroupes: (List<String>) -> Unit,
    coches: Set<String>?,
    onCocher: (String) -> Unit,
    ouvrir: (Ecran) -> Unit,
) {
    val etat = rememberLazyListState()
    val portee = rememberCoroutineScope()
    val contexte = LocalContext.current
    val balayage = remember { app.balayage }

    fun agir(id: String, geste: Geste) {
        portee.launch {
            val motif = try {
                val fiche = horsInterface { app.coeur.fiche(id) }
                val canal = canalDuGeste(fiche, geste)
                if (canal == null) geste.manque else joindre(app, contexte, fiche, canal)
            } catch (erreur: ErreurFfi) {
                erreur.message
            }
            motif?.let { Toast.makeText(contexte, it, Toast.LENGTH_LONG).show() }
        }
    }

    var repliees by remember { mutableStateOf(app.sectionsRepliees) }
    val elements = remember(contenu.elements, repliees) { replier(contenu.elements, repliees) }
    // Un groupe renommé ou supprimé reste montré tant qu'il filtre, pour pouvoir l'ôter.
    val groupes = contenu.groupes + choisis.filter { it !in contenu.groupes }
    val avant = if (contenu.decisions > 0u) 1 else 0
    val reperes = remember(elements) { reperes(elements) }
    val eloigne by remember { derivedStateOf { etat.firstVisibleItemIndex > 8 } }
    Column(Modifier.fillMaxSize()) {
        // Hors de la liste : le filtre reste sous la main quand elle défile.
        if (groupes.isNotEmpty()) PastillesGroupes(groupes, choisis, onGroupes) { ouvrir(reglageDe(Reglable.GROUPE)) }
        Box(Modifier.fillMaxSize().clip(FORME_BLOC)) {
            LazyColumn(Modifier.fillMaxSize(), state = etat, contentPadding = PaddingValues(bottom = 24.dp)) {
                if (contenu.decisions > 0u) {
                    item(key = "decisions") { BlocDecisions(contenu.decisions) { ouvrir(Ecran.Decisions) } }
                }
                if (elements.isEmpty()) {
                    item(key = "vide") { ListeVide(app.enSynchronisation, onSources = { ouvrir(Ecran.Sources) }.takeIf { choisis.isEmpty() }) }
                }
                items(elements, key = { it.cle }, contentType = { it is ElementListe.Titre }) { element ->
                    when (element) {
                        is ElementListe.Titre -> if (element.repliee == null) {
                            TitreBloc(element.texte)
                        } else {
                            TitreRepliable(
                                element.texte,
                                element.nombre,
                                element.repliee,
                                onAppuiLong = { ouvrir(reglageDe(Reglable.CATEGORIE)) }.takeIf { element.texte in CATEGORIES || element.section.startsWith(SECTION_TRI) },
                            ) {
                                repliees = if (element.repliee) repliees - element.section else repliees + element.section
                                app.sectionsRepliees = repliees
                            }
                        }
                        is ElementListe.Contact -> Box(
                            Modifier.clip(formeLigne(element.premier, element.dernier))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow),
                        ) {
                            val id = element.fiche.id
                            when {
                                coches == null -> LigneBalayable(balayage, onGeste = { agir(id, it) }) { actions ->
                                    LigneContact(
                                        id,
                                        element.fiche.nom,
                                        filet = !element.dernier,
                                        modifier = actions,
                                        onAppuiLong = { onCocher(id) }.takeIf { id != contenu.moi },
                                    ) { ouvrir(Ecran.Fiche(id)) }
                                }
                                // On n'écrit pas à soi-même.
                                id == contenu.moi -> LigneContact(id, element.fiche.nom, filet = !element.dernier, onClick = null)
                                else -> LigneContact(id, element.fiche.nom, filet = !element.dernier, coche = id in coches) { onCocher(id) }
                            }
                        }
                    }
                }
            }
            if (elements.size >= SEUIL_INDEX && reperes.size > 1) {
                IndexInitiales(reperes.map { it.first }, Modifier.align(Alignment.CenterEnd)) { rang ->
                    portee.launch { etat.scrollToItem(reperes[rang].second + avant) }
                }
            }
            if (eloigne) {
                Box(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp).size(44.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .clickable { portee.launch { etat.scrollToItem(0) } },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icones.Haut, contentDescription = "Revenir en haut", Modifier.size(22.dp)) }
            }
        }
    }
}

/** Filtre par groupe, à portée de doigt : plusieurs groupes s'ajoutent, sous-groupes compris. */
@Composable
private fun PastillesGroupes(groupes: List<String>, choisis: List<String>, onGroupes: (List<String>) -> Unit, onRegler: () -> Unit) {
    LazyRow(
        Modifier.fillMaxWidth().padding(bottom = 4.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { PastilleGroupe("Tous", choisis.isEmpty(), onRegler) { onGroupes(emptyList()) } }
        items(groupes) { chemin ->
            val choisi = chemin in choisis
            PastilleGroupe(chemin.replace("/", " › "), choisi, onRegler) { onGroupes(if (choisi) choisis - chemin else choisis + chemin) }
        }
    }
}

/** Pastille d'un filtre. Celle de Material ignore l'appui long : un calque le reçoit, et parle pour elle. */
@Composable
private fun PastilleGroupe(nom: String, choisie: Boolean, onAppuiLong: () -> Unit, onClick: () -> Unit) {
    Box {
        FilterChip(choisie, onClick = {}, label = { Text(nom) }, shape = CircleShape, modifier = Modifier.clearAndSetSemantics {})
        Box(
            Modifier.matchParentSize().clip(CircleShape).combinedClickable(
                role = Role.Checkbox,
                onLongClickLabel = REGLER,
                onLongClick = onAppuiLong,
                onClick = onClick,
            ).semantics {
                contentDescription = nom
                toggleableState = ToggleableState(choisie)
            },
        )
    }
}

/** Coins d'une ligne : arrondis aux extrémités de son bloc. */
internal fun formeLigne(premier: Boolean, dernier: Boolean): RoundedCornerShape {
    val haut = if (premier) RAYON_BLOC else 0.dp
    val bas = if (dernier) RAYON_BLOC else 0.dp
    return RoundedCornerShape(topStart = haut, topEnd = haut, bottomStart = bas, bottomEnd = bas)
}

@Composable
private fun BlocDecisions(nombre: UInt, onVoir: () -> Unit) {
    Bloc {
        Text(
            if (nombre == 1u) "1 doublon ou fusion à vérifier" else "$nombre doublons ou fusions à vérifier",
            fontSize = 17.sp,
            modifier = Modifier.padding(start = MARGE_CONTENU, end = MARGE_CONTENU, top = 18.dp),
        )
        TextButton(onClick = onVoir, modifier = Modifier.align(Alignment.End).padding(end = 12.dp, bottom = 6.dp)) {
            Text("Vérifier", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ListeVide(enSynchronisation: Boolean, onSources: (() -> Unit)?) {
    Column(Modifier.fillMaxWidth().padding(vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (enSynchronisation && onSources != null) {
            Text("Vos contacts arrivent…", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 18.sp)
            return@Column
        }
        Text("Aucun contact", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 18.sp)
        onSources?.let { BoutonPilule("Ajouter une source", it) }
    }
}

/**
 * Index des initiales au bord droit : toucher ou glisser y mène. Il double
 * la recherche et le défilement, seuls annoncés aux lecteurs d'écran.
 */
@Composable
private fun IndexInitiales(lettres: List<String>, modifier: Modifier, onChoix: (Int) -> Unit) {
    var choisie by remember { mutableStateOf<Int?>(null) }
    Row(modifier.fillMaxHeight().padding(vertical = 32.dp).clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically) {
        choisie?.let { rang ->
            Box(
                Modifier.padding(end = 24.dp).size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) { Text(lettres[rang], fontSize = 30.sp, color = MaterialTheme.colorScheme.onPrimary) }
        }
        Column(
            Modifier.width(24.dp).fillMaxHeight()
                .pointerInput(lettres) {
                    fun viser(y: Float) {
                        val rang = rangTouche(y, size.height, lettres.size)
                        if (rang != choisie) {
                            choisie = rang
                            onChoix(rang)
                        }
                    }
                    // Chaque événement compte, lever compris : le détecteur de
                    // glissé ignore ce dernier, et un geste vif s'arrêtait avant.
                    awaitEachGesture {
                        val doigt = awaitFirstDown()
                        doigt.consume()
                        viser(doigt.position.y)
                        do {
                            val suivi = awaitPointerEvent().changes.firstOrNull { it.id == doigt.id } ?: break
                            viser(suivi.position.y)
                            suivi.consume()
                        } while (suivi.pressed)
                        choisie = null
                    }
                },
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Taille fixe : agrandies avec le texte, les dernières lettres sortiraient.
            val corps = with(LocalDensity.current) { 10.dp.toSp() }
            lettres.forEach {
                Text(it, fontSize = corps, lineHeight = corps * 1.1f, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Rang de la lettre sous le doigt. */
private fun rangTouche(y: Float, hauteur: Int, nombre: Int): Int =
    (y / hauteur.coerceAtLeast(1) * nombre).toInt().coerceIn(0, nombre - 1)

/** Barre de recherche : retour, saisie, effacement. */
@Composable
fun RowScope.ChampRecherche(recherche: String, foyer: FocusRequester, retour: () -> Unit, changer: (String) -> Unit) {
    BoutonIcone(Icones.Retour, "Retour", Modifier.padding(start = 10.dp), onClick = retour)
    BasicTextField(
        recherche,
        changer,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 19.sp, color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = Modifier.width(0.dp).weight(1f).focusRequester(foyer).semantics { contentDescription = "Rechercher" },
        decorationBox = { champ ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (recherche.isEmpty()) Text("Rechercher", fontSize = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                champ()
            }
        },
    )
    if (recherche.isNotEmpty()) BoutonIcone(Icones.Fermer, "Effacer la recherche") { changer("") }
}

/** Recherche par nom, numéro ou adresse, et filtre par groupes et par canal. */
@Composable
fun EcranRecherche(app: OmniContactsApp, filtrer: Boolean, ouvrir: (Ecran) -> Unit, retour: () -> Unit) {
    var fiches by remember { mutableStateOf(emptyList<ResumeFicheFfi>()) }
    var recherche by rememberSaveable { mutableStateOf("") }
    var filtre by rememberSaveable(stateSaver = FILTRE_GARDE) { mutableStateOf(FILTRE_VIDE) }
    var choixFiltre by rememberSaveable { mutableStateOf(filtrer) }
    val complet = filtre.copy(recherche = recherche)
    val foyer = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (!filtrer) foyer.requestFocus() }
    LaunchedEffect(complet, app.synchronisations) {
        fiches = horsInterface { if (complet.estActif()) app.coeur.fichesFiltrees(complet) else emptyList() }
    }
    Cadre(titre = "", retour = null, panneau = false, actions = {
        ChampRecherche(recherche, foyer, retour) { recherche = it }
        BoutonIcone(Icones.Filtrer, "Filtrer") { choixFiltre = true }
    }) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            val actifs = filtre.groupes + listOfNotNull(CANAUX_FILTRABLES.firstOrNull { it.first == filtre.canal }?.second)
            if (actifs.isNotEmpty()) {
                item(key = "filtre") {
                    Row(Modifier.padding(start = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Filtre : " + actifs.joinToString(", "), Modifier.weight(1f))
                        TextButton(onClick = { filtre = FILTRE_VIDE }) { Text("Effacer") }
                    }
                }
            }
            if (complet.estActif()) item(key = "nombre") { TitreBloc(if (fiches.isEmpty()) "Aucun contact" else "Contacts (${fiches.size})") }
            itemsIndexed(fiches, key = { _, fiche -> fiche.id }) { rang, fiche ->
                Box(
                    Modifier.clip(formeLigne(rang == 0, rang == fiches.lastIndex))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    LigneContact(fiche.id, fiche.nom, precision = fiche.telephone?.let { avecDrapeau(it) } ?: fiche.email, filet = rang != fiches.lastIndex) {
                        ouvrir(Ecran.Fiche(fiche.id))
                    }
                }
            }
        }
    }
    if (choixFiltre) {
        DialogueFiltre(app, filtre, onAnnuler = { choixFiltre = false }) {
            filtre = it
            choixFiltre = false
        }
    }
}
