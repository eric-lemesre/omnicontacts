// Ordre du prénom et du nom, à l'écran et pour le tri, chacun son réglage :
// retenu sur l'appareil, jamais envoyé aux sources.
// [impl->req~ordre-des-noms~1]
package fr.lemesre.omnicontacts.ui

import android.content.SharedPreferences
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
    val tri: List<ChampTri> = TRI_D_ORIGINE,
    val casse: CasseNomFfi = CasseNomFfi.SAISIE,
) {
    /** Ordre du nom complet, qui départage en dernier : celui du premier des deux que le tri cite. */
    val ordreTri: OrdreNomFfi
        get() = if (tri.firstOrNull { it == ChampTri.NOM || it == ChampTri.PRENOM } == ChampTri.NOM) OrdreNomFfi.NOM_PRENOM else OrdreNomFfi.PRENOM_NOM

    fun enregistrer(preferences: SharedPreferences) = preferences.edit {
        putString(AFFICHAGE, affichage.name)
        putString(CHAMPS, tri.joinToString(",") { it.name })
        remove(TRI)
        putString(CASSE, casse.name)
    }

    companion object {
        private const val AFFICHAGE = "noms.affichage"
        private const val CHAMPS = "tri.champs"

        /** Réglage d'avant le tri sur plusieurs champs, relu une dernière fois. */
        private const val TRI = "noms.tri"
        private val TRI_D_ORIGINE = listOf(ChampTri.PRENOM, ChampTri.NOM)
        private const val CASSE = "noms.casse"

        /** Ordre retenu sous ce nom ; prénom d'abord s'il manque ou n'est pas connu. */
        fun ordre(nom: String?): OrdreNomFfi = OrdreNomFfi.entries.firstOrNull { it.name == nom } ?: OrdreNomFfi.PRENOM_NOM

        /** Champs du tri retenus sous ce [texte], ou ceux que valait l'[ancien] réglage. */
        fun champs(texte: String?, ancien: String?): List<ChampTri> =
            texte.orEmpty().split(",").mapNotNull { nom -> ChampTri.entries.firstOrNull { it.name == nom } }.distinct()
                .ifEmpty { if (ordre(ancien) == OrdreNomFfi.NOM_PRENOM) TRI_D_ORIGINE.reversed() else TRI_D_ORIGINE }

        /** Casse retenue sous ce nom ; comme saisie si elle manque ou n'est pas connue. */
        fun casse(nom: String?): CasseNomFfi = CasseNomFfi.entries.firstOrNull { it.name == nom } ?: CasseNomFfi.SAISIE

        fun lire(preferences: SharedPreferences) = ReglageNoms(
            ordre(preferences.getString(AFFICHAGE, null)),
            champs(preferences.getString(CHAMPS, null), preferences.getString(TRI, null)),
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

/** Champs du tri, écrits à la suite ou touchés dans l'ordre voulu ; rien n'est retenu tant que l'un d'eux est inconnu. */
@Composable
private fun ChampsDuTri(champs: List<ChampTri>, onChoix: (List<ChampTri>) -> Unit) {
    var texte by rememberSaveable { mutableStateOf(ecrireChamps(champs)) }
    val (lus, inconnus) = lireChamps(texte)
    fun ecrire(voulu: String) {
        texte = voulu
        val (choisis, autres) = lireChamps(voulu)
        if (choisis.isNotEmpty() && autres.isEmpty()) onChoix(choisis)
    }
    ChampBloc(texte, "Trier les contacts par", changer = ::ecrire)
    if (inconnus.isNotEmpty() || lus.isEmpty()) {
        Text(
            if (lus.isEmpty() && inconnus.isEmpty()) "Indiquer au moins un champ" else "Champ inconnu : ${inconnus.joinToString(", ")}",
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(horizontal = MARGE_CONTENU),
        )
    }
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ChampTri.entries.forEach { champ ->
            val rang = lus.indexOf(champ)
            FilterChip(
                rang >= 0,
                onClick = { ecrire(ecrireChamps(if (rang >= 0) lus - champ else lus + champ)) },
                label = { Text(if (rang >= 0) "${rang + 1}. ${champ.nom}" else champ.nom) },
                shape = CircleShape,
            )
        }
    }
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
            // [impl->req~theme-au-choix~1]
            Bloc {
                var theme by remember { mutableStateOf(app.theme) }
                ListeDeroulante("Thème", ThemeVoulu.entries, theme, { it.libelle }) {
                    theme = it
                    app.theme = it
                }
            }
            TitreBloc("Noms")
            Bloc {
                ListeDeroulante("Afficher les noms", OrdreNomFfi.entries, reglage.affichage, ::libelle) { regler(reglage.copy(affichage = it)) }
                Filet()
                // [impl->req~casse-des-noms~1]
                ListeDeroulante("Écrire les noms en", CasseNomFfi.entries, reglage.casse, ::libelle) { regler(reglage.copy(casse = it)) }
                Filet()
                // [impl->req~tri-sur-plusieurs-champs~1]
                ChampsDuTri(reglage.tri) { regler(reglage.copy(tri = it)) }
            }
            Aide("Les champs du tri se séparent par des virgules : le premier fait les titres de la liste, les suivants départagent.")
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
            TitreBloc("Relations dans une fiche")
            // [impl->req~relations-de-la-fiche-au-choix~1]
            Bloc {
                var volets by remember { mutableStateOf(app.voletsRelations) }
                volets.entries.forEachIndexed { rang, (categorie, volet) ->
                    if (rang > 0) Filet()
                    ListeDeroulante(libelle(categorie), Volet.entries, volet, { it.nom }) {
                        volets = volets + (categorie to it)
                        app.voletsRelations = volets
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
