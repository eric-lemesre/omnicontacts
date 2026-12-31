// Écran « Statistiques » des anniversaires : combien par mois, par âge, par
// signe et par jour de la semaine. Tout se calcule sur le téléphone.
// [impl->req~statistiques-des-anniversaires~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.DateAVenirFfi
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

/** Un décompte : son titre, puis chaque part et son nombre. */
data class Repartition(val titre: String, val parts: List<Pair<String, Int>>)

private fun majuscule(texte: String) = texte.replaceFirstChar { it.titlecase(Locale.FRENCH) }

/** Âge le jour même : [DateAVenirFfi.annees] dit celui du prochain anniversaire. */
private fun age(date: DateAVenirFfi): Int? = date.annees?.toInt()?.let { if (date.dansJours == 0u) it else it - 1 }?.takeIf { it >= 0 }

/**
 * Décomptes des naissances parmi [dates], calculées pour [aujourdhui]. Mois et
 * jours vides restent, pour comparer ; un décompte sans rien à compter manque.
 */
fun statistiques(dates: List<DateAVenirFfi>, aujourdhui: LocalDate, avecSignes: Boolean): List<Repartition> {
    val naissances = dates.filter { it.date.code == "naissance" }
    val parMois = naissances.groupingBy { it.date.mois.toInt() }.eachCount()
    val parJour = naissances.groupingBy { aujourdhui.plusDays(it.dansJours.toLong()).dayOfWeek }.eachCount()
    val parDizaine = naissances.mapNotNull(::age).groupingBy { it / 10 }.eachCount()
    val parSigne = naissances.mapNotNull { it.date.astrologique }.groupingBy { it }.eachCount()
    return listOf(
        Repartition("Par mois", Month.entries.map { majuscule(it.getDisplayName(TextStyle.FULL, Locale.FRENCH)) to (parMois[it.value] ?: 0) }),
        Repartition("Jour du prochain anniversaire", DayOfWeek.entries.map { majuscule(it.getDisplayName(TextStyle.FULL, Locale.FRENCH)) to (parJour[it] ?: 0) }),
        Repartition("Par âge", parDizaine.toSortedMap().map { (dizaine, nombre) -> "${dizaine * 10} à ${dizaine * 10 + 9} ans" to nombre }),
        Repartition("Par signe", if (avecSignes) parSigne.toList().sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first }) else emptyList()),
    ).filter { repartition -> repartition.parts.any { it.second > 0 } }
}

@Composable
fun EcranStatistiques(app: OmniContactsApp, retour: () -> Unit) {
    var lues by remember { mutableStateOf<List<Repartition>?>(null) }
    LaunchedEffect(app.synchronisations) {
        lues = horsInterface { LocalDate.now().let { statistiques(app.coeur.aVenir(FILTRE_VIDE, it.toEpochDay()), it, app.signes) } }
    }
    Cadre(titre = "Statistiques", retour = retour, panneau = false) {
        val repartitions = lues ?: return@Cadre
        LazyColumn(Modifier.fillMaxSize()) {
            if (repartitions.isEmpty()) item { Aide("Aucun anniversaire connu.") }
            items(repartitions, key = { it.titre }) { repartition ->
                TitreBloc(repartition.titre)
                Bloc {
                    val plusGrand = repartition.parts.maxOf { it.second }
                    repartition.parts.forEach { (nom, nombre) -> LigneNombre(nom, nombre, plusGrand) }
                }
            }
        }
    }
}

/** Un nom, sa barre en proportion du plus grand nombre, son nombre ; lue d'un trait. */
@Composable
private fun LigneNombre(nom: String, nombre: Int, plusGrand: Int) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = MARGE_CONTENU, vertical = 7.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(nom, Modifier.width(112.dp), fontSize = 15.sp)
        Box(Modifier.weight(1f).height(10.dp)) {
            if (nombre > 0) {
                Box(Modifier.fillMaxWidth(nombre.toFloat() / plusGrand).fillMaxHeight().clip(CircleShape).background(MaterialTheme.colorScheme.primary))
            }
        }
        Text("$nombre", Modifier.width(44.dp), fontSize = 15.sp, textAlign = TextAlign.End)
    }
}
