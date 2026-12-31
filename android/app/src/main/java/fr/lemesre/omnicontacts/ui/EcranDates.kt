// Dates : section de la fiche (dates, fête proposée, ajout). Les dates ne sont
// reportées dans aucun agenda (OQ-004, addendum du 2026-12-02).
// [impl->req~types-de-dates~1]
// [impl->req~fete-du-prenom-proposee~1]
package fr.lemesre.omnicontacts.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import fr.lemesre.omnicontacts.coeur.DateSaisieFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import fr.lemesre.omnicontacts.coeur.SaisieFicheFfi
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

/** « Bélier · Chien » ; null si la date n'a pas de signe. */
fun signes(date: DateFfi): String? = listOfNotNull(date.astrologique, date.chinois).joinToString(" · ").ifEmpty { null }

/** Dates d'une fiche, sur son écran. */
@Composable
fun SectionDates(app: OmniContactsApp, fiche: FicheFfi, ouvrir: (Ecran) -> Unit, recharger: suspend () -> Unit) {
    val portee = rememberCoroutineScope()
    var proposees by remember { mutableStateOf(emptyList<String>()) }
    var ajout by remember { mutableStateOf(false) }
    var modifiee by remember { mutableStateOf<DateFfi?>(null) }
    var aRetirer by remember { mutableStateOf<DateFfi?>(null) }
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

    TitreBloc("Dates") { ouvrir(reglageDe(Reglable.DATE)) }
    Bloc {
        fiche.dates.forEachIndexed { rang, date ->
            if (rang > 0) Filet()
            LigneDate(date.libelle, dateLisible(date), {
                // [impl->req~signes-de-naissance~1]
                // [impl->req~croisement-des-signes~1]
                listOfNotNull(signes(date), date.croisement).takeIf { app.signes }?.forEach {
                    Text(it, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }) {
                BoutonModifier("Modifier ${date.libelle}") { modifiee = date }
                BoutonRetirer("Retirer ${date.libelle}") { aRetirer = date }
            }
        }
        proposees.forEach { jour ->
            if (fiche.dates.isNotEmpty()) Filet()
            LigneDate("Fête proposée", jourLisible(jour)) {
                BoutonIcone(Icones.Ajouter, "Accepter la fête du ${jourLisible(jour)}") {
                    modifier { app.coeur.ajouterDate(fiche.id, "fete", jour) }
                }
            }
        }
        message?.let { Refus(it) }
        if (fiche.dates.isNotEmpty() || proposees.isNotEmpty()) Filet()
        LigneAction("Ajouter une date") { ajout = true }
        // Sa propre fiche n'est jamais rappelée.
        if (fiche.dates.isNotEmpty() && !fiche.estMoi) {
            Filet()
            LigneRappel(app, fiche, recharger)
        }
    }

    if (ajout) {
        DialogueDate(null, onAnnuler = { ajout = false }) { code, texte ->
            ajout = false
            modifier { app.coeur.ajouterDate(fiche.id, code, texte) }
        }
    }
    modifiee?.let { avant ->
        DialogueDate(avant, onAnnuler = { modifiee = null }) { code, texte ->
            modifiee = null
            if (code != avant.code || texte != avant.texte) {
                // Une seule écriture : la date d'avant ne part pas sans la nouvelle.
                val rien = SaisieFicheFfi(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
                modifier {
                    app.coeur.enregistrerFiche(
                        fiche.id,
                        rien.copy(
                            datesRetirees = listOf(DateSaisieFfi(avant.code, avant.texte)),
                            datesAjoutees = listOf(DateSaisieFfi(code, texte)),
                        ),
                    )
                }
            }
        }
    }
    aRetirer?.let { date ->
        Confirmation(
            "Retirer « ${date.libelle} » ?",
            "${dateLisible(date)} quitte la fiche.",
            "Retirer",
            onFermer = { aRetirer = null },
            retrait = true,
        ) { modifier { app.coeur.retirerDate(fiche.id, date.code, date.texte) } }
    }
}

/** Une date : sa nature, son jour, ce qu'on peut en faire. */
@Composable
private fun LigneDate(nature: String, jour: String, detail: @Composable () -> Unit = {}, actions: @Composable () -> Unit) {
    Row(Modifier.padding(start = MARGE_CONTENU, end = 8.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(nature, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(jour, fontSize = 18.sp)
            detail()
        }
        actions()
    }
}

/** Types de date proposés : code et nom. */
val TYPES_DATE = listOf("naissance" to "Anniversaire", "mariage" to "Anniversaire de mariage", "fete" to "Fête du prénom")

/** Ajout ou modification d'une date : type, libellé d'une date personnalisée, date. */
@Composable
private fun DialogueDate(initiale: DateFfi?, onAnnuler: () -> Unit, onConfirmer: (code: String, date: String) -> Unit) {
    val connu = initiale == null || TYPES_DATE.any { it.first == initiale.code }
    var code by rememberSaveable { mutableStateOf(if (connu) initiale?.code ?: "naissance" else AUTRE_DATE) }
    var libelle by rememberSaveable { mutableStateOf(if (connu) "" else initiale?.libelle.orEmpty()) }
    val autre = code == AUTRE_DATE
    DialogueRoues(
        initial = initiale?.texte,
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
