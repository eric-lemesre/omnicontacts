// Groupes : gestion (création, renommage, déplacement, suppression), choix
// des groupes d'une fiche, et filtre de la liste. Un groupe se désigne par
// son chemin (ADR-0012) ; toute règle est celle du cœur.
// [impl->req~appartenance-multiple~1]
// [impl->req~groupes-hierarchiques~1]
// [impl->req~filtre-par-groupes~2]
// [impl->req~renommage-groupe-operation-unique~1]
// [impl->req~filtre-par-canal~1]
package fr.lemesre.omnicontacts.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import fr.lemesre.omnicontacts.coeur.FiltreFfi
import fr.lemesre.omnicontacts.coeur.GroupeLuFfi
import fr.lemesre.omnicontacts.coeur.ProchesFfi
import fr.lemesre.omnicontacts.coeur.RepereTriFfi
import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi
import fr.lemesre.omnicontacts.compte.Compte
import java.io.IOException
import kotlinx.coroutines.launch

/** Garde un filtre à la rotation, et pendant la visite d'une fiche. */
val FILTRE_GARDE = listSaver<FiltreFfi, Any?>(
    save = { listOf(ArrayList(it.groupes), it.intersection, it.sousGroupes, it.recherche, it.canal) },
    restore = { (groupes, intersection, sousGroupes, recherche, canal) ->
        FiltreFfi((groupes as List<*>).map { it as String }, intersection as Boolean, sousGroupes as Boolean, recherche as String, canal as String?)
    },
)

/** Filtre vide : toutes les fiches. */
val FILTRE_VIDE = FiltreFfi(groupes = emptyList(), intersection = false, sousGroupes = true, recherche = "", canal = null)

/** Vrai si le filtre restreint la liste. */
fun FiltreFfi.estActif(): Boolean = groupes.isNotEmpty() || recherche.isNotBlank() || canal != null

/** Retrait d'un groupe selon sa profondeur, pour montrer la hiérarchie. */
private fun retrait(chemin: String): Int = chemin.count { it == '/' } * 16

/** Nom propre d'un groupe : le dernier nom de son chemin. */
private fun nomPropre(chemin: String): String = chemin.substringAfterLast('/')

/** Gestion des groupes. */
@Composable
fun EcranGroupes(app: OmniContactsApp, ouvrir: (Ecran) -> Unit, retour: () -> Unit) {
    // Null tant qu'ils ne sont pas lus : un écran vide dirait qu'il n'y en a pas.
    var lus by remember { mutableStateOf<List<String>?>(null) }
    var nombres by remember { mutableStateOf(emptyMap<String, Int>()) }
    // Groupes que donnent les relations : ils se tiennent seuls à jour.
    // [impl->req~groupes-deduits-des-relations~1]
    var deduits by remember { mutableStateOf(emptyList<ProchesFfi>()) }
    var deduit by remember { mutableStateOf<ProchesFfi?>(null) }
    var ouvert by rememberSaveable { mutableStateOf<String?>(null) }
    val groupes = lus.orEmpty()
    var ajout by remember { mutableStateOf(false) }
    var aSupprimer by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var edition by remember { mutableStateOf<String?>(null) }
    val portee = rememberCoroutineScope()

    suspend fun charger() {
        val (chemins, comptes) = horsInterface { app.coeur.groupes() to effectifs(app.coeur.reperesDeTri()) }
        lus = chemins
        nombres = comptes
        deduits = horsInterface { app.coeur.prochesParCategorie() }
    }
    fun modifier(appel: () -> Unit) {
        portee.launch {
            message = try {
                horsInterface(appel)
                null
            } catch (erreur: ErreurFfi) {
                erreur.message
            }
            charger()
            if (message == null) Compte.synchroniser()
        }
    }
    LaunchedEffect(Unit) { charger() }
    val contexte = LocalContext.current
    // Texte de l'export ouvert, et les groupes qu'on y a lus.
    var export by remember { mutableStateOf<Pair<String, List<GroupeLuFfi>>?>(null) }
    val choixExport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { fichier ->
        if (fichier != null) {
            portee.launch {
                try {
                    export = horsInterface {
                        val texte = lireExport(contexte, fichier)
                        texte to app.coeur.groupesDUnExport(texte)
                    }
                    message = if (export?.second.isNullOrEmpty()) "Ce fichier ne contient aucun groupe." else null
                } catch (erreur: ErreurFfi) {
                    message = "Ce fichier n'est pas un export vCard lisible : ${erreur.message}"
                } catch (_: IOException) {
                    message = "Ce fichier est illisible ou trop volumineux."
                }
            }
        }
    }
    export?.takeIf { it.second.isNotEmpty() }?.let { (texte, lus) ->
        EcranReprise(lus, onAnnuler = { export = null }) { choisis ->
            export = null
            modifier { app.coeur.reprendreGroupes(texte, choisis) }
        }
    }

    Cadre(titre = "Groupes", retour = retour, panneau = false) {
        Blocs {
            message?.let { Refus(it) }
            if (deduits.isNotEmpty()) {
                TitreBloc("Déduits de vos relations")
                Bloc {
                    deduits.forEachIndexed { rang, groupe ->
                        if (rang > 0) Filet()
                        LigneReglage(libelle(groupe.categorie), contacts(groupe.fiches.size)) { deduit = groupe }
                    }
                }
                TitreBloc("Vos groupes")
            }
            if (lus?.isEmpty() == true) {
                Aide("Aucun groupe pour l'instant : vos comptes n'en transmettent pas au téléphone. Créez-en un, puis touchez-le pour y mettre des contacts.")
            }
            Bloc {
                groupes.forEachIndexed { rang, chemin ->
                    if (rang > 0) Filet()
                    Row(
                        Modifier.padding(start = MARGE_CONTENU + retrait(chemin).dp, end = 8.dp).heightIn(min = 56.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = "Choisir ses contacts") { ouvert = chemin }.padding(vertical = 7.dp)) {
                            Text(nomPropre(chemin), fontSize = 18.sp)
                            Text(contacts(nombres[chemin] ?: 0), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        BoutonModifier("Modifier $chemin") { edition = chemin }
                        BoutonRetirer("Supprimer $chemin") { aSupprimer = chemin }
                    }
                }
                if (groupes.isNotEmpty()) Filet()
                LigneAction("Nouveau groupe") { ajout = true }
                Filet()
                LigneAction("Suivre ceux de Google ou de Murena") { ouvrir(Ecran.GroupesSuivis) }
                Filet()
                LigneAction("Reprendre ceux d'un export (VCF)") { choixExport.launch(arrayOf("text/*", "application/octet-stream")) }
            }
            Aide("Sans relier de service, un export se reprend une fois : contacts.google.com, « Exporter », « vCard », puis ouvrez ce fichier ici.")
            val proposes = if (lus == null) emptyList() else groupesProposes(groupes, emptyList())
            if (proposes.isNotEmpty()) {
                TitreBloc("Toucher pour créer")
                Bloc {
                    proposes.forEachIndexed { rang, nom ->
                        if (rang > 0) Filet()
                        LigneAction(nom) { modifier { app.coeur.creerGroupe(nom) } }
                    }
                }
            }
        }
    }

    deduit?.let { groupe ->
        PleinEcran({ deduit = null }) {
            Cadre(titre = libelle(groupe.categorie), retour = { deduit = null }, panneau = false) {
                Blocs {
                    Aide("Ce groupe suit vos relations : ajoutez ou retirez un lien sur une fiche pour le changer.")
                    Bloc {
                        val siens = parNom(groupe.fiches)
                        siens.forEachIndexed { rang, fiche -> LigneContact(fiche.id, fiche.nom, filet = rang < siens.lastIndex) { ouvrir(Ecran.Fiche(fiche.id)) } }
                    }
                }
            }
        }
    }
    ouvert?.let { chemin ->
        EcranMembres(app, chemin) {
            ouvert = null
            portee.launch { charger() }
            Compte.synchroniser()
        }
    }

    if (ajout) {
        EcranGroupe(null, groupes, onAnnuler = { ajout = false }) { nom, parent ->
            ajout = false
            modifier { app.coeur.creerGroupe(cheminDe(parent, nom)) }
        }
    }
    edition?.let { chemin ->
        EcranGroupe(chemin, groupes.filter { it != chemin && !it.startsWith("$chemin/") }, onAnnuler = { edition = null }) { nom, parent ->
            edition = null
            modifier {
                if (parent != parentDe(chemin)) app.coeur.deplacerGroupe(chemin, parent)
                val deplace = cheminDe(parent, nomPropre(chemin))
                if (nom != nomPropre(chemin)) app.coeur.renommerGroupe(deplace, cheminDe(parent, nom))
                app.reglerRappels(app.rappels.avecGroupeDeplace(chemin, cheminDe(parent, nom)))
            }
        }
    }
    aSupprimer?.let { chemin ->
        Confirmation(
            "Supprimer « ${nomPropre(chemin)} » ?",
            "Le groupe disparaît, ses sous-groupes aussi ; les contacts restent.",
            "Supprimer",
            onFermer = { aSupprimer = null },
            retrait = true,
        ) {
            modifier {
                app.coeur.supprimerGroupe(chemin)
                app.reglerRappels(app.rappels.avecGroupeDeplace(chemin, null))
            }
        }
    }
}

/** Nombre de contacts de chaque groupe, sous-groupes à part. */
// [impl->req~membres-d-un-groupe~1]
fun effectifs(reperes: List<RepereTriFfi>): Map<String, Int> = reperes.flatMap { it.groupes }.groupingBy { it }.eachCount()

fun contacts(nombre: Int): String = when (nombre) {
    0 -> "Aucun contact"
    1 -> "1 contact"
    else -> "$nombre contacts"
}

/** Tous les contacts, cochés s'ils sont du groupe [chemin] ; leurs autres groupes en précision. */
fun membresACocher(fiches: List<ResumeFicheFfi>, reperes: List<RepereTriFfi>, chemin: String): List<PersonneACocher> {
    val groupes = reperes.associate { it.ficheId to it.groupes }
    return fiches.map { fiche ->
        val siens = groupes[fiche.id].orEmpty()
        PersonneACocher(fiche.id, fiche.nom, (siens - chemin).joinToString(", ") { it.replace("/", " › ") }, chemin in siens)
    }
}

/** Taille au plus d'un export : quelques milliers de contacts et leurs photos. */
private const val EXPORT_MAX = 64 * 1024 * 1024

private fun lireExport(contexte: Context, fichier: Uri): String {
    val octets = contexte.contentResolver.openInputStream(fichier)?.use { it.readNBytes(EXPORT_MAX + 1) } ?: throw IOException()
    if (octets.size > EXPORT_MAX) throw IOException()
    return octets.toString(Charsets.UTF_8)
}

/** Ce qu'on lit sous un groupe à reprendre. */
fun precision(groupe: GroupeLuFfi): String =
    contacts(groupe.contacts.toInt()) + if (groupe.introuvables > 0u) ", ${groupe.introuvables} non reconnu${if (groupe.introuvables > 1u) "s" else ""}" else ""

/** Groupes d'un export, à cocher avant de les reprendre ; ceux sans contact reconnu restent à part. */
// [impl->req~reprise-des-groupes~1]
@Composable
private fun EcranReprise(lus: List<GroupeLuFfi>, onAnnuler: () -> Unit, onValider: (List<String>) -> Unit) {
    val utiles = lus.filter { it.contacts > 0u }
    var ecartes by remember { mutableStateOf(emptySet<String>()) }
    val retenus = utiles.map { it.chemin } - ecartes
    EcranSaisie(
        titre = "Reprendre les groupes",
        valide = retenus.isNotEmpty(),
        modifiee = false,
        onAnnuler = onAnnuler,
        action = "Reprendre",
        onValider = { onValider(retenus) },
    ) {
        Aide("Vos contacts sont rangés dans les groupes cochés, en plus de ceux qu'ils ont déjà. Rien d'autre ne change.")
        Bloc {
            utiles.forEach { groupe ->
                LigneCase("${groupe.chemin.replace("/", " › ")} — ${precision(groupe)}", groupe.chemin !in ecartes) { voulu ->
                    ecartes = if (voulu) ecartes - groupe.chemin else ecartes + groupe.chemin
                }
            }
        }
        val vides = lus.size - utiles.size
        if (vides > 0) Aide("$vides autre(s) groupe(s) sans aucun contact reconnu.")
    }
}

/** Contacts d'un groupe : cocher y met, décocher en retire, aussitôt. */
@Composable
private fun EcranMembres(app: OmniContactsApp, chemin: String, onFermer: () -> Unit) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var lus by remember { mutableStateOf<List<PersonneACocher>?>(null) }
    var changements by remember { mutableIntStateOf(0) }
    LaunchedEffect(changements) {
        lus = horsInterface {
            val fiches = app.tri().ranger(app.coeur.fiches()).flatMap { it.fiches }.distinctBy { it.id }
            membresACocher(fiches, app.coeur.reperesDeTri(), chemin)
        }
    }
    PleinEcran(onFermer) {
        Cadre(titre = nomPropre(chemin), retour = onFermer, panneau = false) {
            ListeACocher(lus ?: return@Cadre, vide = "Aucun contact", titre = "Cocher pour mettre dans le groupe") { personne ->
                portee.launch {
                    essayer(contexte) {
                        val siens = app.coeur.fiche(personne.id).groupes
                        app.coeur.ranger(personne.id, if (personne.cochee) siens - chemin else siens + chemin)
                    }
                    changements++
                }
            }
        }
    }
}

/** Chemin du groupe parent ; null pour un groupe de premier rang. */
private fun parentDe(chemin: String): String? = chemin.substringBeforeLast('/', "").ifEmpty { null }

private fun cheminDe(parent: String?, nom: String): String = listOfNotNull(parent, nom).joinToString("/")

/** Création ou modification d'un groupe : son nom et son parent. */
@Composable
private fun EcranGroupe(chemin: String?, parents: List<String>, onAnnuler: () -> Unit, onValider: (nom: String, parent: String?) -> Unit) {
    val (nomInitial, parentInitial) = chemin?.let(::nomPropre).orEmpty() to chemin?.let(::parentDe)
    var nom by rememberSaveable { mutableStateOf(nomInitial) }
    var parent by rememberSaveable { mutableStateOf(parentInitial) }
    val modifiee = nom != nomInitial || parent != parentInitial
    EcranSaisie(
        titre = if (chemin == null) "Nouveau groupe" else "Modifier le groupe",
        valide = nom.isNotBlank() && modifiee,
        modifiee = modifiee,
        onAnnuler = onAnnuler,
        onValider = { onValider(nom.trim(), parent) },
    ) {
        Bloc {
            ChampBloc(nom, "Nom", Modifier.foyerInitial(chemin == null)) { nom = it }
            if (parents.isNotEmpty()) {
                Filet()
                ListeDeroulante("Dans le groupe", listOf("") + parents, parent.orEmpty(), { it.replace("/", " › ").ifEmpty { "Aucun" } }) {
                    parent = it.ifEmpty { null }
                }
            }
        }
    }
}

/** Groupes d'une fiche, sur son écran. */
@Composable
fun SectionGroupes(app: OmniContactsApp, fiche: FicheFfi, ouvrir: (Ecran) -> Unit, recharger: suspend () -> Unit) {
    val portee = rememberCoroutineScope()
    var choix by remember { mutableStateOf(false) }
    val regler = { ouvrir(reglageDe(Reglable.GROUPE)) }
    TitreBloc("Groupes", regler)
    Bloc(
        Modifier.combinedClickable(onClickLabel = "Choisir les groupes", onLongClickLabel = REGLER, onLongClick = regler) { choix = true },
    ) {
        Text(
            fiche.groupes.joinToString(", ") { it.replace("/", " › ") }.ifEmpty { "Choisir les groupes" },
            fontSize = 18.sp,
            color = if (fiche.groupes.isEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = MARGE_CONTENU, vertical = 18.dp),
        )
    }
    if (choix) {
        DialogueChoixGroupes(app, fiche.groupes, onAnnuler = { choix = false }) { retenus ->
            choix = false
            portee.launch {
                horsInterface { app.coeur.ranger(fiche.id, retenus) }
                recharger()
                Compte.synchroniser()
            }
        }
    }
}

/**
 * Groupes courants, proposés tant qu'ils n'existent pas ; ils ne se créent que
 * choisis. Famille, amis, santé et travail manquent : les relations les donnent.
 */
private val GROUPES_COURANTS = listOf("Voisins", "Clients", "Associations", "École", "Services")

/** Groupes courants que ni [existants] ni [retenus] ne portent, casse à part. */
// [impl->req~groupes-proposes~1]
fun groupesProposes(existants: List<String>, retenus: List<String>): List<String> {
    val connus = (existants + retenus).map { it.lowercase() }.toSet()
    return GROUPES_COURANTS.filter { it.lowercase() !in connus }
}

/** Groupes [retenus] avec celui qui est écrit : sous le nom de [connus] s'il en est un, casse à part. */
fun avecGroupe(retenus: List<String>, connus: List<String>, saisi: String): List<String> {
    val nom = saisi.trim().ifEmpty { return retenus }
    return (retenus + (connus.firstOrNull { it.equals(nom, ignoreCase = true) } ?: nom)).distinct()
}

/** Choix des groupes d'une fiche : les siens, ceux qui existent, des courants, ou un nouveau. */
@Composable
fun DialogueChoixGroupes(
    app: OmniContactsApp,
    actuels: List<String>,
    onAnnuler: () -> Unit,
    onConfirmer: (List<String>) -> Unit,
) {
    var groupes by remember { mutableStateOf<List<String>?>(null) }
    var retenus by rememberSaveable { mutableStateOf(actuels) }
    // Groupes ajoutés ici : ils restent montrés si on les décoche.
    var ajoutes by rememberSaveable { mutableStateOf(actuels) }
    var nouveau by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { groupes = horsInterface { app.coeur.groupes() } }
    val lus = groupes.orEmpty()
    val montres = lus + ajoutes.filter { it !in lus }
    val proposes = if (groupes == null) emptyList() else groupesProposes(montres, retenus)

    /** Groupes retenus, avec celui qui est écrit sans avoir été ajouté. */
    fun avecSaisi(): List<String> = avecGroupe(retenus, montres + proposes, nouveau)
    fun ajouter(nom: String) {
        retenus = avecGroupe(retenus, montres + proposes, nom)
        ajoutes = (ajoutes + retenus).distinct()
    }

    @Composable
    fun cases(chemins: List<String>) = Bloc {
        chemins.forEach { chemin ->
            LigneCase(chemin.replace("/", " › "), chemin in retenus) { coche ->
                if (coche) ajouter(chemin) else retenus = retenus - chemin
            }
        }
    }
    EcranSaisie(
        titre = "Choisir les groupes",
        valide = true,
        modifiee = avecSaisi().toSet() != actuels.toSet(),
        onAnnuler = onAnnuler,
        onValider = { onConfirmer(avecSaisi()) },
    ) {
        if (montres.isNotEmpty()) {
            TitreBloc("Vos groupes")
            cases(montres)
        }
        TitreBloc("Nouveau groupe")
        Bloc {
            ChampBloc(nouveau, "Nom (ou Travail/Clients)") { nouveau = it }
            if (nouveau.isNotBlank()) {
                LigneAction("Ajouter ce groupe") {
                    ajouter(nouveau)
                    nouveau = ""
                }
            }
        }
        if (proposes.isNotEmpty()) {
            TitreBloc("Suggestions")
            cases(proposes)
        }
    }
}

/** Choix des groupes du filtre de la liste, et de leur combinaison. */
@Composable
fun DialogueFiltre(app: OmniContactsApp, filtre: FiltreFfi, onAnnuler: () -> Unit, onAppliquer: (FiltreFfi) -> Unit) {
    var groupes by remember { mutableStateOf(emptyList<String>()) }
    var choix by rememberSaveable(stateSaver = FILTRE_GARDE) { mutableStateOf(filtre) }
    LaunchedEffect(Unit) { groupes = horsInterface { app.coeur.groupes() } }
    EcranSaisie(
        titre = "Filtrer",
        valide = true,
        modifiee = false,
        onAnnuler = onAnnuler,
        action = "Appliquer",
        onValider = { onAppliquer(choix) },
    ) {
        Bloc {
            val noms = mapOf<String?, String>(null to "Tous") + CANAUX_FILTRABLES
            LigneChoix("Joignable par", noms[choix.canal], noms.map { (code, nom) -> nom to { choix = choix.copy(canal = code) } })
        }
        TitreBloc(if (groupes.isEmpty()) "Aucun groupe" else "Groupes")
        if (groupes.isNotEmpty()) {
            Bloc {
                groupes.forEach { chemin ->
                    LigneCase(chemin.replace("/", " › "), chemin in choix.groupes) { coche ->
                        choix = choix.copy(groupes = if (coche) choix.groupes + chemin else choix.groupes - chemin)
                    }
                }
            }
            Bloc {
                ListeDeroulante("Contacts présents dans", listOf(false, true), choix.intersection, {
                    if (it) "Tous les groupes à la fois" else "L'un des groupes"
                }) { choix = choix.copy(intersection = it) }
                Filet()
                LigneCase("Sous-groupes compris", choix.sousGroupes) { choix = choix.copy(sousGroupes = it) }
            }
        }
        if (choix.groupes.isNotEmpty() || choix.canal != null) {
            BoutonPilule("Aucun filtre") { onAppliquer(filtre.copy(groupes = emptyList(), canal = null)) }
        }
    }
}
