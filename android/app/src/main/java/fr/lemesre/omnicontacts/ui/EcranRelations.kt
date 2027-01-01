// Relations d'une fiche : grille de portraits des personnes liées, ajout,
// modification et retrait. Les réciproques et les inverses sont
// l'affaire du cœur : cet écran ne fait que demander.
// [impl->req~liens-types~1]
// [impl->req~reciproques-automatiques~2]
// [impl->req~relations-sans-fiche~1]
// [impl->req~relier-une-relation~1]
package fr.lemesre.omnicontacts.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.canaux.Numeros.avecDrapeau
import fr.lemesre.omnicontacts.coeur.CategorieFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import fr.lemesre.omnicontacts.coeur.RelationFfi
import fr.lemesre.omnicontacts.coeur.RelationSaisieFfi
import fr.lemesre.omnicontacts.coeur.RelationSansFicheFfi
import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi
import fr.lemesre.omnicontacts.coeur.SaisieFicheFfi
import fr.lemesre.omnicontacts.coeur.TypeRelationFfi
import fr.lemesre.omnicontacts.compte.Compte
import kotlinx.coroutines.launch

/** Nombre de fiches montrées à la fois dans le choix de la fiche liée. */
private const val FICHES_PROPOSEES = 20

/** Agrandissement du texte au-delà duquel un rang perd un portrait. */
private const val GRANDE_POLICE = 1.3f

private val PORTRAIT = 61.dp
private val FORME_CASE = RoundedCornerShape(16.dp)

@Composable
fun SectionRelations(app: OmniContactsApp, fiche: FicheFfi, ouvrir: (Ecran) -> Unit, recharger: suspend () -> Unit) {
    val portee = rememberCoroutineScope()
    var ajout by remember { mutableStateOf(false) }
    var gestion by remember { mutableStateOf(false) }
    var modifiee by remember { mutableStateOf<RelationFfi?>(null) }
    var aRelier by remember { mutableStateOf<RelationSansFicheFfi?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    /** Appel au cœur qui modifie des relations, puis rechargement. */
    fun modifier(appel: () -> Unit) {
        portee.launch {
            message = try {
                horsInterface(appel)
                null
            } catch (erreur: ErreurFfi) {
                erreur.message
            }
            recharger()
            if (message == null) Compte.synchroniser()
        }
    }

    val sansRelation = fiche.relations.isEmpty() && fiche.relationsSansFiche.isEmpty()
    val regler = { ouvrir(reglageDe(Reglable.RELATION)) }
    TitreBloc("Relations", regler)
    val rangees = ranger(fiche, app.voletsRelations)
    val montrees = rangees.filter { it.volet != Volet.MASQUE }
    // Catégories dont l'état diffère du réglage, le temps de cette visite.
    var basculees by rememberSaveable(fiche.id) { mutableStateOf(emptyList<String>()) }

    /** Une case du bloc ; null pour « Gérer », qui ajoute et retire. */
    @Composable
    fun RowScope.Case(relation: Any?) = when (relation) {
        is RelationFfi -> CaseRelation(
            relation.libelle,
            relation.nom,
            Modifier.weight(1f).clip(FORME_CASE).clickable { ouvrir(Ecran.Fiche(relation.ficheId)) },
        ) { Portrait(relation.ficheId, relation.nom, PORTRAIT) }
        is RelationSansFicheFfi -> CaseRelation(
            relation.libelle,
            relation.nom,
            Modifier.weight(1f).clip(FORME_CASE).clickable(onClickLabel = "Relier à une fiche") { aRelier = relation },
        ) { PortraitSansFiche() }
        else -> CaseGerer(vide = sansRelation, Modifier.weight(1f)) { if (sansRelation) ajout = true else gestion = true }
    }

    @Composable
    fun Grille(cases: List<Any?>) = Bloc {
        val parRang = if (LocalDensity.current.fontScale > GRANDE_POLICE) 3 else 4
        Column(Modifier.padding(horizontal = 14.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            cases.chunked(parRang).forEach { rang ->
                Row(Modifier.fillMaxWidth()) {
                    rang.forEach { Case(it) }
                    repeat(parRang - rang.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    montrees.forEach { (categorie, relations, volet) ->
        val repliee = (volet == Volet.REPLIE) != (categorie.name in basculees)
        TitreRepliable(libelle(categorie), relations.size, repliee, regler) {
            basculees = if (categorie.name in basculees) basculees - categorie.name else basculees + categorie.name
        }
        if (!repliee) Grille(relations)
    }
    Grille(listOf(null))
    val masquees = rangees.filter { it.volet == Volet.MASQUE }
    if (masquees.isNotEmpty()) Aide("Masquées ici : ${masquees.joinToString(", ") { "${libelle(it.categorie)} (${it.relations.size})" }}")
    message?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = MARGE_CONTENU)) }

    /** Pose [nouvelle] à la place de [ancienne], ou à la suite, en une seule écriture. */
    fun poser(ancienne: RelationFfi?, nouvelle: RelationSaisie) {
        if (ancienne?.code == nouvelle.code && ancienne.ficheId == nouvelle.ficheId && nouvelle.inverse == null) return
        val rien = SaisieFicheFfi(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        modifier {
            app.coeur.enregistrerFiche(
                fiche.id,
                rien.copy(
                    relationsRetirees = listOfNotNull(ancienne).map { RelationSaisieFfi(it.code, null, it.ficheId) },
                    relationsAjoutees = listOf(RelationSaisieFfi(nouvelle.code, nouvelle.inverse, nouvelle.ficheId)),
                ),
            )
        }
    }

    if (gestion) {
        EcranGestion(
            fiche,
            message,
            onFermer = { gestion = false },
            onAjouter = { ajout = true },
            onRelier = { aRelier = it },
            onModifier = { modifiee = it },
        ) { modifier { app.coeur.delier(fiche.id, it.code, it.ficheId) } }
    }
    aRelier?.let { relation ->
        EcranReliure(app, fiche.id, relation, onAnnuler = { aRelier = null }) { liee ->
            aRelier = null
            modifier { app.coeur.relier(fiche.id, relation.code, relation.nom, liee) }
        }
    }
    if (ajout) {
        EcranRelation(app, fiche.id, onAnnuler = { ajout = false }) { nouvelle ->
            ajout = false
            poser(null, nouvelle)
        }
    }
    modifiee?.let { ancienne ->
        val avant = RelationSaisie(ancienne.code, ancienne.libelle, null, ancienne.ficheId, ancienne.nom)
        EcranRelation(app, fiche.id, onAnnuler = { modifiee = null }, initiale = avant) { nouvelle ->
            modifiee = null
            poser(ancienne, nouvelle)
        }
    }
}

/** Personne liée : son portrait, le lien, puis son nom. */
@Composable
private fun CaseRelation(libelle: String, nom: String, modifier: Modifier, portrait: @Composable () -> Unit) {
    Column(
        modifier.semantics(mergeDescendants = true) {}.padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        portrait()
        Text(
            libelle,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        // Deux lignes : coupés à une seule, les prénoms d'une même famille se confondent.
        Text(
            nom,
            fontSize = 14.sp,
            lineHeight = 17.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Portrait neutre : la personne n'a pas encore de fiche reliée. Décoratif. */
@Composable
private fun PortraitSansFiche(taille: Dp = PORTRAIT) {
    Box(
        Modifier.size(taille).clip(CircleShape).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icones.Personne,
            contentDescription = null,
            Modifier.size(taille * 0.55f),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CaseGerer(vide: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(FORME_CASE).clickable(role = Role.Button, onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(PORTRAIT).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) { Icon(if (vide) Icones.Ajouter else Icones.Modifier, contentDescription = null, Modifier.size(24.dp)) }
        Text(if (vide) "Ajouter" else "Gérer", fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Relations d'une fiche : un crayon pour modifier chacune, une poubelle pour la retirer. */
@Composable
private fun EcranGestion(
    fiche: FicheFfi,
    message: String?,
    onFermer: () -> Unit,
    onAjouter: () -> Unit,
    onRelier: (RelationSansFicheFfi) -> Unit,
    onModifier: (RelationFfi) -> Unit,
    onRetirer: (RelationFfi) -> Unit,
) {
    var aRetirer by remember { mutableStateOf<RelationFfi?>(null) }
    PleinEcran(onFermer) {
        Cadre(titre = "Relations", retour = onFermer, panneau = false) {
            Blocs {
                message?.let { Refus(it) }
                Bloc {
                    fiche.relations.forEachIndexed { rang, relation ->
                        if (rang > 0) Filet(debut = 76.dp)
                        LigneRelation(relation.libelle, relation.nom, { Portrait(relation.ficheId, relation.nom, 40.dp) }) {
                            BoutonModifier("Modifier ${relation.libelle} ${relation.nom}") { onModifier(relation) }
                            BoutonRetirer("Retirer ${relation.libelle} ${relation.nom}") { aRetirer = relation }
                        }
                    }
                    fiche.relationsSansFiche.forEachIndexed { rang, relation ->
                        if (rang > 0 || fiche.relations.isNotEmpty()) Filet(debut = 76.dp)
                        LigneRelation(relation.libelle, relation.nom, { PortraitSansFiche(40.dp) }) {
                            BoutonModifier("Relier ${relation.nom} à une fiche") { onRelier(relation) }
                        }
                    }
                    if (fiche.relations.isNotEmpty() || fiche.relationsSansFiche.isNotEmpty()) Filet()
                    LigneAction("Ajouter une relation", action = onAjouter)
                }
            }
        }
        aRetirer?.let { relation ->
            Confirmation(
                "Retirer ${relation.nom} ?",
                "Le lien « ${relation.libelle} » disparaît des deux fiches ; les fiches restent.",
                "Retirer",
                onFermer = { aRetirer = null },
                retrait = true,
            ) { onRetirer(relation) }
        }
    }
}

@Composable
private fun LigneRelation(libelle: String, nom: String, portrait: @Composable () -> Unit, actions: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        portrait()
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(libelle, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(nom, fontSize = 18.sp)
        }
        actions()
    }
}

/**
 * Création ou modification d'une relation : le lien dans une liste
 * déroulante, ou un libellé nouveau avec son inverse facultatif ; puis la
 * personne, cherchée par son nom.
 */
@Composable
fun EcranRelation(
    app: OmniContactsApp,
    porteuse: String,
    onAnnuler: () -> Unit,
    initiale: RelationSaisie? = null,
    onConfirmer: (RelationSaisie) -> Unit,
) {
    var types by remember { mutableStateOf(emptyList<TypeRelationFfi>()) }
    var fiches by remember { mutableStateOf(emptyList<ResumeFicheFfi>()) }
    var type by rememberSaveable { mutableStateOf(initiale?.code) }
    // [impl->req~categories-de-liens~1]
    var categorie by rememberSaveable { mutableStateOf(CategorieFfi.FAMILLE) }
    var autre by rememberSaveable { mutableStateOf("") }
    var inverse by rememberSaveable { mutableStateOf("") }
    var lieeId by rememberSaveable { mutableStateOf(initiale?.ficheId) }
    var touchee by rememberSaveable { mutableStateOf(false) }
    val liee = fiches.firstOrNull { it.id == lieeId }
    LaunchedEffect(porteuse) {
        types = horsInterface { app.coeur.typesRelation() }
        // Une source peut écrire autrement un type proposé (« DOMESTIC_PARTNER ») : le libellé les rapproche.
        if (type == initiale?.code) type = types.firstOrNull { it.code == type || it.libelle == initiale?.libelle }?.code ?: type
        if (initiale != null && type == initiale.code && types.none { it.code == initiale.code }) {
            // Type personnalisé que rien d'autre n'emploie : il se montre sous « Autre… ».
            type = AUTRE
            autre = initiale.libelle
            inverse = initiale.inverse.orEmpty()
        }
        if (!touchee) types.firstOrNull { it.code == type }?.let { categorie = it.categorie }
        fiches = horsInterface { app.coeur.fiches() }.filter { it.id != porteuse }
    }
    val autreChoisi = type == AUTRE
    val typeRetenu = if (autreChoisi) autre.trim().takeIf { it.isNotEmpty() } else type

    EcranSaisie(
        titre = if (initiale == null) "Ajouter une relation" else "Modifier la relation",
        valide = typeRetenu != null && liee != null,
        modifiee = touchee,
        onAnnuler = onAnnuler,
        action = "Valider",
        onValider = {
            if (typeRetenu != null && liee != null) {
                val libelle = types.firstOrNull { it.code == typeRetenu }?.libelle ?: typeRetenu
                val declare = inverse.trim().takeIf { autreChoisi && it.isNotEmpty() }
                onConfirmer(RelationSaisie(typeRetenu, libelle, declare, liee.id, liee.nom))
            }
        },
    ) {
        Bloc {
            ListeDeroulante("Catégorie", CategorieFfi.entries, categorie, ::libelle) {
                if (it != categorie && type != AUTRE) type = null
                categorie = it
                touchee = true
            }
            Filet()
            ListeDeroulante(
                "Lien",
                types.filter { it.categorie == categorie }.map { it.code } + AUTRE,
                type.takeIf { types.isNotEmpty() },
                { code -> types.firstOrNull { it.code == code }?.libelle ?: "Autre…" },
            ) {
                type = it
                touchee = true
            }
            if (autreChoisi) {
                Filet()
                ChampBloc(autre, "Libellé (parrain, voisin…)") {
                    autre = it
                    touchee = true
                }
                Filet()
                ChampBloc(inverse, "Lien inverse (facultatif)") {
                    inverse = it
                    touchee = true
                }
            }
        }
        types.firstOrNull { it.code == type }?.inverse?.let {
            Aide("Sur l'autre fiche, le même lien se lira « $it ».")
        }
        ChoixPersonne(app, porteuse, emptyList(), liee) {
            lieeId = it?.id
            touchee = true
        }
    }
}

/**
 * Fiches trouvées, celles dont un mot du nom commence par la [recherche] en
 * tête : « Lise » passe avant toutes les « Élise », qui la contiennent.
 */
fun debutsDeMotDAbord(fiches: List<ResumeFicheFfi>, recherche: String): List<ResumeFicheFfi> {
    val cherche = " " + mots(recherche).joinToString(" ")
    return fiches.sortedByDescending { (" " + mots(it.nom).joinToString(" ")).contains(cherche) }
}

/** Personne à relier à [porteuse] : celle qui est choisie, ou une recherche ; sans rien écrire, les [proposees]. */
@Composable
private fun ChoixPersonne(
    app: OmniContactsApp,
    porteuse: String,
    proposees: List<ResumeFicheFfi>,
    choisie: ResumeFicheFfi?,
    onChoix: (ResumeFicheFfi?) -> Unit,
) {
    var recherche by rememberSaveable { mutableStateOf("") }
    var trouvees by remember { mutableStateOf<List<ResumeFicheFfi>?>(null) }
    var visibles by remember(recherche) { mutableIntStateOf(FICHES_PROPOSEES) }
    val contexte = LocalContext.current
    LaunchedEffect(recherche, porteuse) {
        trouvees = if (recherche.isBlank()) {
            null
        } else {
            try {
                horsInterface { debutsDeMotDAbord(app.coeur.fichesFiltrees(FILTRE_VIDE.copy(recherche = recherche)), recherche) }
                    .filter { it.id != porteuse }
            } catch (erreur: ErreurFfi) {
                Toast.makeText(contexte, erreur.message, Toast.LENGTH_LONG).show()
                null
            }
        }
    }
    // Le numéro ou l'e-mail distingue deux homonymes.
    val precision = { fiche: ResumeFicheFfi -> fiche.telephone?.let { avecDrapeau(it) } ?: fiche.email }
    TitreBloc("Personne")
    Bloc {
        if (choisie != null) {
            Row(Modifier.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                LigneContact(choisie.id, choisie.nom, filet = false, Modifier.weight(1f), precision(choisie), onClick = null)
                BoutonModifier("Choisir une autre personne") { onChoix(null) }
            }
            return@Bloc
        }
        ChampBloc(recherche, "Rechercher un contact") { recherche = it }
        val toutes = if (recherche.isBlank()) proposees else trouvees.orEmpty()
        val montrees = toutes.take(visibles)
        montrees.forEachIndexed { rang, fiche ->
            LigneContact(fiche.id, fiche.nom, filet = rang != montrees.lastIndex, precision = precision(fiche)) { onChoix(fiche) }
        }
        if (toutes.size > montrees.size) {
            TextButton(onClick = { visibles += FICHES_PROPOSEES }, Modifier.fillMaxWidth()) {
                Text("Montrer la suite (${toutes.size - montrees.size})")
            }
        }
        if (recherche.isNotBlank() && trouvees?.isEmpty() == true) {
            Text("Aucun contact trouvé", Modifier.padding(horizontal = MARGE_CONTENU, vertical = 14.dp))
        }
    }
}

/**
 * Fiche à laquelle relier une personne que la source ne donne que par son
 * nom : les noms ressemblants d'abord, ou une recherche parmi toutes.
 */
@Composable
private fun EcranReliure(
    app: OmniContactsApp,
    porteuse: String,
    relation: RelationSansFicheFfi,
    onAnnuler: () -> Unit,
    onConfirmer: (liee: String) -> Unit,
) {
    var ressemblantes by remember { mutableStateOf(emptyList<ResumeFicheFfi>()) }
    var fiches by remember { mutableStateOf(emptyList<ResumeFicheFfi>()) }
    var lieeId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(porteuse, relation) {
        ressemblantes = horsInterface { app.coeur.fichesRessemblantes(porteuse, relation.nom) }
        fiches = horsInterface { app.coeur.fiches() }.filter { it.id != porteuse }
    }
    val liee = fiches.firstOrNull { it.id == lieeId }
    EcranSaisie(
        titre = "Relier « ${relation.nom} »",
        valide = liee != null,
        modifiee = false,
        onAnnuler = onAnnuler,
        action = "Relier",
        onValider = { liee?.let { onConfirmer(it.id) } },
    ) {
        Aide("${relation.libelle} : choisissez sa fiche. Le nom reste tel quel dans la source.")
        ChoixPersonne(app, porteuse, ressemblantes, liee) { lieeId = it?.id }
    }
}

/** Marqueur du choix « Autre… » : un libellé saisi. */
private const val AUTRE = "\u0000autre"
