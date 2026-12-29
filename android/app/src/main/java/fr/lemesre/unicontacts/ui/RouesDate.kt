// Choix d'une date par trois roulettes (jour, mois, année), l'année étant
// facultative. Une date impossible ne peut pas s'y composer.
// [impl->req~edition-par-blocs~1]
package fr.lemesre.unicontacts.ui

import android.widget.NumberPicker
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogProperties
import fr.lemesre.unicontacts.coeur.DateFfi
import java.io.Serializable
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private const val PREMIERE_ANNEE = 1800
private const val DERNIERE_ANNEE = 2100

/** Année bissextile : sans année, le 29 février se choisit. */
private const val ANNEE_LARGE = 2000

private val MOIS_COURTS = arrayOf("janv.", "févr.", "mars", "avr.", "mai", "juin", "juil.", "août", "sept.", "oct.", "nov.", "déc.")

/** Date composée par les roulettes ; [annee] retient sa roulette même quand [avecAnnee] est faux. */
data class DateChoisie(val jour: Int, val mois: Int, val annee: Int, val avecAnnee: Boolean) : Serializable {
    val jours: Int get() = YearMonth.of(if (avecAnnee) annee else ANNEE_LARGE, mois).lengthOfMonth()

    /** La même date, ramenée au dernier jour du mois s'il est plus court. */
    fun ajustee(): DateChoisie = copy(jour = jour.coerceAtMost(jours))

    /** Écriture pour le cœur : `AAAA-MM-JJ`, ou `--MM-JJ` sans année. */
    val texte: String
        get() = if (avecAnnee) "%04d-%02d-%02d".format(Locale.ROOT, annee, mois, jour) else "--%02d-%02d".format(Locale.ROOT, mois, jour)

    val lisible: String
        get() = dateLisible(DateFfi("", "", texte, if (avecAnnee) annee else null, mois.toUByte(), jour.toUByte()))

    /** Titre du choix : le jour de la semaine aide à repérer une erreur d'année. */
    val titre: String
        get() = if (avecAnnee) {
            LocalDate.of(annee, mois, jour).dayOfWeek.getDisplayName(TextStyle.FULL, Locale.FRENCH) + " " + lisible
        } else {
            lisible
        }

    companion object {
        /** Date d'un texte du cœur ; celle d'[aujourdhui] si ce n'en est pas une. */
        fun depuis(texte: String?, aujourdhui: LocalDate = LocalDate.now()): DateChoisie {
            val defaut = DateChoisie(aujourdhui.dayOfMonth, aujourdhui.monthValue, aujourdhui.year, avecAnnee = true)
            val (annee, mois, jour) = Regex("(\\d{4}|-)-(\\d{2})-(\\d{2})").matchEntire(texte.orEmpty())?.destructured ?: return defaut
            if (mois.toInt() !in 1..12 || jour.toInt() !in 1..31) return defaut
            return DateChoisie(jour.toInt(), mois.toInt(), annee.toIntOrNull()?.takeIf { it > 0 } ?: aujourdhui.year, annee != "-").ajustee()
        }
    }
}

/** Choix d'une date ; [entete] précède les roulettes. */
@Composable
fun DialogueRoues(
    initial: String?,
    onAnnuler: () -> Unit,
    valide: Boolean = true,
    entete: @Composable () -> Unit = {},
    onConfirmer: (DateChoisie) -> Unit,
) {
    var date by rememberSaveable { mutableStateOf(DateChoisie.depuis(initial)) }
    // Une valeur tapée dans une roulette n'est lue que lorsqu'elle perd le foyer.
    val roues = remember { mutableSetOf<NumberPicker>() }
    AlertDialog(
        onDismissRequest = onAnnuler,
        // Au-dessus du clavier, qui couvrirait sinon « Valider ».
        modifier = Modifier.imePadding(),
        properties = DialogProperties(decorFitsSystemWindows = false),
        text = {
            Column {
                entete()
                Text(date.titre, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontSize = 17.sp)
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Roue("Jour", date.jour, 1..date.jours, roues) { date = date.copy(jour = it) }
                    Roue("Mois", date.mois, 1..12, roues, MOIS_COURTS) { date = date.copy(mois = it).ajustee() }
                    if (date.avecAnnee) {
                        val annees = minOf(PREMIERE_ANNEE, date.annee)..maxOf(DERNIERE_ANNEE, date.annee)
                        Roue("Année", date.annee, annees, roues) { date = date.copy(annee = it).ajustee() }
                    }
                }
                Row(
                    Modifier.heightIn(min = 48.dp).toggleable(date.avecAnnee, role = Role.Checkbox) { date = date.copy(avecAnnee = it).ajustee() },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(date.avecAnnee, onCheckedChange = null, Modifier.padding(end = 10.dp))
                    Text("Indiquer l'année")
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valide, onClick = {
                roues.forEach { it.clearFocus() }
                onConfirmer(date)
            }) { Text("Valider") }
        },
        dismissButton = { TextButton(onClick = onAnnuler) { Text("Annuler") } },
    )
}

@Composable
private fun Roue(
    nom: String,
    valeur: Int,
    bornes: IntRange,
    roues: MutableSet<NumberPicker>,
    noms: Array<String>? = null,
    onChoix: (Int) -> Unit,
) {
    val couleur = MaterialTheme.colorScheme.onSurface.toArgb()
    val taille = with(LocalDensity.current) { 20.sp.toPx() }
    AndroidView(
        factory = { contexte -> NumberPicker(contexte).also { roues += it } },
        update = { roue ->
            roue.contentDescription = nom
            roue.textColor = couleur
            roue.textSize = taille
            roue.minValue = bornes.first
            roue.maxValue = bornes.last
            noms?.let { roue.displayedValues = it }
            roue.wrapSelectorWheel = nom != "Année"
            if (roue.value != valeur) roue.value = valeur
            roue.setOnValueChangedListener { _, _, choisie -> onChoix(choisie) }
        },
        onRelease = { roues -= it },
    )
}
