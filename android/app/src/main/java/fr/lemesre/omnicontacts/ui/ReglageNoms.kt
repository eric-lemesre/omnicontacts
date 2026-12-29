// Ordre du prénom et du nom, à l'écran et pour le tri, chacun son réglage :
// retenu sur l'appareil, jamais envoyé aux sources.
// [impl->req~ordre-des-noms~1]
package fr.lemesre.omnicontacts.ui

import android.content.SharedPreferences
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.OrdreNomFfi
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
fun EcranNoms(app: OmniContactsApp, retour: () -> Unit) {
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
            BlocChoix("Afficher les noms", OrdreNomFfi.entries, reglage.affichage, ::libelle) { regler(reglage.copy(affichage = it)) }
            BlocChoix("Trier les contacts par", OrdreNomFfi.entries, reglage.tri, { if (it == OrdreNomFfi.PRENOM_NOM) "Prénom" else "Nom" }) {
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
