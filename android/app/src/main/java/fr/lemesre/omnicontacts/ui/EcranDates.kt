// Dates : section de la fiche (dates, fête proposée, ajout). Les dates ne sont
// reportées dans aucun agenda (OQ-004, addendum du 2026-12-02).
// [impl->req~types-de-dates~1]
// [impl->req~fete-du-prenom-proposee~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.DateFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import fr.lemesre.omnicontacts.compte.Compte
import kotlinx.coroutines.launch

/** Mois en toutes lettres. */
private val MOIS = listOf(
    "janvier", "février", "mars", "avril", "mai", "juin",
    "juillet", "août", "septembre", "octobre", "novembre", "décembre",
)

/** Date lisible : « 17 mai 1980 », ou « 17 mai » sans année. */
fun dateLisible(date: DateFfi): String {
    val jour = if (date.jour.toInt() == 1) "1er" else date.jour.toString()
    val sansAnnee = "$jour ${MOIS.getOrElse(date.mois.toInt() - 1) { "?" }}"
    return date.annee?.let { "$sansAnnee $it" } ?: sansAnnee
}

/** Date lisible d'un texte `--MM-JJ` proposé par le cœur. */
private fun jourLisible(texte: String): String {
    val mois = texte.substring(2, 4).toIntOrNull() ?: return texte
    val jour = texte.substring(5).toIntOrNull() ?: return texte
    return dateLisible(DateFfi("", "", texte, null, mois.toUByte(), jour.toUByte()))
}

/** Dates d'une fiche, sur son écran. */
/** « Bélier · Chien » ; null si la date n'a pas de signe. */
fun signes(date: DateFfi): String? = listOfNotNull(date.astrologique, date.chinois).joinToString(" · ").ifEmpty { null }

@Composable
fun SectionDates(app: OmniContactsApp, fiche: FicheFfi, recharger: suspend () -> Unit) {
    val portee = rememberCoroutineScope()
    var proposees by remember { mutableStateOf(emptyList<String>()) }
    var ajout by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(fiche) { proposees = horsInterface { app.coeur.fetesProposees(fiche.id) } }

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

    TitreBloc("Dates")
    Bloc {
        Column(Modifier.padding(start = MARGE_CONTENU, end = 12.dp, top = 8.dp, bottom = 8.dp)) {
            fiche.dates.forEach { date ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${date.libelle} : ${dateLisible(date)}")
                        // [impl->req~signes-de-naissance~1]
                        // [impl->req~croisement-des-signes~1]
                        listOfNotNull(signes(date), date.croisement).takeIf { app.signes }?.forEach {
                            Text(it, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    TextButton(onClick = { modifier { app.coeur.retirerDate(fiche.id, date.code, date.texte) } }) {
                        Text("Retirer")
                    }
                }
            }
            proposees.forEach { jour ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Fête proposée : ${jourLisible(jour)}", Modifier.weight(1f))
                    TextButton(onClick = { modifier { app.coeur.ajouterDate(fiche.id, "fete", jour) } }) {
                        Text("Accepter")
                    }
                }
            }
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            TextButton(onClick = { ajout = true }, contentPadding = PaddingValues(0.dp)) { Text("Ajouter une date") }
        }
        if (fiche.dates.isNotEmpty()) {
            Filet()
            LigneRappel(app, fiche, recharger)
        }
    }

    if (ajout) {
        DialogueDate(onAnnuler = { ajout = false }) { code, texte ->
            ajout = false
            modifier { app.coeur.ajouterDate(fiche.id, code, texte) }
        }
    }
}

/** Types de date proposés : code et nom. */
val TYPES_DATE = listOf("naissance" to "Anniversaire", "mariage" to "Anniversaire de mariage", "fete" to "Fête du prénom")

/** Ajout d'une date : type, libellé d'une date personnalisée, date. */
@Composable
private fun DialogueDate(onAnnuler: () -> Unit, onConfirmer: (code: String, date: String) -> Unit) {
    var code by rememberSaveable { mutableStateOf("naissance") }
    var libelle by rememberSaveable { mutableStateOf("") }
    val autre = code == AUTRE_DATE
    DialogueRoues(
        initial = null,
        onAnnuler = onAnnuler,
        valide = !autre || libelle.isNotBlank(),
        entete = {
            EtiquetteMenu(
                TYPES_DATE.firstOrNull { it.first == code }?.second ?: "Personnalisé",
                (TYPES_DATE + (AUTRE_DATE to "Personnalisé…")).map { (valeur, nom) -> nom to { code = valeur } },
            )
            if (autre) {
                OutlinedTextField(libelle, { libelle = it }, label = { Text("Libellé") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
    ) { onConfirmer(if (autre) libelle.trim() else code, it.texte) }
}

/** Marqueur du choix « Autre… » : un libellé saisi. */
private const val AUTRE_DATE = "\u0000autre"
