// Stockage local : import des contacts du téléphone à la demande, puis
// retrait des originaux importés après confirmation explicite (ADR-0015) ;
// carte SIM ajoutée comme source en lecture seule (ADR-0016).
// [impl->req~import-stockage-local~1]
// [impl->req~source-sim-lecture-seule~1]
package fr.lemesre.omnicontacts.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.ImportFfi
import fr.lemesre.omnicontacts.compte.Compte
import fr.lemesre.omnicontacts.stockage.CompteTelephone
import fr.lemesre.omnicontacts.stockage.LectureImpossible
import fr.lemesre.omnicontacts.stockage.StockageLocal
import kotlinx.coroutines.launch

/** Compte rendu lisible d'un import. */
fun compteRendu(bilan: ImportFfi): String = buildList {
    add("${bilan.creees} fiche(s) créée(s)")
    add("${bilan.rattachees} rattachée(s) à une fiche existante")
    if (bilan.decisions > 0u) add("${bilan.decisions} doublon(s) ou fusion(s) à vérifier")
    if (bilan.illisibles > 0u) add("${bilan.illisibles} élément(s) illisible(s) laissé(s) de côté")
}.joinToString(", ")

@Composable
fun SectionStockageLocal(app: OmniContactsApp, recharger: suspend () -> Unit) {
    val contexte = LocalContext.current
    val stockage = remember { StockageLocal(contexte.applicationContext) }
    val portee = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var aRetirer by remember { mutableStateOf<List<String>?>(null) }
    var action by remember { mutableStateOf<(() -> Unit)?>(null) }

    /** Importe tout le stockage local et rend le bilan. */
    fun importer(): ImportFfi {
        val source = app.configurations.reprendre(CompteTelephone("", ""), app.coeur::ajouterSourceImport)
        return app.coeur.importer(source, stockage.lire())
    }

    fun lancer(travail: suspend () -> String) {
        portee.launch {
            message = try {
                travail()
            } catch (erreur: ErreurFfi) {
                erreur.message
            } catch (erreur: LectureImpossible) {
                erreur.message
            } catch (erreur: SecurityException) {
                "Accès aux contacts non accordé (${erreur.javaClass.simpleName})"
            }
            recharger()
        }
    }

    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { accordees ->
        if (accordees.values.all { it }) action?.invoke() else message = "Accès aux contacts non accordé"
        action = null
    }
    fun avecPermissions(suite: () -> Unit) {
        action = suite
        permissions.launch(arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS))
    }

    TitreBloc("Contacts du téléphone")
    Aide("Les contacts rangés hors de tout compte arrivent sans qu'on y touche ; les originaux ne se retirent qu'à votre demande.")
    Bloc {
        LigneAction("Importer les contacts du téléphone") {
            avecPermissions {
                lancer {
                    val bilan = horsInterface { importer() }
                    Compte.synchroniser()
                    "Import : ${compteRendu(bilan)}."
                }
            }
        }
        Filet()
        LigneAction("Retirer les originaux importés", Icones.Corbeille) {
            avecPermissions {
                lancer {
                    // Un import d'abord : la dernière modification locale
                    // rejoint sa fiche avant que l'original parte.
                    horsInterface { importer() }
                    val source = app.configurations.sourceStockageLocal
                    val uids = source?.let { horsInterface { app.coeur.copiesLiees(it) } }.orEmpty()
                    if (uids.isEmpty()) return@lancer "Aucun original importé à retirer."
                    aRetirer = uids
                    "${uids.size} original(aux) importé(s) dans le stockage local."
                }
            }
        }
        message?.let { Text(it, Modifier.padding(horizontal = MARGE_CONTENU, vertical = 10.dp)) }
    }

    aRetirer?.let { uids ->
        AlertDialog(
            onDismissRequest = { aRetirer = null },
            title = { Text("Retirer ${uids.size} contact(s) du téléphone ?") },
            text = {
                Text(
                    "Ces contacts quittent le stockage local du téléphone. Leurs fiches restent dans OmniContacts, " +
                        "qui les publie dans les contacts sous son propre compte.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    aRetirer = null
                    lancer {
                        val retires = horsInterface { stockage.retirer(uids) }
                        // Un dernier import détache les liens devenus sans objet.
                        horsInterface { importer() }
                        Compte.synchroniser()
                        "$retires contact(s) retiré(s) du stockage local."
                    }
                }) { Text("Retirer") }
            },
            dismissButton = { TextButton(onClick = { aRetirer = null }) { Text("Annuler") } },
        )
    }
}

@Composable
fun SectionCarteSim(app: OmniContactsApp, configuree: Boolean, recharger: suspend () -> Unit) {
    val portee = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { accordee ->
        if (!accordee) {
            message = "Accès aux contacts non accordé"
            return@rememberLauncherForActivityResult
        }
        portee.launch {
            message = try {
                val id = horsInterface { app.coeur.ajouterSourceImport("Carte SIM") }
                app.configurations.sourceSim = id
                Compte.synchroniser()
                null
            } catch (erreur: ErreurFfi) {
                erreur.message
            }
            recharger()
        }
    }
    TitreBloc("Carte SIM")
    if (configuree) {
        Aide("Relue à chaque synchronisation : nom et numéro de chaque entrée. Rien n'y est jamais écrit.")
    } else {
        Bloc { LigneAction("Ajouter la carte SIM (lecture seule)") { permission.launch(Manifest.permission.READ_CONTACTS) } }
    }
    message?.let { Refus(it) }
}
