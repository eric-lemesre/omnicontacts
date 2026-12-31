// Vue « À venir » : jours restants, âge, jour de la semaine ; tri, recherche
// et filtre par groupe.
// [impl->req~vue-a-venir~1]
// [impl->req~a-venir-triee-et-cherchee~1]
package fr.lemesre.omnicontacts.ui

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleResumeEffect
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.DateAVenirFfi
import fr.lemesre.omnicontacts.coeur.RappelFfi
import fr.lemesre.omnicontacts.rappels.quand
import java.text.Collator
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

enum class TriAVenir(val libelle: String) {
    DATE("Date"),
    AGE("Âge"),
    NOM("Nom"),
}

/** Présentation des dates à venir, gardée d'une visite à l'autre. */
data class ReglageAVenir(val tri: TriAVenir = TriAVenir.DATE, val masquerEnlevees: Boolean = false) {
    fun enregistrer(preferences: SharedPreferences) = preferences.edit {
        putString(TRI, tri.name)
        putString(MASQUER, "$masquerEnlevees")
    }

    companion object {
        private const val TRI = "avenir.tri"
        private const val MASQUER = "avenir.masquerEnlevees"

        fun lire(preferences: SharedPreferences) = ReglageAVenir(
            TriAVenir.entries.firstOrNull { it.name == preferences.getString(TRI, null) } ?: TriAVenir.DATE,
            preferences.getString(MASQUER, null).toBoolean(),
        )
    }
}

/**
 * Dates dans l'ordre voulu, sans les personnes enlevées des rappels si on les
 * masque. À égalité, la plus proche d'abord ; par âge, les dates sans année
 * et celles qui ne sont pas une naissance viennent en dernier.
 */
fun ranger(dates: List<DateAVenirFfi>, reglage: ReglageAVenir): List<DateAVenirFfi> {
    val montrees = if (reglage.masquerEnlevees) dates.filter { it.rappel != RappelFfi.JAMAIS } else dates
    val alphabet = Collator.getInstance(Locale.FRENCH)
    return when (reglage.tri) {
        TriAVenir.DATE -> montrees.sortedBy { it.dansJours }
        TriAVenir.AGE -> montrees.sortedWith(compareByDescending<DateAVenirFfi, UInt?>(nullsFirst()) { d -> d.annees.takeIf { d.date.code == "naissance" } }.thenBy { it.dansJours })
        TriAVenir.NOM -> montrees.sortedWith { a, b -> alphabet.compare(a.nom, b.nom).takeIf { it != 0 } ?: a.dansJours.compareTo(b.dansJours) }
    }
}

/** « mercredi 1er avril, dans 3 jours, 40 ans » ; [aujourdhui] : jour du calcul. */
fun echeance(date: DateAVenirFfi, aujourdhui: LocalDate): String {
    val jour = aujourdhui.plusDays(date.dansJours.toLong())
    val semaine = jour.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.FRENCH)
    // Le jour fêté, et non celui de la date : un 29 février se fête le 28 les années ordinaires.
    val fete = dateLisible(date.date.copy(annee = null, mois = jour.monthValue.toUByte(), jour = jour.dayOfMonth.toUByte()))
    val ans = date.annees?.takeIf { it > 0u }?.let { ", $it an" + (if (it > 1u) "s" else "") }.orEmpty()
    return "$semaine $fete, ${quand(date.dansJours.toInt())}$ans"
}

@Composable
fun EcranAVenir(app: OmniContactsApp, ouvrir: (Ecran) -> Unit, retour: () -> Unit) {
    // Le jour va avec les dates calculées pour lui.
    var lues by remember { mutableStateOf<Pair<LocalDate, List<DateAVenirFfi>>?>(null) }
    var filtre by rememberSaveable(stateSaver = FILTRE_GARDE) { mutableStateOf(FILTRE_VIDE) }
    var choixFiltre by rememberSaveable { mutableStateOf(false) }
    var reglage by remember { mutableStateOf(app.aVenir) }
    var reprises by remember { mutableIntStateOf(0) }
    val defilement = rememberLazyListState()
    // Un écran laissé ouvert la veille donnerait encore les échéances d'hier.
    LifecycleResumeEffect(Unit) {
        reprises++
        onPauseOrDispose {}
    }
    LaunchedEffect(filtre, app.synchronisations, reprises) {
        lues = horsInterface { LocalDate.now().let { it to app.coeur.aVenir(filtre, it.toEpochDay()) } }
    }
    fun regler(voulu: ReglageAVenir) {
        reglage = voulu
        app.reglerAVenir(voulu)
        // La liste suivrait sinon la première ligne visible jusqu'à son nouveau rang.
        defilement.requestScrollToItem(0)
    }
    Cadre(titre = "À venir", retour = retour, panneau = false, actions = {
        BoutonIcone(Icones.Filtrer, "Filtrer par groupe") { choixFiltre = true }
        MenuPlus(
            TriAVenir.entries.filter { it != reglage.tri }.map { tri -> "Trier par ${tri.libelle.lowercase()}" to { regler(reglage.copy(tri = tri)) } } +
                ((if (reglage.masquerEnlevees) "Montrer les personnes enlevées" else "Masquer les personnes enlevées") to {
                    regler(reglage.copy(masquerEnlevees = !reglage.masquerEnlevees))
                }) + ("Statistiques" to { ouvrir(Ecran.Statistiques) }),
        )
    }) {
        val (aujourdhui, dates) = lues?.let { (jour, liste) -> jour to remember(liste, reglage) { ranger(liste, reglage) } } ?: return@Cadre
        LazyColumn(Modifier.fillMaxSize(), defilement, contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = "recherche") {
                OutlinedTextField(
                    filtre.recherche,
                    { filtre = filtre.copy(recherche = it) },
                    label = { Text("Rechercher") },
                    singleLine = true,
                    shape = FORME_BLOC,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                )
            }
            item(key = "titre") {
                val canal = CANAUX_FILTRABLES.firstOrNull { (code, _) -> code == filtre.canal }?.second
                val restreint = (filtre.groupes.map { it.replace("/", " › ") } + listOfNotNull(canal)).joinToString("") { " · $it" }
                TitreBloc((if (dates.isEmpty()) "Aucune date" else "Par ${reglage.tri.libelle.lowercase()}") + restreint)
            }
            itemsIndexed(dates, key = { _, date -> date.ficheId + date.date.code + date.date.texte }) { rang, date ->
                Box(
                    Modifier.clip(formeLigne(rang == 0, rang == dates.lastIndex)).background(MaterialTheme.colorScheme.surfaceContainerLow),
                ) { LigneDate(date, aujourdhui, app.signes, filet = rang != dates.lastIndex) { ouvrir(Ecran.Fiche(date.ficheId)) } }
            }
        }
    }
    if (choixFiltre) {
        DialogueFiltre(app, filtre, onAnnuler = { choixFiltre = false }) {
            filtre = it.copy(recherche = filtre.recherche)
            choixFiltre = false
        }
    }
}

@Composable
private fun LigneDate(date: DateAVenirFfi, aujourdhui: LocalDate, avecSignes: Boolean, filet: Boolean, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(start = 18.dp, end = MARGE_CONTENU, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            PortraitMarque(date.ficheId, date.nom, 36.dp)
            Column(Modifier.padding(start = 16.dp)) {
                Text(date.nom.ifBlank { "(sans nom)" }, fontSize = 18.sp)
                val nature = if (date.date.code == "naissance") "" else "${date.date.libelle} : "
                Text(nature + echeance(date, aujourdhui), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // [impl->req~signes-de-naissance~1]
                signes(date.date).takeIf { avecSignes }?.let {
                    Text(it, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (filet) Filet(debut = 70.dp)
    }
}
