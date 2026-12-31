// Liste des décisions et vue comparée : les valeurs en présence côte à côte,
// chacune avec sa source et sa date, et les choix offerts par la décision.
// [impl->req~boite-de-decisions~1]
// [impl->req~vue-comparee~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ChoixFfi
import fr.lemesre.omnicontacts.coeur.DecisionFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.NatureFfi
import fr.lemesre.omnicontacts.coeur.ResolutionFfi
import fr.lemesre.omnicontacts.coeur.StatutFfi
import fr.lemesre.omnicontacts.coeur.ValeurFfi
import fr.lemesre.omnicontacts.compte.Compte
import kotlinx.coroutines.launch

/** Date lisible d'un horodatage en millisecondes. */
fun dateLisible(millis: Long): String =
    java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT)
        .format(java.util.Date(millis))

/** Intitulé d'une décision. */
fun intitule(decision: DecisionFfi): String = when (val nature = decision.nature) {
    is NatureFfi.Divergence -> "Divergence : ${nomCourt(nature.champ)}"
    NatureFfi.Suppression -> "Supprimée de ${decision.sourceNom}"
    is NatureFfi.DoublonProbable -> "Doublon probable de ${nature.autreNom}"
    NatureFfi.NouvellePhoto -> "Nouvelle photo"
}

private fun libelle(choix: ChoixFfi): String = when (choix) {
    ChoixFfi.GARDER_REFERENTIEL -> "Garder OmniContacts"
    ChoixFfi.GARDER_SOURCE -> "Garder la source"
    ChoixFfi.GARDER_LES_DEUX -> "Garder les deux"
    ChoixFfi.SAISIR -> "Saisir"
    ChoixFfi.PROPAGER -> "Supprimer partout"
    ChoixFfi.RESTAURER -> "Restaurer sur la source"
    ChoixFfi.DETACHER -> "Détacher de la source"
    ChoixFfi.FUSIONNER -> "Réunir les fiches"
    ChoixFfi.DISTINGUER -> "Garder deux fiches"
    ChoixFfi.REPORTER -> "Reporter"
}

private fun resolution(choix: ChoixFfi, saisie: String): ResolutionFfi? = when (choix) {
    ChoixFfi.GARDER_REFERENTIEL -> ResolutionFfi.GarderReferentiel
    ChoixFfi.GARDER_SOURCE -> ResolutionFfi.GarderSource
    ChoixFfi.GARDER_LES_DEUX -> ResolutionFfi.GarderLesDeux
    ChoixFfi.SAISIR -> ResolutionFfi.Saisir(saisie.lines().map { it.trim() }.filter { it.isNotEmpty() })
    ChoixFfi.PROPAGER -> ResolutionFfi.Propager
    ChoixFfi.RESTAURER -> ResolutionFfi.Restaurer
    ChoixFfi.DETACHER -> ResolutionFfi.Detacher
    ChoixFfi.FUSIONNER -> ResolutionFfi.Fusionner
    ChoixFfi.DISTINGUER -> ResolutionFfi.Distinguer
    ChoixFfi.REPORTER -> null
}

@Composable
fun EcranDecisions(app: OmniContactsApp, ouvrir: (Ecran) -> Unit, retour: () -> Unit) {
    var decisions by remember { mutableStateOf(emptyList<DecisionFfi>()) }
    LaunchedEffect(app.synchronisations) { decisions = horsInterface { app.coeur.decisions() } }
    Cadre(
        titre = "Doublons / fusions (${decisions.size})",
        retour = retour,
    ) {
        LazyColumn(Modifier.fillMaxSize()) {
            items(decisions, key = { it.id }) { decision ->
                Column(
                    Modifier.fillMaxWidth().clickable { ouvrir(Ecran.Decision(decision.id)) }
                        .padding(horizontal = MARGE_CONTENU, vertical = 8.dp),
                ) {
                    Text(decision.ficheNom, fontSize = 18.sp)
                    Text(intitule(decision), fontSize = 15.sp)
                    val reportee = if (decision.statut == StatutFfi.REPORTEE) " — reportée" else ""
                    Text(
                        "${decision.sourceNom}, ${dateLisible(decision.creeeLeMillis)}$reportee",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Filet()
            }
        }
    }
}

@Composable
fun EcranDecision(app: OmniContactsApp, id: String, retour: () -> Unit) {
    var decision by remember { mutableStateOf<DecisionFfi?>(null) }
    var similaires by remember { mutableStateOf(0u) }
    var enLot by remember { mutableStateOf(false) }
    var saisie by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    val portee = rememberCoroutineScope()
    LaunchedEffect(id) {
        decision = horsInterface { app.coeur.decisions().firstOrNull { it.id == id } }
        similaires = horsInterface { app.coeur.casSimilaires(id) }
    }
    Cadre(
        titre = decision?.ficheNom ?: "",
        retour = retour,
        panneau = false,
    ) {
        val lue = decision ?: return@Cadre
        val origines = lireOrigines(app)
        Blocs {
            Aide(intitule(lue))
            message?.let { Refus(it) }
            Bloc {
                Colonne("OmniContacts", lue.referentiel, origines)
                Filet()
                Colonne(lue.sourceNom, lue.source, origines)
            }
            if (lue.base.isNotEmpty()) Aide("Dernier état synchronisé : " + lue.base.joinToString(", "))
            if (ChoixFfi.SAISIR in lue.choix) Bloc { ChampBloc(saisie, "Valeur saisie", uneLigne = false) { saisie = it } }
            if (similaires > 0u) Bloc { LigneCase("Appliquer aussi aux $similaires cas similaires", enLot) { enLot = it } }
            Bloc {
                lue.choix.forEachIndexed { rang, choix ->
                    if (rang > 0) Filet()
                    LigneReglage(libelle(choix)) {
                        portee.launch {
                            try {
                                val resolution = resolution(choix, saisie)
                                if (resolution == null) {
                                    horsInterface { app.coeur.reporter(id) }
                                } else {
                                    horsInterface { app.coeur.resoudre(id, resolution, enLot) }
                                    Compte.synchroniser()
                                }
                                retour()
                            } catch (erreur: ErreurFfi) {
                                message = erreur.message
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Valeurs d'un côté de la comparaison. */
@Composable
private fun Colonne(titre: String, valeurs: List<ValeurFfi>, origines: Map<String, Origine>) {
    Column(Modifier.padding(horizontal = MARGE_CONTENU, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            PastilleOrigine(titre, origines, 22.dp, nommee = true)
            Text(titre, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
        if (valeurs.isEmpty()) Text("(vide)", fontSize = 18.sp)
        valeurs.forEach { valeur ->
            Text(valeur.texte, fontSize = 18.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (valeur.origine != titre) PastilleOrigine(valeur.origine, origines, 18.dp)
                Text(dateLisible(valeur.dateMillis), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
