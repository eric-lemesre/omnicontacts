// Saisie d'une fiche, existante ou nouvelle : un bloc par champ, les champs
// rares sous « Plus ». Rien n'est écrit avant « Enregistrer » ; une fiche
// nouvelle abandonnée n'existe pas.
// [impl->req~consultation-avant-edition~1]
package fr.lemesre.unicontacts.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.unicontacts.UnicontactsApp
import fr.lemesre.unicontacts.coeur.ChampFfi
import fr.lemesre.unicontacts.coeur.ErreurFfi
import fr.lemesre.unicontacts.compte.Compte
import kotlinx.coroutines.launch

/** Champs édités comme du texte : tous, sauf ceux qui ont leur section (relations, groupes, dates). */
val champsEditables: List<ChampFfi> = ChampFfi.entries.filter {
    it !in setOf(ChampFfi.RELATION, ChampFfi.GROUPES, ChampFfi.DATES, ChampFfi.ANNIVERSAIRE)
}

/** Vrai pour un champ multivalué : une ligne par valeur. */
fun multivalue(champ: ChampFfi): Boolean =
    champ in setOf(ChampFfi.TELEPHONE, ChampFfi.EMAIL, ChampFfi.ADRESSE, ChampFfi.URL)

/** Champs montrés d'emblée ; les autres viennent sous « Plus », sauf s'ils sont renseignés. */
private val COURANTS = listOf(ChampFfi.NOM_AFFICHE, ChampFfi.TELEPHONE, ChampFfi.EMAIL)
private val RARES = listOf(ChampFfi.ORGANISATION, ChampFfi.FONCTION, ChampFfi.ADRESSE, ChampFfi.URL, ChampFfi.NOTE)

private fun etiquette(champ: ChampFfi): String = when (champ) {
    ChampFfi.NOM_AFFICHE -> "Nom"
    ChampFfi.ORGANISATION -> "Organisation ; service"
    ChampFfi.ADRESSE -> "Adresse (parties séparées par ;)"
    else -> nomCourt(champ)
}

private fun icone(champ: ChampFfi): ImageVector = when (champ) {
    ChampFfi.TELEPHONE -> Icones.Telephone
    ChampFfi.EMAIL -> Icones.Email
    ChampFfi.ADRESSE -> Icones.Lieu
    ChampFfi.ORGANISATION, ChampFfi.FONCTION -> Icones.Travail
    ChampFfi.URL -> Icones.Lien
    ChampFfi.NOTE -> Icones.Note
    else -> Icones.Personne
}

private fun clavier(champ: ChampFfi): KeyboardOptions = when (champ) {
    ChampFfi.TELEPHONE -> KeyboardOptions(keyboardType = KeyboardType.Phone)
    ChampFfi.EMAIL -> KeyboardOptions(keyboardType = KeyboardType.Email)
    ChampFfi.URL -> KeyboardOptions(keyboardType = KeyboardType.Uri)
    ChampFfi.NOTE, ChampFfi.ADRESSE -> KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
    else -> KeyboardOptions(capitalization = KeyboardCapitalization.Words)
}

@Composable
fun EcranEdition(app: UnicontactsApp, id: String?, retour: () -> Unit, onEnregistree: (String) -> Unit) {
    // La saisie survit à une rotation : elle n'est pas encore écrite.
    var initiales by rememberSaveable { mutableStateOf(if (id == null) saisiesInitiales(null) else emptyMap()) }
    var saisies by rememberSaveable { mutableStateOf(initiales) }
    var nomDetaille by rememberSaveable { mutableStateOf(false) }
    var tout by rememberSaveable { mutableStateOf(false) }
    var abandon by remember { mutableStateOf(false) }
    var enCours by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val portee = rememberCoroutineScope()
    LaunchedEffect(id) {
        if (id != null && initiales.isEmpty()) {
            try {
                initiales = saisiesInitiales(horsInterface { app.coeur.fiche(id) })
                saisies = initiales
            } catch (erreur: ErreurFfi) {
                message = erreur.message
            }
        }
    }
    val changements = modifications(initiales, saisies)
    val quitter = { if (changements.isEmpty()) retour() else abandon = true }
    BackHandler(onBack = quitter)

    fun enregistrer() {
        if (changements.isEmpty()) return retour()
        enCours = true
        portee.launch {
            try {
                val enregistree = horsInterface { enregistrer(app, id, changements) }
                Compte.synchroniser()
                onEnregistree(enregistree)
            } catch (erreur: ErreurFfi) {
                message = erreur.message
                enCours = false
            }
        }
    }

    Cadre(
        titre = if (id == null) "Nouveau contact" else "Modifier",
        retour = quitter,
        panneau = false,
        barre = {
            BarreBasse {
                TextButton(onClick = quitter, Modifier.weight(1f)) {
                    Text("Annuler", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = ::enregistrer, Modifier.weight(1f), enabled = !enCours && initiales.isNotEmpty()) {
                    Text("Enregistrer", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (saisies.isEmpty()) return@Column
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                Portrait(id.orEmpty(), saisies[ChampFfi.NOM_AFFICHE].orEmpty().firstOrNull().orEmpty(), 100.dp)
            }
            message?.let { Text(it, Modifier.padding(horizontal = MARGE_CONTENU), color = MaterialTheme.colorScheme.error) }
            val montres = COURANTS + RARES.filter { tout || initiales[it].orEmpty().any(String::isNotBlank) }
            montres.forEach { champ ->
                BlocChamp(
                    champ,
                    saisies[champ].orEmpty(),
                    onSaisie = { rang, texte -> saisies = saisies + (champ to saisir(champ, saisies[champ].orEmpty(), rang, texte)) },
                    complement = {
                        if (champ == ChampFfi.NOM_AFFICHE) {
                            BoutonIcone(
                                if (nomDetaille) Icones.Replier else Icones.Deplier,
                                if (nomDetaille) "Masquer le nom détaillé" else "Afficher le nom détaillé",
                            ) { nomDetaille = !nomDetaille }
                        }
                    },
                )
                if (champ == ChampFfi.NOM_AFFICHE && nomDetaille) {
                    val structure = ChampFfi.NOM_STRUCTURE
                    BlocChamp(structure, saisies[structure].orEmpty(), onSaisie = { rang, texte ->
                        saisies = saisies + (structure to saisir(structure, saisies[structure].orEmpty(), rang, texte))
                    })
                }
            }
            if (!montres.containsAll(RARES)) BoutonPilule("Plus de champs") { tout = true }
            if (id == null) {
                Text(
                    "Groupes, relations et dates s'ajoutent sur la fiche, une fois enregistrée.",
                    Modifier.padding(horizontal = MARGE_CONTENU),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (abandon) {
        AlertDialog(
            onDismissRequest = { abandon = false },
            title = { Text("Abandonner les modifications ?") },
            confirmButton = {
                TextButton(onClick = {
                    abandon = false
                    retour()
                }) { Text("Abandonner") }
            },
            dismissButton = { TextButton(onClick = { abandon = false }) { Text("Continuer la saisie") } },
        )
    }
}

/** Écrit les champs changés ; une fiche nouvelle refusée en chemin est retirée, pour n'en laisser aucune trace. */
private fun enregistrer(app: UnicontactsApp, id: String?, changements: Map<ChampFfi, List<String>>): String {
    val cible = id ?: app.coeur.creerFiche()
    try {
        changements.forEach { (champ, valeurs) -> app.coeur.modifierFiche(cible, champ, valeurs) }
    } catch (erreur: ErreurFfi) {
        if (id == null) app.coeur.supprimerFiche(cible, emptyList())
        throw erreur
    }
    return cible
}

/** Champ et ses lignes, dans un bloc. */
@Composable
private fun BlocChamp(
    champ: ChampFfi,
    lignes: List<String>,
    onSaisie: (rang: Int, texte: String) -> Unit,
    complement: @Composable () -> Unit = {},
) {
    Bloc {
        lignes.forEachIndexed { rang, ligne ->
            Row(Modifier.padding(start = MARGE_CONTENU, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(24.dp)) {
                    if (rang == 0) Icon(icone(champ), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextField(
                    ligne,
                    { onSaisie(rang, it) },
                    label = { Text(if (champ == ChampFfi.NOM_STRUCTURE) PARTIES_NOM.getOrElse(rang) { "" } else etiquette(champ)) },
                    singleLine = champ != ChampFfi.NOTE,
                    keyboardOptions = clavier(champ),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.weight(1f),
                )
                if (rang == 0) complement()
            }
        }
    }
}
