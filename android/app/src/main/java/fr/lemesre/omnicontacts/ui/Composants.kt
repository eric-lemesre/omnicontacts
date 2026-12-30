// Composants communs aux écrans : cadre au titre repliable, blocs arrondis,
// portraits à l'initiale, menu « Plus » et barre d'actions du bas.
// [impl->req~presentation-des-contacts~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.EtatCleFfi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Hauteur du titre replié. */
private val TITRE_REPLIE = 64.dp

/** Part de la hauteur d'écran que prend le titre déplié. */
private const val PART_TITRE = 0.34f

/** Sous cette hauteur (téléphone couché), le titre ne se déplie pas. */
private val HAUTEUR_DEPLIABLE = 500.dp

/**
 * Cadre d'un écran. Le titre, centré dans l'espace déplié, se replie au
 * défilement ; il n'est déplié d'emblée que si [grandTitre], et peut alors
 * se lire autrement, [titreDeplie]. Le contenu tient
 * dans un seul bloc arrondi si [panneau], sinon il pose les siens.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Cadre(
    titre: String,
    retour: (() -> Unit)? = null,
    grandTitre: Boolean = false,
    titreDeplie: String = titre,
    panneau: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
    barre: @Composable () -> Unit = {},
    contenu: @Composable () -> Unit,
) {
    val densite = LocalDensity.current
    val ecran = with(densite) { LocalWindowInfo.current.containerSize.height.toDp() }
    val deplie = if (titre.isNotEmpty() && ecran >= HAUTEUR_DEPLIABLE) ecran * PART_TITRE else TITRE_REPLIE
    val course = with(densite) { (deplie - TITRE_REPLIE).toPx() }.coerceAtLeast(0f)
    val etat = rememberTopAppBarState(
        initialHeightOffsetLimit = -course,
        initialHeightOffset = if (grandTitre) 0f else -course,
    )
    SideEffect {
        if (etat.heightOffsetLimit != -course) {
            // Un titre connu après coup, ou une rotation, ne déplie pas un titre replié.
            val replie = if (etat.heightOffsetLimit == 0f) !grandTitre else etat.heightOffset <= etat.heightOffsetLimit
            etat.heightOffsetLimit = -course
            if (replie) etat.heightOffset = -course
        }
    }
    val defilement = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(etat)
    Scaffold(
        modifier = Modifier.nestedScroll(defilement.nestedScrollConnection),
        topBar = { EnTete(titre, titreDeplie, etat, deplie, retour, actions) },
        bottomBar = { Box(Modifier.fillMaxWidth().imePadding().navigationBarsPadding()) { barre() } },
    ) { marges ->
        Box(Modifier.padding(marges).padding(horizontal = MARGE_BLOC).fillMaxSize().clip(FORME_BLOC)) {
            if (panneau) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLow)) { contenu() }
            } else {
                contenu()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EnTete(
    titre: String,
    titreDeplie: String,
    etat: TopAppBarState,
    deplie: Dp,
    retour: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
) {
    val hauteur = with(LocalDensity.current) { deplie + etat.heightOffset.toDp() }.coerceAtLeast(TITRE_REPLIE)
    val repli = if (deplie > TITRE_REPLIE) etat.collapsedFraction else 1f
    Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).statusBarsPadding().height(hauteur)) {
        // Déplié ou replié : un seul des deux titres est présent à la fois.
        if (repli < 0.5f) {
            Text(
                titreDeplie,
                fontSize = 36.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = MARGE_CONTENU)
                    .alpha(1f - repli * 2f).semantics { heading() },
            )
        }
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().height(TITRE_REPLIE).padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (retour != null) BoutonIcone(Icones.Retour, "Retour", Modifier.padding(start = 10.dp), onClick = retour)
            // Sans titre, toute la place est aux actions (champ de recherche).
            if (titre.isNotEmpty()) Text(
                titre,
                fontSize = if (retour == null) 24.sp else 21.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = if (retour == null) 28.dp else 4.dp)
                    .alpha((repli * 2f - 1f).coerceIn(0f, 1f))
                    .then(if (repli >= 0.5f) Modifier.semantics { heading() } else Modifier.clearAndSetSemantics {}),
            )
            actions()
        }
    }
}

@Composable
fun BoutonIcone(icone: ImageVector, libelle: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = modifier) { Icon(icone, contentDescription = libelle, Modifier.size(24.dp)) }
}

/** Menu « Plus » : libellé et action de chaque entrée. */
@Composable
fun MenuPlus(entrees: List<Pair<String, () -> Unit>>, aPart: Int = 0) {
    var ouvert by remember { mutableStateOf(false) }
    Box {
        BoutonIcone(Icones.Plus, "Plus d'options") { ouvert = true }
        EntreesMenu(ouvert, entrees, aPart) { ouvert = false }
    }
}

/** Trait pointillé, qui sépare sans couper. */
@Composable
private fun Pointille() {
    val couleur = MaterialTheme.colorScheme.outline
    Canvas(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp).height(1.dp)) {
        val pas = 4.dp.toPx()
        drawLine(
            couleur,
            Offset(0f, size.height / 2),
            Offset(size.width, size.height / 2),
            strokeWidth = size.height,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(pas, pas)),
        )
    }
}

/** Menu déroulant ; un trait pointillé sépare les [aPart] dernières entrées. */
@Composable
fun EntreesMenu(ouvert: Boolean, entrees: List<Pair<String, () -> Unit>>, aPart: Int = 0, onFermer: () -> Unit) {
    DropdownMenu(expanded = ouvert, onDismissRequest = onFermer, shape = RoundedCornerShape(24.dp)) {
        entrees.forEachIndexed { rang, (libelle, action) ->
            if (aPart > 0 && rang == entrees.size - aPart) Pointille()
            DropdownMenuItem(
                text = { Text(libelle, fontSize = 17.sp, fontWeight = FontWeight.Normal, modifier = Modifier.padding(horizontal = 12.dp)) },
                onClick = {
                    onFermer()
                    action()
                },
            )
        }
    }
}

/** Couleurs des portraits, assez soutenues pour une initiale blanche. */
private val TEINTES = listOf(
    Color(0xFFC2574A), Color(0xFF2F7F73), Color(0xFF7059BF), Color(0xFF2F72B0),
    Color(0xFF9A5B1E), Color(0xFF5E7A2A), Color(0xFFAD4C80), Color(0xFF55657A),
)

/** Teinte stable d'une fiche, tirée de son identifiant. */
fun teinte(id: String): Color = TEINTES[Math.floorMod(id.hashCode(), TEINTES.size)]

/** Application dont les portraits montrent les photos ; sans elle, ils portent l'initiale. */
val LocalApplication = staticCompositionLocalOf<OmniContactsApp?> { null }

/** Photo d'une fiche à la taille voulue, lue hors du fil de l'interface ; null sans photo. */
// [impl->req~portrait-du-telephone~1]
@Composable
private fun photo(id: String, taille: Dp): ImageBitmap? {
    val app = LocalApplication.current ?: return null
    val cote = with(LocalDensity.current) { taille.roundToPx() }
    val etat = app.synchronisations
    val image by produceState(app.photos.enMemoire(id, cote, etat), id, cote, etat) {
        value = withContext(Dispatchers.IO) { app.photos.lire(id, cote, etat) }
    }
    return remember(image) { image?.asImageBitmap() }
}

/** Portrait d'une fiche : sa photo, à défaut son initiale sur sa teinte. Décoratif : le nom est toujours écrit à côté. */
@Composable
fun Portrait(id: String, nom: String, taille: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(taille).clip(CircleShape).background(teinte(id)).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        val image = photo(id, taille)
        val lettre = initiale(nom)
        if (image != null) {
            Image(image, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else if (lettre == RUBRIQUE_AUTRES) {
            Icon(Icones.Personne, contentDescription = null, Modifier.size(taille * 0.55f), tint = Color.White)
        } else {
            val corps = with(LocalDensity.current) { (taille * 0.48f).toSp() }
            Text(lettre, color = Color.White, fontSize = corps, lineHeight = corps)
        }
    }
}

/** Fond du gâteau, lisible sur une photo comme sur une teinte. */
private val FOND_GATEAU = Color(0xFFC2185B)

/** Fonds de la clé : vérifiée par l'utilisateur, seulement trouvée, ou expirée. */
private val FOND_CLE_VERIFIEE = Color(0xFF14804A)
private val FOND_CLE = Color(0xFF5F6368)
private val FOND_CLE_EXPIREE = Color(0xFFB3401A)

/** Pastille au bord d'un portrait. */
@Composable
private fun Pastille(icone: ImageVector, description: String, fond: Color, taille: Dp, modifier: Modifier) {
    Box(
        modifier.size(taille * 0.3f + 6.dp).clip(CircleShape).background(fond).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Icon(icone, contentDescription = null, Modifier.size(taille * 0.2f + 5.dp), tint = Color.White) }
}

/** Portrait qui porte une clé à gauche si l'on a celle de cette personne, et un gâteau à droite quand sa date se rappelle, et pas celles de toutes. */
// [impl->req~icone-de-cle~1]
// [impl->req~gateau-des-rappeles~1]
@Composable
fun PortraitMarque(id: String, nom: String, taille: Dp, modifier: Modifier = Modifier) {
    val marque = id in LocalApplication.current?.marquees.orEmpty()
    Box {
        Portrait(id, nom, taille, modifier)
        if (marque) {
            Pastille(Icones.Gateau, "Date rappelée", FOND_GATEAU, taille, Modifier.align(Alignment.BottomEnd).offset(4.dp, 2.dp))
        }
        LocalApplication.current?.clesConnues?.get(id)?.let { etat ->
            val (description, fond) = when (etat) {
                EtatCleFfi.VERIFIEE -> "Clé de chiffrement vérifiée" to FOND_CLE_VERIFIEE
                EtatCleFfi.A_VERIFIER -> "Clé de chiffrement à vérifier" to FOND_CLE
                EtatCleFfi.EXPIREE -> "Clé de chiffrement expirée" to FOND_CLE_EXPIREE
            }
            Pastille(Icones.Cle, description, fond, taille, Modifier.align(Alignment.BottomStart).offset((-4).dp, 2.dp))
        }
    }
}

/** Titre gris au-dessus d'un bloc. */
@Composable
fun TitreBloc(texte: String, onAppuiLong: (() -> Unit)? = null) {
    Text(
        texte,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.appuiLong(onAppuiLong).padding(start = 18.dp, top = 12.dp, bottom = 4.dp).semantics { heading() },
    )
}

/** Titre d'un bloc que l'on replie ou déplie ; replié, il dit combien il en cache. */
// [impl->req~sections-repliables~2]
@Composable
fun TitreRepliable(texte: String, nombre: Int, replie: Boolean, onAppuiLong: (() -> Unit)? = null, basculer: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(FORME_BLOC)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = if (replie) "Déplier" else "Replier",
                onLongClickLabel = REGLER.takeIf { onAppuiLong != null },
                onLongClick = onAppuiLong,
                onClick = basculer,
            )
            .semantics { stateDescription = if (replie) "Repliée" else "Dépliée" }
            .heightIn(min = 48.dp).padding(start = 18.dp, end = 26.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (replie) "$texte ($nombre)" else texte,
            Modifier.weight(1f).semantics { heading() },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Icon(
            if (replie) Icones.Deplier else Icones.Replier,
            contentDescription = null,
            Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Bloc arrondi. */
@Composable
fun Bloc(modifier: Modifier = Modifier, contenu: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(FORME_BLOC).background(MaterialTheme.colorScheme.surfaceContainerLow),
        content = contenu,
    )
}

/** Type d'une valeur, au-dessus d'elle, à toucher pour en choisir un autre. */
@Composable
fun EtiquetteMenu(texte: String, entrees: List<Pair<String, () -> Unit>>) {
    var ouvert by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.heightIn(min = 48.dp).clickable(role = Role.DropdownList, onClickLabel = "Changer le type") { ouvert = true }
                .padding(start = 16.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(texte, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Icon(
                Icones.Deplier,
                contentDescription = null,
                Modifier.padding(start = 6.dp).size(14.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        EntreesMenu(ouvert, entrees) { ouvert = false }
    }
}

/** Filet entre deux lignes d'un bloc. */
@Composable
fun Filet(debut: Dp = 20.dp) {
    HorizontalDivider(Modifier.padding(start = debut, end = MARGE_CONTENU))
}

/** Contact dans une liste : portrait, nom, précision facultative ; [coche] : choisi ou non pendant une sélection. */
@Composable
fun LigneContact(
    id: String,
    nom: String,
    filet: Boolean,
    modifier: Modifier = Modifier,
    precision: String? = null,
    coche: Boolean? = null,
    onAppuiLong: (() -> Unit)? = null,
    onClick: (() -> Unit)?,
) {
    val toucher = when {
        onClick == null -> Modifier
        coche != null -> Modifier.toggleable(coche, role = Role.Checkbox) { onClick() }
        else ->
            Modifier.combinedClickable(onLongClickLabel = "Choisir".takeIf { onAppuiLong != null }, onLongClick = onAppuiLong, onClick = onClick)
    }
    Column(modifier.fillMaxWidth().then(toucher)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(start = 18.dp, end = MARGE_CONTENU, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            coche?.let { Checkbox(it, onCheckedChange = null, Modifier.padding(end = 16.dp)) }
            PortraitMarque(id, nom, 36.dp)
            Column(Modifier.padding(start = 16.dp)) {
                Text(nom.ifBlank { "(sans nom)" }, fontSize = 18.sp)
                precision?.let { Text(it, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        if (filet) Filet(debut = 70.dp)
    }
}

/** Bouton arrondi centré, pour ouvrir le détail d'une fiche. */
@Composable
fun BoutonPilule(texte: String, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
        Text(
            texte,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 24.dp, vertical = 12.dp),
        )
    }
}

/** Action de la barre du bas : icône et libellé. */
@Composable
fun RowScope.ActionBasse(icone: ImageVector, libelle: String, actif: Boolean = true, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f).clip(FORME_BLOC).clickable(enabled = actif, role = Role.Button, onClick = onClick)
            .alpha(if (actif) 1f else 0.4f).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icone, contentDescription = null, Modifier.size(24.dp))
        Text(libelle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Barre d'actions au bas de l'écran. */
@Composable
fun BarreBasse(contenu: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = MARGE_BLOC),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
        content = contenu,
    )
}

/** Bloc où choisir une valeur parmi plusieurs, dans une liste déroulante. */
@Composable
fun <T> BlocChoix(titre: String, choix: List<T>, choisi: T, nom: (T) -> String, onChoix: (T) -> Unit) {
    Bloc { ListeDeroulante(titre, choix, choisi, nom, onChoix) }
}
