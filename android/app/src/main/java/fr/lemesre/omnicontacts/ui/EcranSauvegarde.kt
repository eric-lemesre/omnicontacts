// Écran « Sauvegarde » : activer, régler et lancer la sauvegarde chiffrée,
// restaurer un fichier après en avoir vu le contenu, revenir en arrière.
// [impl->req~sauvegarde-automatique~1]
// [impl->req~restauration-complete~1]
package fr.lemesre.omnicontacts.ui

import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.rappels.Rappels
import fr.lemesre.omnicontacts.sauvegarde.EtatSauvegarde
import fr.lemesre.omnicontacts.sauvegarde.SauvegardeRefusee
import fr.lemesre.omnicontacts.sauvegarde.Sauvegardes
import java.io.IOException
import java.security.GeneralSecurityException
import kotlinx.coroutines.launch

private val RYTHMES = listOf(1 to "Chaque jour", 7 to "Chaque semaine", 30 to "Chaque mois")
private val COPIES = listOf(3, 5, 10, 20)

@Composable
fun EcranSauvegarde(app: OmniContactsApp, retour: () -> Unit) {
    var etat by remember { mutableStateOf<EtatSauvegarde?>(null) }
    var retourPossible by remember { mutableStateOf(false) }
    val operations = app.sauvegardes
    var entree by rememberSaveable { mutableStateOf(true) }
    var dossier by rememberSaveable { mutableStateOf<Uri?>(null) }
    var fichier by rememberSaveable { mutableStateOf<Uri?>(null) }
    var aRevenir by remember { mutableStateOf(false) }
    var aArreter by remember { mutableStateOf(false) }
    val portee = rememberCoroutineScope()

    suspend fun charger() = horsInterface { app.sauvegardes.etat() to app.sauvegardes.retourPossible }.let {
        etat = it.first
        retourPossible = it.second
    }
    // Rechargé aussi quand une opération lancée avant une rotation s'achève.
    LaunchedEffect(operations.occupe) {
        if (entree && !operations.occupe) {
            operations.message = null
            operations.ouverte = null
        }
        entree = false
        charger()
    }

    /** Lance une action longue ; elle rend le message à montrer. */
    fun lancer(action: () -> String) {
        if (operations.occupe) return
        operations.occupe = true
        operations.message = null
        // La portée de l'application : une restauration entamée s'achève même si l'écran est quitté.
        app.portee.launch {
            operations.message = try {
                horsInterface(action)
            } catch (erreur: SauvegardeRefusee) {
                erreur.message
            } catch (erreur: ErreurFfi) {
                "Restauration refusée : ${erreur.message}"
            } catch (erreur: IOException) {
                "Fichier inaccessible (${erreur.message ?: erreur.javaClass.simpleName})"
            } catch (erreur: SecurityException) {
                "Accès refusé au fichier ou au dossier (${erreur.javaClass.simpleName})"
            } catch (erreur: GeneralSecurityException) {
                "Coffre indisponible (${erreur.javaClass.simpleName})"
            } catch (_: OutOfMemoryError) {
                "Mémoire insuffisante"
            }
            operations.occupe = false
        }
    }

    val choixDossier = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { it?.let { dossier = it } }
    val choixFichier = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let { fichier = it } }

    Cadre(titre = "Sauvegarde", retour = retour, panneau = false) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (operations.occupe) Note("En cours…")
            operations.message?.let { Note(it) }
            TitreBloc("Sauvegarde automatique")
            Bloc {
                val reglage = etat
                if (reglage == null) {
                    LigneReglage("Choisir un dossier", "Fiches, relations, groupes et réglages, dans un fichier chiffré") {
                        choixDossier.launch(null)
                    }
                } else {
                    Reglages(reglage) { jours, garder ->
                        portee.launch {
                            horsInterface { app.sauvegardes.regler(jours, garder) }
                            charger()
                        }
                    }
                    Filet()
                    LigneReglage("Sauvegarder maintenant", dernier(reglage)) {
                        lancer { app.sauvegardes.executer(System.currentTimeMillis()) ?: "Sauvegarde écrite dans le dossier" }
                    }
                    Filet()
                    LigneReglage("Changer de dossier ou de mot de passe") { choixDossier.launch(reglage.dossier) }
                    Filet()
                    LigneReglage("Arrêter la sauvegarde") { aArreter = true }
                }
            }
            TitreBloc("Restauration")
            Bloc {
                LigneReglage("Restaurer une sauvegarde", "Son contenu s'affiche avant tout changement") {
                    choixFichier.launch(arrayOf("*/*"))
                }
                if (retourPossible) {
                    Filet()
                    LigneReglage("Annuler la dernière restauration", "Revenir aux contacts d'avant") { aRevenir = true }
                }
            }
            Note(
                "Les mots de passe de vos carnets n'entrent pas dans la sauvegarde : sur un autre téléphone, il faudra les " +
                    "ressaisir. Sans le mot de passe de la sauvegarde, personne ne peut l'ouvrir, pas même vous : gardez-le ailleurs.",
            )
        }
    }

    dossier?.let { choisi ->
        DialogueNouveauMotDePasse(onFermer = { dossier = null }) { motDePasse ->
            dossier = null
            lancer {
                app.sauvegardes.activer(choisi, motDePasse)
                app.sauvegardes.executer(System.currentTimeMillis()) ?: "Sauvegarde activée ; la première est écrite dans le dossier"
            }
        }
    }
    fichier?.let { choisi ->
        DialogueMotDePasse(onFermer = { fichier = null }) { motDePasse ->
            fichier = null
            lancer {
                operations.ouverte = operations.ouvrir(choisi, motDePasse)
                "Sauvegarde ouverte"
            }
        }
    }
    operations.ouverte?.let { sauvegarde ->
        Confirmation(
            "Restaurer cette sauvegarde ?",
            "Elle contient ${sauvegarde.apercu.fiches} ${if (sauvegarde.apercu.fiches > 1u) "contacts" else "contact"}" +
                (sauvegarde.apercu.sources.takeIf { it.isNotEmpty() }?.joinToString(prefix = " et les sources ", transform = { "« $it »" }) ?: "") +
                ". Tous vos contacts et réglages présents seront remplacés ; vous pourrez annuler.",
            "Restaurer",
            onFermer = { operations.ouverte = null },
        ) {
            lancer {
                app.sauvegardes.restaurer(sauvegarde.archive)
                listOfNotNull(
                    "Sauvegarde restaurée.",
                    "Choisissez un dossier pour sauvegarder aussi ce téléphone.".takeIf { app.sauvegardes.etat() == null },
                    "Ouvrez « Rappels d'anniversaire » pour autoriser les notifications."
                        .takeIf { app.rappels.actif && !Rappels.autorises(app) },
                ).joinToString(" ")
            }
        }
    }
    if (aRevenir) {
        Confirmation(
            "Annuler la dernière restauration ?",
            "Vos contacts et réglages redeviennent ceux d'avant la restauration. Ce que vous avez changé depuis est perdu.",
            "Revenir en arrière",
            onFermer = { aRevenir = false },
        ) {
            lancer {
                app.sauvegardes.revenir()
                "Contacts d'avant la restauration rétablis"
            }
        }
    }
    if (aArreter) {
        Confirmation(
            "Arrêter la sauvegarde ?",
            "Les fichiers déjà écrits restent dans le dossier.",
            "Arrêter",
            onFermer = { aArreter = false },
        ) {
            lancer {
                app.sauvegardes.arreter()
                "Sauvegarde arrêtée"
            }
        }
    }
}

private fun dernier(etat: EtatSauvegarde): String =
    etat.echec ?: if (etat.derniere == 0L) {
        "Aucune encore"
    } else {
        "Dernière : ${DateUtils.getRelativeTimeSpanString(etat.derniere, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)}"
    }

@Composable
private fun Reglages(etat: EtatSauvegarde, onChange: (jours: Int, garder: Int) -> Unit) {
    LigneChoix("Fréquence", RYTHMES.firstOrNull { it.first == etat.jours }?.second ?: "Tous les ${etat.jours} jours",
        RYTHMES.map { (jours, nom) -> nom to { onChange(jours, etat.garder) } })
    Filet()
    LigneChoix("Copies gardées", "${etat.garder}", COPIES.map { "$it" to { onChange(etat.jours, it) } })
}

@Composable
private fun Note(texte: String) {
    Text(
        texte,
        Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 15.sp,
    )
}

@Composable
private fun DialogueNouveauMotDePasse(onFermer: () -> Unit, onValider: (String) -> Unit) {
    var motDePasse by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var refus by remember { mutableStateOf<String?>(null) }
    DialogueSaisie(
        onDismissRequest = onFermer,
        title = { Text("Mot de passe des sauvegardes") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Il sera demandé pour restaurer. Gardez-le hors de ce téléphone.")
                refus?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                ChampMotDePasse(motDePasse, "Mot de passe") { motDePasse = it }
                ChampMotDePasse(confirmation, "Le même, une seconde fois") { confirmation = it }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                refus = Sauvegardes.refus(motDePasse, confirmation)
                if (refus == null) onValider(motDePasse)
            }) { Text("Activer") }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler") } },
    )
}

@Composable
private fun DialogueMotDePasse(onFermer: () -> Unit, onValider: (String) -> Unit) {
    var motDePasse by remember { mutableStateOf("") }
    DialogueSaisie(
        onDismissRequest = onFermer,
        title = { Text("Ouvrir la sauvegarde") },
        text = { ChampMotDePasse(motDePasse, "Mot de passe de la sauvegarde") { motDePasse = it } },
        confirmButton = { TextButton(onClick = { onValider(motDePasse) }, enabled = motDePasse.isNotEmpty()) { Text("Ouvrir") } },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler") } },
    )
}
