// Saisie d'une fiche, existante ou nouvelle : un bloc par nature
// d'information, chaque valeur sous son type, « − » pour la retirer et
// « Ajouter » pour une autre. Rien n'est écrit avant « Enregistrer », et tout
// s'écrit d'un coup ; une fiche nouvelle abandonnée n'existe pas.
// [impl->req~consultation-avant-edition~1]
// [impl->req~edition-par-blocs~1]
package fr.lemesre.unicontacts.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.unicontacts.Enregistrement
import fr.lemesre.unicontacts.UnicontactsApp
import fr.lemesre.unicontacts.coeur.ChampFfi
import fr.lemesre.unicontacts.coeur.ErreurFfi
import fr.lemesre.unicontacts.compte.Compte
import java.util.UUID
import kotlinx.coroutines.launch

/** Champs montrés seulement sous « Plus », sauf s'ils sont renseignés. */
private val RARES = listOf(ChampFfi.ORGANISATION, ChampFfi.FONCTION, ChampFfi.URL, ChampFfi.NOTE)

private fun icone(champ: ChampFfi): ImageVector = when (champ) {
    ChampFfi.TELEPHONE -> Icones.Telephone
    ChampFfi.EMAIL -> Icones.Email
    ChampFfi.ADRESSE -> Icones.Lieu
    ChampFfi.ORGANISATION, ChampFfi.FONCTION -> Icones.Travail
    ChampFfi.URL -> Icones.Lien
    ChampFfi.NOTE -> Icones.Note
    else -> Icones.Personne
}

private fun ajouter(champ: ChampFfi): String = when (champ) {
    ChampFfi.TELEPHONE -> "Ajouter un numéro"
    ChampFfi.EMAIL -> "Ajouter une adresse e-mail"
    ChampFfi.ADRESSE -> "Ajouter une adresse"
    else -> "Ajouter un site web"
}

private fun clavier(champ: ChampFfi): KeyboardOptions = when (champ) {
    ChampFfi.TELEPHONE -> KeyboardOptions(keyboardType = KeyboardType.Phone)
    ChampFfi.EMAIL -> KeyboardOptions(keyboardType = KeyboardType.Email)
    ChampFfi.URL -> KeyboardOptions(keyboardType = KeyboardType.Uri)
    ChampFfi.NOTE, ChampFfi.ADRESSE -> KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
    else -> KeyboardOptions(capitalization = KeyboardCapitalization.Words)
}

@Composable
fun EcranEdition(app: UnicontactsApp, id: String?, retour: () -> Unit, onEnregistree: (String) -> Unit) {
    // La saisie survit à une rotation : elle n'est pas encore écrite.
    var initiale by rememberSaveable { mutableStateOf(if (id == null) saisieInitiale(null) else null) }
    var saisie by rememberSaveable { mutableStateOf(initiale) }
    var abandon by rememberSaveable { mutableStateOf(false) }
    // Reconnaît l'enregistrement de cette saisie, même après une rotation.
    val cle = rememberSaveable { UUID.randomUUID().toString() }
    val enregistrement = app.enregistrement?.takeIf { it.saisie == cle }
    val enCours = enregistrement != null && enregistrement.refus == null
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(enregistrement) {
        enregistrement?.refus?.let { message = it }
        enregistrement?.fiche?.let {
            app.enregistrement = null
            onEnregistree(it)
        }
    }
    LaunchedEffect(id) {
        if (id != null && initiale == null) {
            try {
                initiale = saisieInitiale(horsInterface { app.coeur.fiche(id) })
                saisie = initiale
            } catch (erreur: ErreurFfi) {
                message = erreur.message
            }
        }
    }
    val changements = initiale?.let { avant -> saisie?.let { changements(avant, it) } }
    val quitter = {
        when {
            enCours -> Unit
            changements == null -> retour()
            else -> abandon = true
        }
    }
    BackHandler(onBack = quitter)

    fun enregistrer() {
        val aEcrire = changements ?: return retour()
        message = null
        app.enregistrement = Enregistrement(cle)
        app.portee.launch {
            app.enregistrement = try {
                val enregistree = horsInterface { app.coeur.enregistrerFiche(id, aEcrire) }
                Compte.synchroniser()
                Enregistrement(cle, fiche = enregistree)
            } catch (erreur: ErreurFfi) {
                Enregistrement(cle, refus = erreur.message)
            }
        }
    }

    Cadre(
        titre = if (id == null) "Nouveau contact" else "Modifier",
        retour = quitter,
        panneau = false,
        barre = {
            BarreBasse {
                TextButton(onClick = quitter, Modifier.weight(1f)) {
                    Text("Annuler", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = ::enregistrer, Modifier.weight(1f), enabled = !enCours && initiale != null) {
                    Text("Enregistrer", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
    ) {
        Column(Modifier.fillMaxSize()) {
            // Hors du défilement : un refus se voit où qu'on soit dans la fiche.
            message?.let {
                Text(it, Modifier.padding(horizontal = MARGE_CONTENU, vertical = 8.dp), color = MaterialTheme.colorScheme.error)
            }
            saisie?.let { courante -> Formulaire(app, id, courante) { saisie = it } }
        }
    }

    if (abandon) {
        AlertDialog(
            onDismissRequest = { abandon = false },
            title = { Text("Abandonner les modifications ?") },
            confirmButton = {
                TextButton(onClick = {
                    abandon = false
                    retour()
                }) { Text("Abandonner") }
            },
            dismissButton = { TextButton(onClick = { abandon = false }) { Text("Continuer la saisie") } },
        )
    }
}

@Composable
private fun Formulaire(app: UnicontactsApp, id: String?, saisie: Saisie, changer: (Saisie) -> Unit) {
    var nomDetaille by rememberSaveable { mutableStateOf(false) }
    // Champs rares ouverts : ils le restent si on les vide en cours de saisie.
    var tout by rememberSaveable { mutableStateOf(false) }
    val renseignes = remember(id) { RARES.filter(saisie::renseigne) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            Portrait(id.orEmpty(), saisie.lignes(ChampFfi.NOM_AFFICHE).firstOrNull()?.parties?.firstOrNull().orEmpty(), 100.dp)
        }
        BlocSaisie(Icones.Personne) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { ChampUnique(ChampFfi.NOM_AFFICHE, saisie, changer) }
                BoutonIcone(
                    if (nomDetaille) Icones.Replier else Icones.Deplier,
                    if (nomDetaille) "Masquer le nom détaillé" else "Afficher le nom détaillé",
                ) { nomDetaille = !nomDetaille }
            }
            if (nomDetaille) ChampUnique(ChampFfi.NOM_STRUCTURE, saisie, changer)
        }
        BlocValeurs(ChampFfi.TELEPHONE, saisie, changer)
        BlocValeurs(ChampFfi.EMAIL, saisie, changer)
        BlocGroupes(app, saisie, changer)
        BlocValeurs(ChampFfi.ADRESSE, saisie, changer)
        BlocDates(saisie, changer)
        BlocRelations(app, id.orEmpty(), saisie, changer)
        RARES.filter { tout || it in renseignes }.forEach { champ ->
            if (multivalue(champ)) {
                BlocValeurs(champ, saisie, changer)
            } else {
                BlocSaisie(icone(champ)) { ChampUnique(champ, saisie, changer) }
            }
        }
        if (!tout && renseignes.size < RARES.size) BoutonPilule("Plus de champs") { tout = true }
    }
}

/** Bloc du formulaire : son icône à gauche, son contenu aligné à droite d'elle. */
@Composable
fun BlocSaisie(icone: ImageVector, contenu: @Composable () -> Unit) {
    Bloc {
        Row(Modifier.padding(start = MARGE_CONTENU, end = 8.dp)) {
            Icon(
                icone,
                contentDescription = null,
                Modifier.padding(top = 16.dp).size(24.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(Modifier.weight(1f).padding(vertical = 4.dp)) { contenu() }
        }
    }
}

/** Champ à une seule valeur, en une ou plusieurs parties. */
@Composable
private fun ChampUnique(champ: ChampFfi, saisie: Saisie, changer: (Saisie) -> Unit) {
    val ligne = saisie.lignes(champ).firstOrNull() ?: ligneVide(champ)
    ChampsLigne(champ, ligne, if (champ == ChampFfi.NOM_AFFICHE) "Nom" else nomCourt(champ), detaille = true) {
        changer(saisie.avec(champ, listOf(it)))
    }
}

/** Valeurs d'un champ multiple, chacune sous son type, puis de quoi en ajouter une. */
@Composable
private fun BlocValeurs(champ: ChampFfi, saisie: Saisie, changer: (Saisie) -> Unit) {
    val lignes = saisie.lignes(champ)
    var detaille by rememberSaveable { mutableStateOf(false) }
    // Rang de la ligne qui vient d'être ajoutée : la frappe doit y aller, non dans le champ précédent.
    var ajoutee by remember { mutableStateOf<Int?>(null) }
    BlocSaisie(icone(champ)) {
        lignes.forEachIndexed { rang, ligne ->
            fun remplacer(nouvelle: LigneSaisie) =
                changer(saisie.avec(champ, lignes.mapIndexed { place, l -> if (place == rang) nouvelle else l }))
            if (rang > 0) Filet(debut = 16.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    ChoixType(champ, ligne) { remplacer(it) }
                    ChampsLigne(champ, ligne, nomCourt(champ), detaille, foyer = rang == ajoutee) { remplacer(it) }
                }
                BoutonRetirer("Retirer ${nomCourt(champ).lowercase()} ${rang + 1}") {
                    ajoutee = null
                    changer(saisie.avec(champ, lignes.filterIndexed { place, _ -> place != rang }))
                }
            }
        }
        if (lignes.isNotEmpty() && parties(champ).any { it.detail }) {
            LigneAction(if (detaille) "Moins de détails" else "Plus de détails", if (detaille) Icones.Replier else Icones.Deplier) {
                detaille = !detaille
            }
        }
        LigneAction(ajouter(champ)) {
            ajoutee = lignes.size
            changer(saisie.avec(champ, lignes + ligneVide(champ)))
        }
    }
}

/** Type d'une valeur, à toucher pour en changer. */
@Composable
private fun ChoixType(champ: ChampFfi, ligne: LigneSaisie, changer: (LigneSaisie) -> Unit) {
    val proposes = typesProposes(champ)
    if (proposes.isEmpty()) return
    var personnalisation by rememberSaveable { mutableStateOf(false) }
    EtiquetteMenu(
        nomDuType(champ, ligne.types).orEmpty(),
        proposes.map { type -> type.nom to { changer(ligne.copy(types = changerType(ligne.types, type))) } } +
            ("Personnalisé…" to { personnalisation = true }),
    )
    if (personnalisation) {
        DialogueLibelle(libellePersonnalise(ligne.types).orEmpty(), onAnnuler = { personnalisation = false }) { libelle ->
            personnalisation = false
            changer(ligne.copy(types = changerType(ligne.types, typePersonnalise(libelle))))
        }
    }
}

/** Saisie du libellé d'un type personnalisé. */
// [impl->req~type-personnalise~1]
@Composable
private fun DialogueLibelle(initial: String, onAnnuler: () -> Unit, onConfirmer: (String) -> Unit) {
    var libelle by rememberSaveable { mutableStateOf(initial) }
    DialogueSaisie(
        onDismissRequest = onAnnuler,
        title = { Text("Type personnalisé") },
        text = {
            OutlinedTextField(
                libelle,
                { libelle = it },
                label = { Text("Libellé") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.foyerInitial(),
            )
        },
        confirmButton = {
            TextButton(enabled = libelle.isNotBlank(), onClick = { onConfirmer(libelle) }) { Text("Valider") }
        },
        dismissButton = { TextButton(onClick = onAnnuler) { Text("Annuler") } },
    )
}

/** Champs de texte d'une valeur : un seul, ou un par partie. Une partie de détail renseignée se montre toujours. */
@Composable
private fun ChampsLigne(
    champ: ChampFfi,
    ligne: LigneSaisie,
    nom: String,
    detaille: Boolean,
    foyer: Boolean = false,
    changer: (LigneSaisie) -> Unit,
) {
    val parties = parties(champ).ifEmpty { listOf(Partie(0, nom)) }
    val sousType = parties.size == 1 && typesProposes(champ).isNotEmpty()
    parties.filter { detaille || !it.detail || ligne.parties[it.rang].isNotEmpty() }.forEachIndexed { place, partie ->
        TextField(
            ligne.parties[partie.rang],
            { changer(ligne.avec(partie.rang, it)) },
            // Le type dit déjà ce qu'est une valeur simple : son nom ne sert que tant qu'elle est vide.
            label = if (sousType) null else ({ Text(partie.nom) }),
            placeholder = if (sousType) ({ Text(partie.nom) }) else null,
            singleLine = champ != ChampFfi.NOTE,
            keyboardOptions = clavier(champ),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth().foyerInitial(foyer && place == 0),
        )
    }
}

@Composable
private fun BlocGroupes(app: UnicontactsApp, saisie: Saisie, changer: (Saisie) -> Unit) {
    var choix by rememberSaveable { mutableStateOf(false) }
    BlocSaisie(Icones.Groupe) {
        if (saisie.groupes.isEmpty()) {
            LigneAction("Choisir les groupes", icone = null) { choix = true }
        } else {
            Text(
                saisie.groupes.joinToString(", ") { it.replace("/", " › ") },
                fontSize = 17.sp,
                modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Choisir les groupes") { choix = true }
                    .padding(start = 16.dp, top = 14.dp, bottom = 14.dp),
            )
        }
    }
    if (choix) {
        DialogueChoixGroupes(app, saisie.groupes, onAnnuler = { choix = false }) {
            choix = false
            changer(saisie.copy(groupes = it))
        }
    }
}

/** Dates, chacune sous son type ; la date se choisit par des roulettes. */
@Composable
private fun BlocDates(saisie: Saisie, changer: (Saisie) -> Unit) {
    var ajout by rememberSaveable { mutableStateOf(false) }
    var modifiee by rememberSaveable { mutableStateOf<DateSaisie?>(null) }
    var aNommer by rememberSaveable { mutableStateOf<DateSaisie?>(null) }
    BlocSaisie(Icones.Calendrier) {
        saisie.dates.forEachIndexed { rang, date ->
            if (rang > 0) Filet(debut = 16.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    EtiquetteMenu(
                        date.libelle,
                        typesDate(saisie.dates - date).map { (code, nom) ->
                            nom to { changer(saisie.avecDate(date, date.copy(code = code, libelle = nom))) }
                        } + ("Personnalisé…" to { aNommer = date }),
                    )
                    Text(
                        date.lisible,
                        fontSize = 17.sp,
                        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Changer la date") { modifiee = date }
                            .padding(start = 16.dp, top = 12.dp, bottom = 14.dp),
                    )
                }
                BoutonRetirer("Retirer ${date.libelle} ${date.lisible}") { changer(saisie.copy(dates = saisie.dates - date)) }
            }
        }
        LigneAction("Ajouter une date importante") { ajout = true }
    }
    aNommer?.let { date ->
        val connu = TYPES_DATE.any { it.first == date.code }
        DialogueLibelle(if (connu) "" else date.libelle, onAnnuler = { aNommer = null }) { libelle ->
            aNommer = null
            changer(saisie.avecDate(date, date.copy(code = libelle.trim(), libelle = libelle.trim())))
        }
    }
    if (ajout || modifiee != null) {
        val avant = modifiee
        val fermer = {
            ajout = false
            modifiee = null
        }
        DialogueRoues(avant?.texte, onAnnuler = fermer) { choisie ->
            fermer()
            val base = avant ?: typesDate(saisie.dates).first().let { (code, nom) -> DateSaisie(code, nom, "", "") }
            if (choisie.texte != base.texte) changer(saisie.avecDate(avant, base.copy(texte = choisie.texte, lisible = choisie.lisible)))
        }
    }
}

@Composable
private fun BlocRelations(app: UnicontactsApp, id: String, saisie: Saisie, changer: (Saisie) -> Unit) {
    var ajout by rememberSaveable { mutableStateOf(false) }
    var modifiee by rememberSaveable { mutableStateOf<RelationSaisie?>(null) }
    BlocSaisie(Icones.Relation) {
        saisie.relations.forEach { relation ->
            LigneRetirable(relation.libelle, relation.nom, modifier = { modifiee = relation }) {
                changer(saisie.copy(relations = saisie.relations - relation)) }
        }
        LigneAction("Ajouter une relation") { ajout = true }
    }
    if (ajout || modifiee != null) {
        val fermer = {
            ajout = false
            modifiee = null
        }
        DialogueRelation(app, id, onAnnuler = fermer, initiale = modifiee) { nouvelle ->
            val avant = modifiee
            fermer()
            val inchangee = avant != null && avant.code == nouvelle.code && avant.ficheId == nouvelle.ficheId &&
                nouvelle.inverse == null
            if (!inchangee) changer(saisie.avecRelation(avant, nouvelle))
        }
    }
}

/** Date ou relation : sa nature et sa valeur, à toucher pour les modifier, et de quoi la retirer. */
@Composable
private fun LigneRetirable(nature: String, valeur: String, modifier: () -> Unit, retirer: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = "Modifier", onClick = modifier)
                .padding(start = 16.dp, top = 10.dp, bottom = 10.dp),
        ) {
            Text(nature, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
            Text(valeur, fontSize = 17.sp)
        }
        BoutonRetirer("Retirer $nature $valeur", retirer)
    }
}

@Composable
fun BoutonRetirer(libelle: String, retirer: () -> Unit) {
    IconButton(onClick = retirer) {
        Icon(Icones.Retirer, contentDescription = libelle, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.error)
    }
}

/** Action d'un bloc, sur toute sa largeur. */
@Composable
fun LigneAction(texte: String, icone: ImageVector? = Icones.Ajouter, action: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = action).padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icone?.let {
            Icon(it, contentDescription = null, Modifier.padding(end = 10.dp).size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(texte, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
