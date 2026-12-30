// Moyens préférés d'une fiche : un bloc pour le travail, un pour le privé ;
// les moyens choisis dans leur ordre, le premier marqué d'une étoile, puis
// ceux qu'on peut ajouter. Bâti comme l'écran « Modifier ».
// [impl->req~classements-pro-perso~2]
package fr.lemesre.omnicontacts.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.canaux.Numeros.avecDrapeau
import fr.lemesre.omnicontacts.canaux.Numeros.lisible
import fr.lemesre.omnicontacts.coeur.CanalFfi
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.FicheFfi
import kotlinx.coroutines.launch

/** Classement où [cle] passe en tête. */
fun enTete(ordre: List<String>, cle: String): List<String> = listOf(cle) + (ordre - cle)

@Composable
fun EcranMoyensPreferes(app: OmniContactsApp, id: String, retour: () -> Unit) {
    var fiche by remember { mutableStateOf<FicheFfi?>(null) }
    var pro by rememberSaveable { mutableStateOf<List<String>?>(null) }
    var perso by rememberSaveable { mutableStateOf<List<String>?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var enCours by remember { mutableStateOf(false) }
    val portee = rememberCoroutineScope()
    LaunchedEffect(id) {
        try {
            val lue = horsInterface { app.coeur.fiche(id) }
            pro = pro ?: lue.classementPro
            perso = perso ?: lue.classementPerso
            fiche = lue
        } catch (erreur: ErreurFfi) {
            message = erreur.message
        }
    }
    val modifie = fiche?.let { pro != it.classementPro || perso != it.classementPerso } == true
    var abandon by rememberSaveable { mutableStateOf(false) }
    val quitter = { if (modifie) abandon = true else retour() }
    BackHandler(enabled = enCours || modifie) { if (!enCours) quitter() }

    fun enregistrer() {
        val (travail, prive) = (pro ?: return) to (perso ?: return)
        enCours = true
        portee.launch {
            try {
                horsInterface {
                    app.coeur.classerCanaux(id, true, travail)
                    app.coeur.classerCanaux(id, false, prive)
                }
                retour()
            } catch (erreur: ErreurFfi) {
                message = erreur.message
                enCours = false
            }
        }
    }

    Cadre(
        titre = "Moyens préférés",
        retour = quitter,
        panneau = false,
        barre = {
            BarreBasse {
                TextButton(onClick = quitter, Modifier.weight(1f), enabled = !enCours) {
                    Text("Annuler", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = ::enregistrer, Modifier.weight(1f), enabled = !enCours && fiche != null) {
                    Text("Enregistrer", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            message?.let { Text(it, Modifier.padding(horizontal = MARGE_CONTENU), color = MaterialTheme.colorScheme.error) }
            val lue = fiche ?: return@Column
            Text(
                "Le premier moyen de chaque liste porte une étoile sur la fiche de ${lue.nom}. Une liste vide reprend l'autre.",
                Modifier.padding(horizontal = 18.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 15.sp,
            )
            BlocClassement("Pour le travail", Icones.Travail, lue, pro.orEmpty()) { pro = it }
            BlocClassement("En privé", Icones.Personne, lue, perso.orEmpty()) { perso = it }
        }
    }
    if (abandon) DialogueAbandon(onContinuer = { abandon = false }, onAbandonner = retour)
}

/** Un classement : les moyens choisis, puis, à la demande, ceux qui restent. */
@Composable
private fun BlocClassement(titre: String, icone: ImageVector, fiche: FicheFfi, ordre: List<String>, changer: (List<String>) -> Unit) {
    var choix by rememberSaveable { mutableStateOf(false) }
    val choisis = ordre.mapNotNull { cle -> fiche.canaux.firstOrNull { it.cle == cle } }
    val restants = fiche.canaux.filter { it.cle !in ordre }
    BlocSaisie(icone) {
        Text(
            titre,
            Modifier.padding(start = 16.dp, top = 14.dp, bottom = 6.dp),
            color = MaterialTheme.colorScheme.primary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
        choisis.forEachIndexed { rang, canal ->
            if (rang > 0) Filet(debut = 16.dp)
            LigneMoyen(
                fiche,
                canal,
                action = "Mettre en premier".takeIf { rang > 0 },
                onClick = { changer(enTete(ordre, canal.cle)) },
            ) {
                if (rang == 0) {
                    Icon(Icones.Etoile, contentDescription = "Préféré", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                }
                BoutonRetirer("Retirer ${canal.libelle} ${lisible(canal.identifiant)}") { changer(ordre - canal.cle) }
            }
        }
        if (restants.isNotEmpty()) {
            LigneAction(if (choix) "Masquer les autres moyens" else "Ajouter un moyen", if (choix) Icones.Replier else Icones.Ajouter) { choix = !choix }
        }
        if (choix) {
            restants.forEach { canal ->
                LigneMoyen(fiche, canal, action = "Ajouter", onClick = { changer(ordre + canal.cle) }) {}
            }
        }
    }
}

/** Un moyen de joindre la personne : son icône, sa nature et son type, son numéro ou son adresse. */
@Composable
private fun LigneMoyen(fiche: FicheFfi, canal: CanalFfi, action: String?, onClick: () -> Unit, fin: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).heightIn(min = 56.dp)
                .then(if (action == null) Modifier else Modifier.clickable(role = Role.Button, onClickLabel = action, onClick = onClick))
                .padding(start = 16.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PastilleCanal(canal, 32.dp)
            Column(Modifier.fillMaxWidth().padding(start = 14.dp)) {
                val type = typeDe(fiche, listOf(canal))
                Text(
                    listOfNotNull(canal.libelle, type.takeIf { canal.code != "email" }).joinToString(" · "),
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(avecDrapeau(canal.identifiant), fontSize = 17.sp)
            }
        }
        fin()
    }
}
