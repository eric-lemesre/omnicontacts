// Ordre du prénom et du nom, à l'écran et pour le tri, chacun son réglage :
// retenu sur l'appareil, jamais envoyé aux sources.
// [impl->req~ordre-des-noms~1]
package fr.lemesre.omnicontacts.ui

import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.canaux.FormeNumero
import fr.lemesre.omnicontacts.canaux.Numeros
import fr.lemesre.omnicontacts.coeur.CasseNomFfi
import fr.lemesre.omnicontacts.coeur.CategorieFfi
import fr.lemesre.omnicontacts.coeur.OrdreNomFfi
import kotlinx.coroutines.launch

data class ReglageNoms(
    val affichage: OrdreNomFfi = OrdreNomFfi.PRENOM_NOM,
    val tri: OrdreNomFfi = OrdreNomFfi.PRENOM_NOM,
    val casse: CasseNomFfi = CasseNomFfi.SAISIE,
) {
    fun enregistrer(preferences: SharedPreferences) = preferences.edit {
        putString(AFFICHAGE, affichage.name)
        putString(TRI, tri.name)
        putString(CASSE, casse.name)
    }

    companion object {
        private const val AFFICHAGE = "noms.affichage"
        private const val TRI = "noms.tri"
        private const val CASSE = "noms.casse"

        /** Ordre retenu sous ce nom ; prénom d'abord s'il manque ou n'est pas connu. */
        fun ordre(nom: String?): OrdreNomFfi = OrdreNomFfi.entries.firstOrNull { it.name == nom } ?: OrdreNomFfi.PRENOM_NOM

        /** Casse retenue sous ce nom ; comme saisie si elle manque ou n'est pas connue. */
        fun casse(nom: String?): CasseNomFfi = CasseNomFfi.entries.firstOrNull { it.name == nom } ?: CasseNomFfi.SAISIE

        fun lire(preferences: SharedPreferences) = ReglageNoms(
            ordre(preferences.getString(AFFICHAGE, null)),
            ordre(preferences.getString(TRI, null)),
            casse(preferences.getString(CASSE, null)),
        )
    }
}

private fun libelle(ordre: OrdreNomFfi) = when (ordre) {
    OrdreNomFfi.PRENOM_NOM -> "Prénom Nom"
    OrdreNomFfi.NOM_PRENOM -> "Nom Prénom"
}

private fun libelle(casse: CasseNomFfi) = when (casse) {
    CasseNomFfi.SAISIE -> "Comme saisi"
    CasseNomFfi.NOM_PROPRE -> "Nom Propre"
    CasseNomFfi.MAJUSCULES -> "MAJUSCULES"
    CasseNomFfi.MINUSCULES -> "minuscules"
}

@Composable
fun EcranNoms(app: OmniContactsApp, retour: () -> Unit) {
    var reglage by remember { mutableStateOf(app.noms) }
    val portee = rememberCoroutineScope()
    fun regler(voulu: ReglageNoms) {
        reglage = voulu
        portee.launch { horsInterface { app.reglerNoms(voulu) } }
    }
    Cadre(titre = "Affichage", retour = retour, panneau = false) {
        Blocs {
            TitreBloc("Noms")
            Bloc {
                ListeDeroulante("Afficher les noms", OrdreNomFfi.entries, reglage.affichage, ::libelle) { regler(reglage.copy(affichage = it)) }
                Filet()
                // [impl->req~casse-des-noms~1]
                ListeDeroulante("Écrire les noms en", CasseNomFfi.entries, reglage.casse, ::libelle) { regler(reglage.copy(casse = it)) }
                Filet()
                ListeDeroulante("Trier les contacts par", OrdreNomFfi.entries, reglage.tri, { if (it == OrdreNomFfi.PRENOM_NOM) "Prénom" else "Nom" }) {
                    regler(reglage.copy(tri = it))
                }
            }
            Aide("Un surnom, une société ou un nom dont le carnet ne sépare pas le prénom garde son ordre. Vos fiches ne changent pas.")
            TitreBloc("Relations à montrer sous votre profil")
            // [impl->req~section-proches~2]
            Bloc {
                var montrees by remember { mutableStateOf(app.categories) }
                CategorieFfi.entries.forEach { categorie ->
                    LigneCase(libelle(categorie), categorie in montrees) { voulue ->
                        montrees = if (voulue) montrees + categorie else montrees - categorie
                        app.categories = montrees
                    }
                }
            }
            TitreBloc("Numéros de téléphone")
            // [impl->req~format-des-numeros~2]
            Bloc {
                val numeros = Numeros.reglage
                ListeDeroulante("Afficher les numéros", FormeNumero.entries, numeros.forme, ::libelle) {
                    app.reglerNumeros(numeros.copy(forme = it))
                }
                Filet()
                LigneCase("Espaces entre les chiffres", numeros.espaces) { app.reglerNumeros(numeros.copy(espaces = it)) }
                Filet()
                LigneCase("Drapeau du pays devant l'indicatif", numeros.drapeau) { app.reglerNumeros(numeros.copy(drapeau = it)) }
            }
            Aide("Un numéro étranger garde toujours son indicatif. Vos fiches et vos carnets ne changent pas.")
            Aide("Un appui long sur une catégorie, un groupe, un moyen de contact, un titre de fiche ou une source ouvre son réglage.")
        }
    }
}

private fun libelle(forme: FormeNumero) = when (forme) {
    FormeNumero.INTERNATIONALE -> "International (avec l'indicatif)"
    FormeNumero.NATIONALE -> "Local (sans l'indicatif)"
    FormeNumero.SAISIE -> "Comme saisi"
}
