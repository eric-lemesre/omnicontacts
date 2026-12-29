// Ordre du prénom et du nom, à l'écran et pour le tri, chacun son réglage :
// retenu sur l'appareil, jamais envoyé aux sources.
// [impl->req~ordre-des-noms~1]
package fr.lemesre.unicontacts.ui

import android.content.SharedPreferences
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import fr.lemesre.unicontacts.UnicontactsApp
import fr.lemesre.unicontacts.coeur.OrdreNomFfi
import kotlinx.coroutines.launch

data class ReglageNoms(
    val affichage: OrdreNomFfi = OrdreNomFfi.PRENOM_NOM,
    val tri: OrdreNomFfi = OrdreNomFfi.PRENOM_NOM,
) {
    fun enregistrer(preferences: SharedPreferences) = preferences.edit {
        putString(AFFICHAGE, affichage.name)
        putString(TRI, tri.name)
    }

    companion object {
        private const val AFFICHAGE = "noms.affichage"
        private const val TRI = "noms.tri"

        /** Ordre retenu sous ce nom ; prénom d'abord s'il manque ou n'est pas connu. */
        fun ordre(nom: String?): OrdreNomFfi = OrdreNomFfi.entries.firstOrNull { it.name == nom } ?: OrdreNomFfi.PRENOM_NOM

        fun lire(preferences: SharedPreferences) =
            ReglageNoms(ordre(preferences.getString(AFFICHAGE, null)), ordre(preferences.getString(TRI, null)))
    }
}

private fun libelle(ordre: OrdreNomFfi) = when (ordre) {
    OrdreNomFfi.PRENOM_NOM -> "Prénom Nom"
    OrdreNomFfi.NOM_PRENOM -> "Nom Prénom"
}

@Composable
fun EcranNoms(app: UnicontactsApp, retour: () -> Unit) {
    var reglage by remember { mutableStateOf(app.noms) }
    val portee = rememberCoroutineScope()
    fun regler(voulu: ReglageNoms) {
        reglage = voulu
        portee.launch { horsInterface { app.reglerNoms(voulu) } }
    }
    Cadre(titre = "Affichage des noms", retour = retour, panneau = false) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            BlocOrdre("Afficher les noms", reglage.affichage) { regler(reglage.copy(affichage = it)) }
            BlocOrdre("Trier les contacts par", reglage.tri, { if (it == OrdreNomFfi.PRENOM_NOM) "Prénom" else "Nom" }) {
                regler(reglage.copy(tri = it))
            }
            Text(
                "Vos fiches et vos carnets ne changent pas. Un surnom, une société ou un nom dont le carnet ne sépare pas " +
                    "le prénom reste tel quel.",
                Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 15.sp,
            )
        }
    }
}

@Composable
private fun BlocOrdre(titre: String, choisi: OrdreNomFfi, nom: (OrdreNomFfi) -> String = ::libelle, onChoix: (OrdreNomFfi) -> Unit) {
    TitreBloc(titre)
    Bloc(Modifier.selectableGroup()) {
        OrdreNomFfi.entries.forEachIndexed { rang, ordre ->
            if (rang > 0) Filet()
            Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp)
                    .selectable(selected = ordre == choisi, role = Role.RadioButton) { onChoix(ordre) }
                    .padding(horizontal = MARGE_CONTENU),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = ordre == choisi, onClick = null)
                Text(nom(ordre), Modifier.padding(start = 16.dp), fontSize = 18.sp)
            }
        }
    }
}
