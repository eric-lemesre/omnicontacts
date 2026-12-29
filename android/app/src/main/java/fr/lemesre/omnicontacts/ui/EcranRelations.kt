// Relations d'une fiche : grille de portraits des personnes liées, ajout
// et retrait. Les réciproques et les inverses sont
// l'affaire du cœur : cet écran ne fait que demander.
// [impl->req~liens-types~1]
// [impl->req~reciproques-automatiques~1]
// [impl->req~relations-sans-fiche~1]
// [impl->req~relier-une-relation~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.canaux.Numeros.lisible
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import fr.lemesre.omnicontacts.coeur.RelationFfi
import fr.lemesre.omnicontacts.coeur.RelationSansFicheFfi
import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi
import fr.lemesre.omnicontacts.coeur.TypeRelationFfi
import fr.lemesre.omnicontacts.compte.Compte
import kotlinx.coroutines.launch

/** Nombre de fiches proposées à la fois dans le choix de la fiche liée. */
private const val FICHES_PROPOSEES = 8

/** Agrandissement du texte au-delà duquel un rang perd un portrait. */
private const val GRANDE_POLICE = 1.3f

private val PORTRAIT = 61.dp
private val FORME_CASE = RoundedCornerShape(16.dp)

@Composable
fun SectionRelations(app: OmniContactsApp, fiche: FicheFfi, ouvrir: (Ecran) -> Unit, recharger: suspend () -> Unit) {
    val portee = rememberCoroutineScope()
    var ajout by remember { mutableStateOf(false) }
    var gestion by remember { mutableStateOf(false) }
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

    TitreBloc("Relations")
    Bloc {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // Les personnes sans fiche suivent celles qui en ont une ; une dernière
            // case, « Gérer », ferme la grille : elle ajoute et retire.
            val parRang = if (LocalDensity.current.fontScale > GRANDE_POLICE) 3 else 4
            val cases: List<Any?> = fiche.relations + fiche.relationsSansFiche + null
            cases.chunked(parRang).forEach { rang ->
                Row(Modifier.fillMaxWidth()) {
                    rang.forEach { relation ->
                        when (relation) {
                            is RelationFfi -> CaseRelation(
                                relation.libelle,
                                relation.nom,
                                Modifier.weight(1f).clip(FORME_CASE).clickable { ouvrir(Ecran.Fiche(relation.ficheId)) },
                            ) { Portrait(relation.ficheId, relation.nom, PORTRAIT) }
                            is RelationSansFicheFfi -> CaseRelation(
                                relation.libelle,
                                relation.nom,
                                Modifier.weight(1f).clip(FORME_CASE)
                                    .clickable(onClickLabel = "Relier à une fiche") { aRelier = relation },
                            ) { PortraitSansFiche() }
                            else -> CaseGerer(vide = fiche.relations.isEmpty(), Modifier.weight(1f)) {
                                if (fiche.relations.isEmpty()) ajout = true else gestion = true
                            }
                        }
                    }
                    repeat(parRang - rang.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            message?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 10.dp)) }
        }
    }

    if (gestion) {
        DialogueGestion(
            fiche.relations,
            onFermer = { gestion = false },
            onAjouter = {
                gestion = false
                ajout = true
            },
        ) { modifier { app.coeur.delier(fiche.id, it.code, it.ficheId) } }
    }
    aRelier?.let { relation ->
        DialogueReliure(app, fiche.id, relation, onAnnuler = { aRelier = null }) { liee ->
            aRelier = null
            modifier { app.coeur.relier(fiche.id, relation.code, relation.nom, liee) }
        }
    }
    if (ajout) {
        DialogueRelation(app, fiche.id, onAnnuler = { ajout = false }) { nouvelle ->
            ajout = false
            modifier {
                nouvelle.inverse?.let { app.coeur.declarerInverse(nouvelle.code, it) }
                app.coeur.lier(fiche.id, nouvelle.code, nouvelle.ficheId)
            }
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
private fun PortraitSansFiche() {
    Box(
        Modifier.size(PORTRAIT).clip(CircleShape).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icones.Personne,
            contentDescription = null,
            Modifier.size(PORTRAIT * 0.55f),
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

/** Relations d'une fiche, à retirer une à une, ou à compléter. */
@Composable
private fun DialogueGestion(
    relations: List<RelationFfi>,
    onFermer: () -> Unit,
    onAjouter: () -> Unit,
    onRetirer: (RelationFfi) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text("Relations") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                relations.forEach { relation ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${relation.libelle} : ${relation.nom}", Modifier.weight(1f))
                        TextButton(onClick = { onRetirer(relation) }) { Text("Retirer") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onAjouter) { Text("Ajouter") } },
        dismissButton = { TextButton(onClick = onFermer) { Text("Fermer") } },
    )
}

/**
 * Choix d'une relation : un type proposé, ou un libellé nouveau avec son
 * inverse facultatif ; puis la fiche liée, cherchée par son nom.
 */
@Composable
fun DialogueRelation(
    app: OmniContactsApp,
    porteuse: String,
    onAnnuler: () -> Unit,
    initiale: RelationSaisie? = null,
    onConfirmer: (RelationSaisie) -> Unit,
) {
    var types by remember { mutableStateOf(emptyList<TypeRelationFfi>()) }
    var fiches by remember { mutableStateOf(emptyList<ResumeFicheFfi>()) }
    var type by rememberSaveable { mutableStateOf(initiale?.code) }
    var autre by rememberSaveable { mutableStateOf("") }
    var inverse by rememberSaveable { mutableStateOf("") }
    var recherche by rememberSaveable { mutableStateOf("") }
    var lieeId by rememberSaveable { mutableStateOf(initiale?.ficheId) }
    val liee = fiches.firstOrNull { it.id == lieeId }
    LaunchedEffect(porteuse) {
        types = horsInterface { app.coeur.typesRelation() }
        if (initiale != null && type == initiale.code && types.none { it.code == initiale.code }) {
            // Type personnalisé que rien d'autre n'emploie : il se montre sous « Autre… ».
            type = AUTRE
            autre = initiale.libelle
            inverse = initiale.inverse.orEmpty()
        }
        fiches = horsInterface { app.coeur.fiches() }.filter { it.id != porteuse }
    }
    val autreChoisi = type == AUTRE
    val typeRetenu = if (autreChoisi) autre.trim().takeIf { it.isNotEmpty() } else type

    DialogueSaisie(
        onDismissRequest = onAnnuler,
        title = { Text(if (initiale == null) "Ajouter une relation" else "Modifier la relation") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                types.forEach { propose ->
                    LigneChoix(
                        propose.libelle + (propose.inverse?.let { " (inverse : $it)" } ?: ""),
                        type == propose.code,
                    ) { type = propose.code }
                }
                LigneChoix("Autre…", autreChoisi) { type = AUTRE }
                if (autreChoisi) {
                    OutlinedTextField(autre, { autre = it }, label = { Text("Libellé") }, singleLine = true)
                    OutlinedTextField(
                        inverse,
                        { inverse = it },
                        label = { Text("Inverse (facultatif)") },
                        singleLine = true,
                    )
                }
                liee?.let { Text("Fiche liée : ${it.nom}", Modifier.padding(top = 12.dp), fontWeight = FontWeight.Bold) }
                OutlinedTextField(
                    recherche,
                    { recherche = it },
                    label = { Text(if (liee == null) "Fiche liée" else "Choisir une autre fiche") },
                    singleLine = true,
                    modifier = Modifier.padding(top = 12.dp).fillMaxWidth(),
                )
                fiches
                    .filter { recherche.isBlank() || it.nom.contains(recherche.trim(), ignoreCase = true) }
                    .take(FICHES_PROPOSEES)
                    .forEach { proposee ->
                        // Le numéro ou l'adresse distingue deux homonymes.
                        LigneChoix(
                            proposee.nom,
                            lieeId == proposee.id,
                            detail = proposee.telephone?.let { lisible(it) } ?: proposee.email,
                        ) { lieeId = proposee.id }
                    }
            }
        },
        confirmButton = {
            TextButton(
                enabled = typeRetenu != null && liee != null,
                onClick = {
                    val choisi = typeRetenu ?: return@TextButton
                    val fiche = liee ?: return@TextButton
                    val libelle = types.firstOrNull { it.code == choisi }?.libelle ?: choisi
                    val declare = inverse.trim().takeIf { autreChoisi && it.isNotEmpty() }
                    onConfirmer(RelationSaisie(choisi, libelle, declare, fiche.id, fiche.nom))
                },
            ) { Text(if (initiale == null) "Lier" else "Valider") }
        },
        dismissButton = { TextButton(onClick = onAnnuler) { Text("Annuler") } },
    )
}

/**
 * Fiche à laquelle relier une personne que la source ne donne que par son
 * nom : les noms ressemblants d'abord, ou une recherche parmi toutes.
 */
@Composable
private fun DialogueReliure(
    app: OmniContactsApp,
    porteuse: String,
    relation: RelationSansFicheFfi,
    onAnnuler: () -> Unit,
    onConfirmer: (liee: String) -> Unit,
) {
    var ressemblantes by remember { mutableStateOf<List<ResumeFicheFfi>?>(null) }
    var fiches by remember { mutableStateOf(emptyList<ResumeFicheFfi>()) }
    var recherche by rememberSaveable { mutableStateOf("") }
    var liee by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(porteuse, relation) {
        ressemblantes = horsInterface { app.coeur.fichesRessemblantes(porteuse, relation.nom) }
        fiches = horsInterface { app.coeur.fiches() }.filter { it.id != porteuse }
    }
    val proposees = if (recherche.isBlank()) {
        ressemblantes.orEmpty()
    } else {
        fiches.filter { it.nom.contains(recherche.trim(), ignoreCase = true) }
    }.take(FICHES_PROPOSEES)

    DialogueSaisie(
        onDismissRequest = onAnnuler,
        title = { Text("Relier « ${relation.nom} »") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("${relation.libelle} : choisissez sa fiche. Le nom reste tel quel dans la source.")
                OutlinedTextField(
                    recherche,
                    {
                        recherche = it
                        liee = null
                    },
                    label = { Text("Chercher une autre fiche") },
                    singleLine = true,
                    modifier = Modifier.padding(vertical = 12.dp).fillMaxWidth(),
                )
                proposees.forEach { proposee ->
                    // Deux fiches peuvent porter le même nom : le numéro ou l'e-mail les distingue.
                    val detail = proposee.telephone?.let { lisible(it) } ?: proposee.email
                    LigneChoix(proposee.nom + (detail?.let { "\n$it" } ?: ""), liee == proposee.id) { liee = proposee.id }
                }
                if (proposees.isEmpty() && ressemblantes != null) Text("Aucune fiche de ce nom")
            }
        },
        confirmButton = {
            TextButton(enabled = liee != null, onClick = { liee?.let(onConfirmer) }) { Text("Relier") }
        },
        dismissButton = { TextButton(onClick = onAnnuler) { Text("Annuler") } },
    )
}

/** Marqueur du choix « Autre… » : un libellé saisi. */
private const val AUTRE = "\u0000autre"

@Composable
private fun LigneChoix(texte: String, choisi: Boolean, detail: String? = null, choisir: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = choisi, role = Role.RadioButton, onClick = choisir),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = choisi, onClick = null, modifier = Modifier.padding(12.dp))
        Column {
            Text(texte)
            detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
