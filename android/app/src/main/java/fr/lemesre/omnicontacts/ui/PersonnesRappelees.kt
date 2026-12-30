// Personnes dont les dates se rappellent : par favoris, catégorie de lien ou
// groupe, puis une par une.
// [impl->req~personnes-rappelees-au-choix~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.CategorieFfi
import fr.lemesre.omnicontacts.coeur.DateAVenirFfi
import fr.lemesre.omnicontacts.coeur.RappelFfi
import fr.lemesre.omnicontacts.rappels.ReglageRappels
import java.time.LocalDate
import kotlinx.coroutines.launch

/** Nombre de personnes rappelées ; null tant qu'il n'est pas compté. */
fun personnes(nombre: Int?): String = when (nombre) {
    null -> "…"
    0 -> "Personne n'est rappelé"
    1 -> "1 personne rappelée"
    else -> "$nombre personnes rappelées"
}

/** Personne à cocher, ses dates, et si elle est rappelée. */
data class PersonneRappelee(val id: String, val nom: String, val precision: String, val rappelee: Boolean)

/** Personnes montrées, selon qu'elles sont cochées ou non. */
enum class Voir(val nom: String) { TOUTES("Toutes"), COCHEES("Cochées"), NON_COCHEES("Non cochées") }

/** Personnes de ce côté du filtre dont un mot du nom commence par chaque mot cherché, accents et casse à part. */
fun filtrer(personnes: List<PersonneRappelee>, voir: Voir, recherche: String): List<PersonneRappelee> {
    val cherches = mots(recherche)
    return personnes.filter { personne ->
        val nom = mots(personne.nom)
        (voir == Voir.TOUTES || personne.rappelee == (voir == Voir.COCHEES)) && cherches.all { debut -> nom.any { it.startsWith(debut) } }
    }
}

/** Personnes qui ont une date, dans l'[ordre] de la liste des contacts ; [rappelees] sont les fiches retenues. */
fun personnesACocher(
    dates: List<DateAVenirFfi>,
    rappelees: Set<String>,
    toutesDates: Boolean,
    ordre: List<String>,
): List<PersonneRappelee> {
    val rangs = ordre.withIndex().associate { (rang, id) -> id to rang }
    return dates.filter { toutesDates || it.date.code == "naissance" }.groupBy { it.ficheId }.map { (id, siennes) ->
        val exception = when (siennes.first().rappel) {
            RappelFfi.SUIVRE -> null
            RappelFfi.TOUJOURS -> "ajoutée"
            RappelFfi.JAMAIS -> "enlevée"
        }
        val quoi = siennes.map { dateLisible(it.date) } + listOfNotNull(exception)
        PersonneRappelee(id, siennes.first().nom, quoi.joinToString(" · "), id in rappelees)
    }.sortedBy { rangs[it.id] ?: rangs.size }
}

/**
 * Fiches à marquer d'un gâteau : les [rappelees], sauf si toutes celles
 * [avecDate] le sont ; un gâteau partout ne distinguerait personne. Sa propre
 * fiche, [moi], ne compte pas : elle n'est jamais rappelée.
 */
// [impl->req~gateau-des-rappeles~1]
fun aMarquer(rappelees: Set<String>, avecDate: Set<String>, moi: String?): Set<String> =
    if (rappelees.containsAll(avecDate - setOfNotNull(moi))) emptySet() else rappelees

/** Favoris, catégories de proches et groupes dont les dates se rappellent d'office. */
@Composable
fun ChoixPersonnes(reglage: ReglageRappels, groupes: List<String>, regler: (ReglageRappels) -> Unit) {
    Bloc { LigneCase("Favoris", reglage.favoris) { regler(reglage.copy(favoris = it)) } }
    TitreBloc("Relations")
    Bloc {
        CategorieFfi.entries.forEach { categorie ->
            LigneCase(libelle(categorie), categorie in reglage.categories) { voulue ->
                regler(reglage.copy(categories = if (voulue) reglage.categories + categorie else reglage.categories - categorie))
            }
        }
    }
    val montres = groupes + reglage.groupes.filter { it !in groupes }
    if (montres.isEmpty()) return
    TitreBloc("Groupes")
    Bloc {
        montres.forEach { chemin ->
            LigneCase(chemin.replace("/", " › "), chemin in reglage.groupes) { voulu ->
                regler(reglage.copy(groupes = if (voulu) reglage.groupes + chemin else reglage.groupes - chemin))
            }
        }
    }
}

/** Personnes qui ont une date, à cocher ou décocher une par une. */
@Composable
fun EcranPersonnesRappelees(app: OmniContactsApp, reglage: ReglageRappels, onFermer: () -> Unit) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var lues by remember { mutableStateOf<List<PersonneRappelee>?>(null) }
    var changements by remember { mutableIntStateOf(0) }
    var voir by rememberSaveable { mutableStateOf(Voir.TOUTES) }
    var recherche by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(changements) {
        lues = horsInterface {
            val jour = LocalDate.now().toEpochDay()
            val moi = app.coeur.moi()?.id
            val ordre = app.tri().ranger(app.coeur.fiches()).flatMap { section -> section.fiches.map { it.id } }.distinct()
            val rappelees = app.coeur.datesRappelees(jour, reglage.regle).map { it.ficheId }.toSet()
            personnesACocher(app.coeur.aVenir(FILTRE_VIDE, jour).filter { it.ficheId != moi }, rappelees, reglage.toutesDates, ordre)
        }
    }
    PleinEcran(onFermer) {
        Cadre(titre = "Personnes rappelées", retour = onFermer, panneau = false) {
            val toutes = lues ?: return@Cadre
            val personnes = remember(toutes, voir, recherche) { filtrer(toutes, voir, recherche) }
            Column(Modifier.fillMaxSize()) {
                // Hors de la liste : la recherche et le filtre restent sous la main.
                Bloc { ChampBloc(recherche, "Rechercher une personne") { recherche = it } }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Voir.entries.forEach { choix ->
                        FilterChip(
                            voir == choix,
                            onClick = { voir = choix },
                            label = { Text("${choix.nom} (${filtrer(toutes, choix, recherche).size})") },
                            shape = CircleShape,
                        )
                    }
                }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    item(key = "titre") {
                        TitreBloc(
                            when {
                                toutes.isEmpty() -> "Aucune date sur vos fiches"
                                personnes.isEmpty() -> "Personne"
                                else -> "Cocher pour rappeler"
                            },
                        )
                    }
                    itemsIndexed(personnes, key = { _, personne -> personne.id }) { rang, personne ->
                        val dernier = rang == personnes.lastIndex
                        Box(Modifier.clip(formeLigne(rang == 0, dernier)).background(MaterialTheme.colorScheme.surfaceContainerLow)) {
                            LigneContact(
                                personne.id,
                                personne.nom,
                                filet = !dernier,
                                precision = personne.precision,
                                coche = personne.rappelee,
                            ) {
                                portee.launch {
                                    essayer(contexte) { app.coeur.choisirRappel(personne.id, !personne.rappelee, reglage.regle) }
                                    changements++
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
