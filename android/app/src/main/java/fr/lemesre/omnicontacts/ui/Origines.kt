// Origine d'une valeur, montrée par l'icône de son service. Les logos ne sont
// pas copiés dans OmniContacts : l'icône est celle que le téléphone donne au
// compte ; un symbole la remplace pour un carnet, la SIM ou le téléphone.
// [impl->req~origines-en-icones~2]
package fr.lemesre.omnicontacts.ui

import android.accounts.AccountManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.canaux.Numeros.avecDrapeau
import fr.lemesre.omnicontacts.coeur.ChampFfi
import fr.lemesre.omnicontacts.coeur.ChampValeursFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import fr.lemesre.omnicontacts.coeur.PlaceFfi
import fr.lemesre.omnicontacts.coeur.SourceFfi
import fr.lemesre.omnicontacts.compte.Compte
import fr.lemesre.omnicontacts.synchro.LignesContacts
import kotlinx.coroutines.launch

/** Nom que le cœur donne à ce qui est saisi dans l'application. */
private const val APPLICATION = "OmniContacts"
private const val CARNET = "Carnet"
private const val SIM = "SIM"
private const val TELEPHONE = "Téléphone"

/** Service d'où vient une valeur ; [type] est celui de son compte, [numero] départage deux comptes d'un même service. */
data class Origine(val nom: String, val service: String, val type: String? = null, val numero: Int? = null)

/** Numérote, dans l'ordre reçu, les origines qui porteraient la même icône ; rangées par nom. */
fun numeroter(origines: List<Origine>): Map<String, Origine> {
    val parService = origines.groupBy { it.service }
    return origines.associate { origine ->
        val semblables = parService.getValue(origine.service)
        origine.nom to if (semblables.size > 1) origine.copy(numero = semblables.indexOf(origine) + 1) else origine
    }
}

private fun origine(app: OmniContactsApp, source: SourceFfi): Origine {
    val compte = app.configurations.compteDe(source.id)
    return when {
        source.id == app.configurations.sourceSim -> Origine(source.nom, SIM)
        compte == null -> Origine(source.nom, CARNET)
        compte.local -> Origine(source.nom, TELEPHONE)
        else -> Origine(source.nom, compte.service, compte.type)
    }
}

/** Origines des sources en place ; vide le temps de les lire. */
@Composable
fun lireOrigines(app: OmniContactsApp): Map<String, Origine> {
    var origines by remember { mutableStateOf(emptyMap<String, Origine>()) }
    LaunchedEffect(app.synchronisations) { origines = horsInterface { numeroter(app.coeur.sources().map { origine(app, it) }) } }
    return origines
}

/** Icône que le téléphone donne à un type de compte ; celle du service plutôt que de son seul carnet. */
private fun iconeDuCompte(contexte: Context, type: String, cote: Int): Bitmap? {
    val connus = AccountManager.get(contexte).authenticatorTypes.associateBy { it.type }
    val compte = connus[type.removeSuffix(".address_book")] ?: connus[type] ?: return null
    return contexte.packageManager.getDrawable(compte.packageName, compte.iconId, null)?.toBitmap(cote, cote)
}

/** Icône d'une origine, dite par son nom aux lecteurs d'écran, sauf si celui-ci est [nommee] à côté. */
@Composable
fun PastilleOrigine(nom: String, origines: Map<String, Origine>, taille: Dp = 28.dp, nommee: Boolean = false) {
    val contexte = LocalContext.current
    val cote = with(LocalDensity.current) { taille.roundToPx() }
    val origine = origines[nom]
    val image = remember(nom, origine, cote) {
        when {
            nom == APPLICATION -> contexte.packageManager.getApplicationIcon(contexte.packageName).toBitmap(cote, cote)
            else -> origine?.type?.let { iconeDuCompte(contexte, it, cote) }
        }?.asImageBitmap()
    }
    Box(Modifier.clearAndSetSemantics { if (!nommee) contentDescription = nom }) {
        if (image != null) {
            Image(image, contentDescription = null, Modifier.size(taille).clip(CircleShape))
        } else {
            Box(
                Modifier.size(taille).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                val symbole = when (origine?.service) {
                    CARNET -> Icones.Nuage
                    SIM -> Icones.Sim
                    TELEPHONE -> Icones.Appareil
                    else -> null
                }
                if (symbole != null) {
                    Icon(symbole, contentDescription = null, Modifier.size(taille * 0.6f))
                } else {
                    Text(initiale(nom), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        origine?.numero?.let {
            Text(
                "$it",
                Modifier.align(Alignment.BottomEnd).clip(CircleShape).background(MaterialTheme.colorScheme.primary).padding(horizontal = 4.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                fontSize = 10.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** Sources de la fiche, puis provenance de chaque valeur par une icône. */
// [impl->req~provenance-par-champ~1]
@Composable
fun EcranOrigines(app: OmniContactsApp, fiche: FicheFfi, onSources: () -> Unit, onFermer: () -> Unit) {
    val origines = lireOrigines(app)
    val lignes = lignesOrigine(fiche.champs)
    var places by remember { mutableStateOf(emptyList<PlaceFfi>()) }
    var aPartager by remember { mutableStateOf<PlaceFfi?>(null) }
    var aAjouter by remember { mutableStateOf<PlaceFfi?>(null) }
    var refus by remember { mutableStateOf<String?>(null) }
    val portee = rememberCoroutineScope()
    suspend fun charger() {
        places = horsInterface { app.coeur.places(fiche.id) }.filter { etatPlace(it) != null }
    }
    LaunchedEffect(app.synchronisations) { charger() }
    // Une valeur saisie ici, ou d'une source retirée, a aussi son origine.
    val noms = lignes.flatMap { it.sources }.distinct() - places.map { it.source.nom }.toSet()
    PleinEcran(onFermer) {
        Cadre(titre = "Origine des valeurs", retour = onFermer, panneau = false) {
            Blocs {
                refus?.let { Refus(it) }
                Bloc {
                    // [impl->req~partage-par-contact~1]
                    places.sortedByDescending { it.liee }.forEachIndexed { rang, place ->
                        if (rang > 0) Filet(debut = 68.dp)
                        Row(
                            Modifier.fillMaxWidth().clickable(role = Role.Button) {
                                when {
                                    !place.ecrite -> onSources()
                                    place.liee -> aPartager = place
                                    else -> aAjouter = place
                                }
                            }.padding(horizontal = MARGE_CONTENU, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PastilleOrigine(place.source.nom, origines, nommee = true)
                            Column(Modifier.weight(1f)) {
                                Text(place.source.nom, fontSize = 17.sp)
                                Text(etatPlace(place).orEmpty(), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    noms.forEachIndexed { rang, nom ->
                        if (rang > 0 || places.isNotEmpty()) Filet(debut = 68.dp)
                        Row(
                            Modifier.fillMaxWidth().appuiLong(onSources).padding(horizontal = MARGE_CONTENU, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PastilleOrigine(nom, origines, nommee = true)
                            Text(nom, Modifier.weight(1f), fontSize = 17.sp)
                        }
                    }
                }
                if (fiche.sources.isEmpty()) Aide("Cette fiche n'est liée à aucune source.")
                if (lignes.isNotEmpty()) {
                    Bloc {
                        lignes.forEachIndexed { rang, ligne ->
                            if (rang > 0) Filet()
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = MARGE_CONTENU, vertical = 7.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${ligne.nature} · ${dateLisible(ligne.dateMillis)}",
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(ligne.texte, fontSize = 18.sp)
                                }
                                ligne.sources.forEach { PastilleOrigine(it, origines) }
                            }
                        }
                    }
                }
            }
        }
        aPartager?.let { place ->
            EcranPartage(app, fiche, place, onFermer = { aPartager = null }) {
                aPartager = null
                charger()
            }
        }
        aAjouter?.let { place ->
            Confirmation(
                "Ajouter à « ${place.source.nom} » ?",
                "Le contact y sera créé à la prochaine synchronisation, avec ce que ce compte sait recevoir.",
                "Ajouter",
                onFermer = { aAjouter = null },
            ) {
                portee.launch {
                    try {
                        horsInterface { app.coeur.ajouterALaSource(fiche.id, place.source.id) }
                        Compte.synchroniser()
                        charger()
                    } catch (erreur: ErreurFfi) {
                        refus = erreur.message
                    }
                }
            }
        }
    }
}

/** Une valeur, et toutes les sources qui la portent. */
data class LigneOrigine(val nature: String, val texte: String, val sources: List<String>, val dateMillis: Long)

/** Valeurs de la fiche ; le nom structuré ne se montre que s'il dit autre chose que le nom affiché. */
fun lignesOrigine(champs: List<ChampValeursFfi>): List<LigneOrigine> {
    val affiches = champs.filter { it.champ == ChampFfi.NOM_AFFICHE }.flatMap { it.valeurs }.map { it.texte.trim().lowercase() }
    return champs.filter { it.champ != ChampFfi.RELATION }.flatMap { champ ->
        champ.valeurs.map { valeur ->
            // Une valeur saisie ici, ou d'une source retirée, garde aussi son origine.
            val sources = (valeur.sources + valeur.origine).distinct()
            LigneOrigine(nomCourt(champ.champ), valeurLisible(champ.champ, valeur.texte), sources, valeur.dateMillis)
        }.filter { champ.champ != ChampFfi.NOM_STRUCTURE || it.texte.lowercase() !in affiches }
    }
}

/** Place, dans un nom structuré, du titre, du prénom, des autres prénoms, du nom et du suffixe. */
private val ORDRE_NOM = listOf(3, 1, 2, 0, 4)

private val DATE = Regex("(\\d{4}|-)-\\d{2}-\\d{2}")

/** Une valeur telle qu'on la dirait, sans la ponctuation de son écriture. */
fun valeurLisible(champ: ChampFfi, texte: String): String = when {
    champ == ChampFfi.TELEPHONE -> avecDrapeau(texte)
    champ == ChampFfi.NOM_STRUCTURE -> {
        val parties = LignesContacts.composantes(texte)
        ORDRE_NOM.mapNotNull { parties.getOrNull(it)?.takeIf(String::isNotBlank) }.joinToString(" ")
    }
    champ == ChampFfi.ANNIVERSAIRE && DATE.matches(texte) -> DateChoisie.depuis(texte).lisible
    else -> partiesLisibles(champ, texte)
}
