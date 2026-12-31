// Consultation d'une fiche : nom et portrait, boutons pour joindre la
// personne, coordonnées, relations en portraits, groupes, dates ; la saisie
// a son propre écran. Suppression choisie par source.
// [impl->req~consultation-avant-edition~1]
// [impl->req~fiche-moi~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.canaux.DetectionCanaux
import fr.lemesre.omnicontacts.canaux.LecteurMessageries
import fr.lemesre.omnicontacts.canaux.Lieux
import fr.lemesre.omnicontacts.canaux.Numeros.lisible
import fr.lemesre.omnicontacts.coeur.CanalFfi
import fr.lemesre.omnicontacts.coeur.ChampFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import fr.lemesre.omnicontacts.coeur.SourceFfi
import fr.lemesre.omnicontacts.coeur.ValeurFfi
import fr.lemesre.omnicontacts.compte.Compte
import fr.lemesre.omnicontacts.partage.FormePartage
import fr.lemesre.omnicontacts.partage.Partage
import fr.lemesre.omnicontacts.partage.Raccourci
import fr.lemesre.omnicontacts.sonnerie.choixSonnerie
import fr.lemesre.omnicontacts.sonnerie.reglageRepondeur
import fr.lemesre.omnicontacts.synchro.Adresses
import fr.lemesre.omnicontacts.synchro.LignesContacts
import kotlinx.coroutines.launch

/** Nombre de boutons ronds sous le nom. */
private const val BOUTONS_RAPIDES = 5

/** Champs montrés tels quels, dans leur ordre ; les autres ont leur section. */
private val INFORMATIONS = listOf(
    ChampFfi.ORGANISATION to "Organisation",
    ChampFfi.FONCTION to "Fonction",
    ChampFfi.ADRESSE to "Adresse",
    ChampFfi.URL to "Site web",
    ChampFfi.NOTE to "Note",
)

/** Texte lisible d'une valeur dont les parties sont séparées par des points-virgules. */
fun partiesLisibles(champ: ChampFfi, texte: String): String = when (champ) {
    ChampFfi.ADRESSE -> Adresses.lisible(texte)
    ChampFfi.ORGANISATION -> LignesContacts.composantes(texte).filter { it.isNotEmpty() }.joinToString(", ")
    else -> texte
}

/** Valeurs d'un champ sans celles qui se liraient deux fois, sous le même type. */
// [impl->req~adresse-sans-repetition~1]
fun sansRepetition(champ: ChampFfi, valeurs: List<ValeurFfi>): List<ValeurFfi> =
    valeurs.distinctBy { nomDuType(champ, it.types) to partiesLisibles(champ, it.texte).lowercase() }

@Composable
fun EcranFiche(app: OmniContactsApp, id: String, ouvrir: (Ecran) -> Unit, retour: () -> Unit) {
    var fiche by remember { mutableStateOf<FicheFfi?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var suppression by remember { mutableStateOf<List<SourceFfi>?>(null) }
    var origines by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var partage by remember { mutableStateOf(false) }
    // Partage dont on choisit les champs ; null sinon.
    var choixPartage by rememberSaveable { mutableStateOf<FormePartage?>(null) }
    var raccourci by remember { mutableStateOf(false) }
    val portee = rememberCoroutineScope()
    val contexte = LocalContext.current
    val sonnerie = choixSonnerie(app, id)
    val repondeur = reglageRepondeur(app, id)

    suspend fun charger() {
        try {
            fiche = horsInterface { app.coeur.fiche(id) }
        } catch (erreur: ErreurFfi) {
            // Une synchronisation a pu la réunir à une autre, ou la supprimer.
            fiche = null
            message = erreur.message
        }
    }
    /** Action sur la fiche ; un refus du cœur s'affiche. */
    fun agir(action: suspend () -> Unit) {
        portee.launch {
            try {
                action()
            } catch (erreur: ErreurFfi) {
                message = erreur.message
            }
        }
    }
    LaunchedEffect(id, app.synchronisations) {
        app.derniereFiche = id
        charger()
    }
    // Au retour du composeur, l'échange vient d'être noté.
    LifecycleResumeEffect(id) {
        if (fiche?.rythme != null) portee.launch { charger() }
        onPauseOrDispose {}
    }
    var detectes by remember { mutableStateOf(emptyList<CanalFfi>()) }
    LaunchedEffect(fiche) {
        detectes = fiche?.let { lue ->
            horsInterface { DetectionCanaux.detectes(lue, LecteurMessageries(contexte.contentResolver).declarations()) }
        }.orEmpty()
    }

    Cadre(
        titre = "",
        retour = retour,
        panneau = false,
        barre = {
            val lue = fiche ?: return@Cadre
            BarreBasse {
                ActionBasse(Icones.Modifier, "Modifier") { ouvrir(Ecran.Edition(id)) }
                Box(Modifier.weight(1f)) {
                    Row { ActionBasse(Icones.Partager, "Partager") { partage = true } }
                    EntreesMenu(
                        partage,
                        listOf<Pair<String, () -> Unit>>(
                            "Code QR" to { choixPartage = FormePartage.CODE_QR },
                            "Fichier vCard (VCF)" to { choixPartage = FormePartage.CARTE },
                            "Texte" to { choixPartage = FormePartage.TEXTE },
                        ),
                    ) { partage = false }
                }
                Box(Modifier.weight(1f)) {
                    Row { ActionBasse(Icones.Plus, "Plus") { menu = true } }
                    EntreesMenu(
                        menu,
                        listOfNotNull<Pair<String, () -> Unit>>(
                            "Supprimer" to { agir { suppression = horsInterface { app.coeur.sourcesDeSuppression(id) } } },
                            (if (lue.favori) "Retirer des favoris" else "Ajouter aux favoris") to {
                                agir {
                                    horsInterface { app.coeur.marquerFavori(id, !lue.favori) }
                                    charger()
                                }
                            },
                            // [impl->req~archives~1]
                            ((if (lue.archivee) "Remettre dans la liste" else "Archiver") to {
                                agir {
                                    horsInterface { app.coeur.archiver(id, !lue.archivee) }
                                    charger()
                                }
                            }).takeUnless { lue.estMoi },
                            // [impl->req~personne-decedee~1]
                            ((if (lue.decedee) "Cette personne est en vie" else "Cette personne est décédée") to {
                                agir {
                                    horsInterface { app.coeur.marquerDecedee(id, !lue.decedee) }
                                    charger()
                                }
                            }).takeUnless { lue.estMoi },
                            "Modifications récentes" to { ouvrir(Ecran.Modifications(id)) },
                            "Clés de chiffrement" to { ouvrir(Ecran.Cles(id)) },
                            "Sonnerie" to sonnerie,
                            // [impl->req~appels-au-repondeur~1]
                            (repondeur.action to repondeur.basculer).takeUnless { lue.estMoi },
                            "Ajouter à l'écran d'accueil" to { raccourci = true },
                            (if (lue.estMoi) "Ce n'est pas moi" else "C'est moi") to {
                                agir {
                                    horsInterface { app.coeur.designerMoi(if (lue.estMoi) null else id) }
                                    charger()
                                }
                            },
                        ),
                    ) { menu = false }
                }
            }
        },
    ) {
        choixPartage?.let { forme ->
            val lue = fiche ?: return@let
            val action = if (forme == FormePartage.CODE_QR) "Afficher" else "Partager"
            DialoguePartage(Partage.elements(lue, forme != FormePartage.TEXTE), action, onAnnuler = { choixPartage = null }) { retenus ->
                choixPartage = null
                fun carte() = app.coeur.carteAPartager(id, retenus.mapNotNull { it.valeur }, retenus.mapNotNull { it.date })
                agir {
                    when (forme) {
                        FormePartage.CODE_QR -> ouvrir(Ecran.CodeQr(Partage.nom(lue), horsInterface { carte() }))
                        FormePartage.CARTE ->
                            Partage.partagerCarte(contexte, horsInterface { Partage.ecrire(contexte, Partage.nom(lue), carte()) })
                        FormePartage.TEXTE -> Partage.partagerTexte(contexte, Partage.texte(Partage.nom(lue), retenus))
                    }
                }
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            message?.let { Text(it, Modifier.padding(MARGE_CONTENU), color = MaterialTheme.colorScheme.error) }
            val lue = fiche ?: return@Column
            Bloc {
                Row(
                    Modifier.padding(start = MARGE_CONTENU, end = MARGE_CONTENU, top = 18.dp, bottom = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            lue.nom,
                            fontSize = 27.sp,
                            lineHeight = 32.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.semantics { heading() },
                        )
                        val marques = listOfNotNull("Mon profil".takeIf { lue.estMoi }, "Favori".takeIf { lue.favori }, "Archives".takeIf { lue.archivee }, "Personne décédée".takeIf { lue.decedee }, "Appels au répondeur".takeIf { repondeur.actif })
                        if (marques.isNotEmpty()) Text(marques.joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    PortraitMarque(
                        lue.id,
                        lue.nom,
                        60.dp,
                        Modifier.clip(CircleShape).clickable(onClickLabel = "Changer la photo", role = Role.Button) { ouvrir(Ecran.Photos(id)) },
                    )
                }
                val rapides = (lue.canaux + detectes).distinctBy { it.code }.take(BOUTONS_RAPIDES)
                if (rapides.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        rapides.forEach { canal -> BoutonCanal(canal, 44.dp, { ouvrir(reglageDe(Reglable.MOYEN, id)) }) { message = joindre(app, contexte, lue, canal) } }
                    }
                }
            }
            SectionCanaux(app, lue, detectes, onPreferes = { ouvrir(reglageDe(Reglable.MOYEN, id)) }, recharger = { charger() })
            SectionRelations(app, lue, ouvrir, recharger = { charger() })
            SectionInformations(lue) { message = it }
            SectionGroupes(app, lue, ouvrir, recharger = { charger() })
            SectionDates(app, lue, ouvrir, recharger = { charger() })
            SectionNotesDatees(app, id)
            if (!lue.estMoi) SectionLien(app, lue, recharger = { charger() })
            BoutonPilule("Sources et origine des valeurs") { origines = true }
        }
    }

    if (raccourci) fiche?.let { lue ->
        DialogueRaccourci(lue, onAnnuler = { raccourci = false }) { canal ->
            raccourci = false
            agir {
                if (!horsInterface { Raccourci.demander(app, lue, canal) }) message = "L'écran d'accueil n'accepte pas de raccourci"
            }
        }
    }
    if (origines) fiche?.let { EcranOrigines(app, it, onSources = {
        origines = false
        ouvrir(reglageDe(Reglable.SOURCE))
    }) { origines = false } }
    suppression?.let { possibles ->
        DialogueSuppression(fiche?.nom.orEmpty(), possibles, onAnnuler = { suppression = null }) { choisies ->
            suppression = null
            agir {
                horsInterface {
                    app.coeur.supprimerFiche(id, choisies)
                    Raccourci.nettoyer(app)
                }
                Compte.synchroniser()
                retour()
            }
        }
    }
}

@Composable
private fun SectionInformations(fiche: FicheFfi, signaler: (String?) -> Unit) {
    val contexte = LocalContext.current
    val lignes = INFORMATIONS.flatMap { (champ, nom) ->
        sansRepetition(champ, fiche.champs.filter { it.champ == champ }.flatMap { it.valeurs }).map { Triple(champ, nom, it) }
    }
    if (lignes.isEmpty()) return
    TitreBloc("Informations")
    Bloc {
        lignes.forEachIndexed { rang, (champ, nom, valeur) ->
            if (rang > 0) Filet()
            val texte = partiesLisibles(champ, valeur.texte)
            val type = nomDuType(champ, valeur.types)?.takeIf { it != "Autre" }
            Row(Modifier.padding(start = MARGE_CONTENU, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(vertical = 14.dp)) {
                    Text(listOfNotNull(nom, type).joinToString(" · "), fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SelectionContainer { Text(texte, fontSize = 18.sp) }
                }
                if (champ == ChampFfi.ADRESSE) {
                    val carte = Lieux.carte(valeur.texte)
                    BoutonRond(Icones.Lieu, BLEU, "Voir $texte sur une carte") { signaler(Lieux.ouvrir(contexte, carte)) }
                    BoutonRond(Icones.Itineraire, VERT, "Itinéraire vers $texte") {
                        // Sans application de guidage, la carte du lieu.
                        signaler(Lieux.ouvrir(contexte, Lieux.itineraire(valeur.texte), carte))
                    }
                }
            }
        }
    }
}

/** Ce que fera le raccourci : ouvrir la fiche, ou un numéro pour l'appeler ou lui écrire. */
@Composable
private fun DialogueRaccourci(fiche: FicheFfi, onAnnuler: () -> Unit, onChoix: (CanalFfi?) -> Unit) {
    AlertDialog(
        onDismissRequest = onAnnuler,
        title = { Text("Raccourci à ajouter") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val choix = listOf("Ouvrir la fiche" to null) + Raccourci.canaux(fiche).map { canal ->
                    (if (canal.code == "appel") "Appeler " else "Écrire à ") + lisible(canal.identifiant) to canal
                }
                choix.forEach { (nom, canal) ->
                    Text(
                        nom,
                        fontSize = 17.sp,
                        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { onChoix(canal) }.padding(vertical = 14.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onAnnuler) { Text("Annuler") } },
    )
}

/**
 * Suppression : l'utilisateur choisit explicitement les sources où elle
 * s'applique, parmi celles que leurs réglages autorisent en écriture.
 */
@Composable
private fun DialogueSuppression(
    nom: String,
    possibles: List<SourceFfi>,
    onAnnuler: () -> Unit,
    onConfirmer: (List<String>) -> Unit,
) {
    val choisies = remember { mutableStateListOf<String>() }
    AlertDialog(
        onDismissRequest = onAnnuler,
        title = { Text("Supprimer « $nom » ?") },
        text = {
            Column {
                Text("Vous pourrez restaurer ce contact depuis la corbeille pendant trente jours.")
                if (possibles.isNotEmpty()) Text("Supprimer aussi de :", Modifier.padding(top = 12.dp))
                possibles.forEach { source ->
                    val changer = { coche: Boolean -> if (coche) choisies += source.id else choisies -= source.id }
                    Row(
                        Modifier.fillMaxWidth().clickable { changer(source.id !in choisies) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = source.id in choisies, onCheckedChange = { changer(it) })
                        Text(source.nom)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirmer(choisies.toList()) }) { Text("Supprimer") } },
        dismissButton = { TextButton(onClick = onAnnuler) { Text("Annuler") } },
    )
}
