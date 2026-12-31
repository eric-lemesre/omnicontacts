// « Qui recontacter ? » : personnes suivies, échange noté, report ; et le
// rythme sur la fiche.
// [impl->req~qui-recontacter~1]
package fr.lemesre.omnicontacts.ui

import android.content.Context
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.CanalFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import fr.lemesre.omnicontacts.coeur.RelanceFfi
import java.time.LocalDate
import kotlinx.coroutines.launch

/** Rythmes proposés, en jours. */
private val RYTHMES = listOf(
    7u to "Chaque semaine",
    14u to "Toutes les deux semaines",
    30u to "Chaque mois",
    91u to "Tous les trois mois",
    182u to "Deux fois par an",
    365u to "Chaque année",
)

fun libelleRythme(jours: UInt): String = RYTHMES.firstOrNull { it.first == jours }?.second ?: "Tous les $jours jours"

/** « aujourd'hui », « hier », « il y a 12 jours », « il y a 3 mois ». */
fun ilYA(jours: Long): String = when {
    jours <= 0 -> "aujourd'hui"
    jours == 1L -> "hier"
    jours < 61 -> "il y a $jours jours"
    jours < 730 -> "il y a ${jours / 30} mois"
    else -> "il y a ${jours / 365} ans"
}

/** « Dernier échange il y a 45 jours · chaque mois ». */
fun detailRelance(relance: RelanceFfi, aujourdhui: LocalDate): String {
    val dernier = relance.dernierEchange?.let { "Dernier échange ${ilYA(aujourdhui.toEpochDay() - it)}" } ?: "Aucun échange noté"
    return "$dernier · ${libelleRythme(relance.rythme).lowercase()}"
}

/** Note l'échange du jour ; sans effet si la personne n'est pas suivie. */
fun noterEchange(app: OmniContactsApp, fiche: String) {
    val jour = LocalDate.now().toEpochDay()
    app.portee.launch { essayer(app) { app.coeur.noterEchange(fiche, jour) } }
}

/** Ouvre le canal d'une fiche et, si la personne est suivie, note l'échange ; rend le motif d'un échec, ou null. */
fun joindre(app: OmniContactsApp, contexte: Context, fiche: FicheFfi, canal: CanalFfi): String? {
    val motif = ouvrirCanal(contexte, canal)
    if (motif == null && fiche.rythme != null) noterEchange(app, fiche.id)
    return motif
}

@Composable
fun EcranRecontacter(app: OmniContactsApp, ouvrir: (Ecran) -> Unit, retour: () -> Unit) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var lues by remember { mutableStateOf<Pair<LocalDate, List<RelanceFfi>>?>(null) }
    var lectures by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        lectures++
        onPauseOrDispose {}
    }
    LaunchedEffect(lectures, app.synchronisations) {
        lues = horsInterface { LocalDate.now().let { it to app.coeur.relances(it.toEpochDay()) } }
    }
    fun agir(appel: () -> Unit) {
        portee.launch {
            essayer(contexte, appel)
            lectures++
        }
    }

    Cadre(titre = "Qui recontacter ?", retour = retour, panneau = false) {
        val (jour, relances) = lues ?: return@Cadre
        val (dues, prochaines) = relances.partition { it.dansJours <= 0 }
        val actions = { relance: RelanceFfi ->
            // Un report plus court que l'attente en cours ne changerait rien.
            val reports = listOf<Pair<String, Long>>("Reporter d'une semaine" to 7, "Reporter d'un mois" to 30)
                .filter { (_, jours) -> jours > relance.dansJours }
                .map { (libelle, jours) ->
                    libelle to { agir { app.coeur.differer(relance.ficheId, LocalDate.now().toEpochDay() + jours) } }
                }
            listOf<Pair<String, () -> Unit>>(
                "Échange fait aujourd'hui" to { agir { app.coeur.noterEchange(relance.ficheId, LocalDate.now().toEpochDay()) } },
                "Ne plus suivre" to { agir { app.coeur.reglerRythme(relance.ficheId, null) } },
            ) + reports
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            groupe("À recontacter", dues, jour, actions, ouvrir)
            groupe("Plus tard", prochaines, jour, actions, ouvrir)
            item(key = "aide") {
                Text(
                    (if (relances.isEmpty()) "Personne n'est suivi. " else "") +
                        "Le rythme se choisit sur la fiche de chaque personne, sous « Garder le contact ». Appeler ou écrire depuis " +
                        "OmniContacts note l'échange ; sinon, notez-le ici. Le journal d'appels n'est jamais lu et rien ne quitte ce téléphone.",
                    Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 15.sp,
                )
            }
        }
    }
}

private fun LazyListScope.groupe(
    titre: String,
    relances: List<RelanceFfi>,
    jour: LocalDate,
    actions: (RelanceFfi) -> List<Pair<String, () -> Unit>>,
    ouvrir: (Ecran) -> Unit,
) {
    if (relances.isEmpty()) return
    item(key = titre) { TitreBloc(titre) }
    itemsIndexed(relances, key = { _, relance -> relance.ficheId }) { rang, relance ->
        val dernier = rang == relances.lastIndex
        Box(Modifier.clip(formeLigne(rang == 0, dernier)).background(MaterialTheme.colorScheme.surfaceContainerLow)) {
            Column(Modifier.fillMaxWidth().clickable { ouvrir(Ecran.Fiche(relance.ficheId)) }) {
                Row(Modifier.padding(start = 18.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Portrait(relance.ficheId, relance.nom, 36.dp)
                    Column(Modifier.weight(1f).padding(start = 16.dp)) {
                        Text(relance.nom.ifBlank { "(sans nom)" }, fontSize = 18.sp)
                        Text(detailRelance(relance, jour), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    MenuPlus(actions(relance))
                }
                if (!dernier) Filet(debut = 70.dp)
            }
        }
    }
}

/** Rythme et dernier échange d'une fiche. */
@Composable
fun SectionLien(app: OmniContactsApp, fiche: FicheFfi, recharger: suspend () -> Unit) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    val aujourdhui = LocalDate.now().toEpochDay()
    fun agir(appel: () -> Unit) {
        portee.launch {
            essayer(contexte, appel)
            recharger()
        }
    }

    TitreBloc("Garder le contact")
    Bloc {
        LigneChoix(
            "Rythme",
            fiche.rythme?.let(::libelleRythme) ?: "Personne non suivie",
            (listOf<Pair<UInt?, String>>(null to "Ne pas suivre") + RYTHMES).map { (jours, libelle) ->
                libelle to { agir { app.coeur.reglerRythme(fiche.id, jours) } }
            },
        )
        if (fiche.rythme != null) {
            Filet()
            LigneChoix(
                "Dernier échange",
                fiche.dernierEchange?.let { ilYA(aujourdhui - it) } ?: "Aucun échange noté",
                listOf<Pair<String, Long?>>("Aujourd'hui" to 0, "Hier" to 1, "Il y a une semaine" to 7, "Il y a un mois" to 30, "Oublier" to null)
                    .map { (libelle, ecart) -> libelle to { agir { app.coeur.noterEchange(fiche.id, ecart?.let { LocalDate.now().toEpochDay() - it }) } } },
            )
        }
    }
}
