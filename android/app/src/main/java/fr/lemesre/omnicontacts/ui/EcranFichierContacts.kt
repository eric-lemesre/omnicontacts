// Écran « Importer et exporter » : tous les contacts dans un fichier vCard, et
// l'inverse, après aperçu.
// [impl->req~export-vcard-complet~1]
// [impl->req~import-d-un-fichier-vcard~1]
package fr.lemesre.omnicontacts.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.fichier.FichierContacts
import fr.lemesre.omnicontacts.fichier.resumeImport
import java.time.LocalDate

private const val COMPLET = "Complet (vCard 4.0)"
private const val COMPATIBLE = "Compatible (vCard 3.0)"

@Composable
fun EcranFichierContacts(app: OmniContactsApp, retour: () -> Unit) {
    val operations = app.fichierContacts
    var complet by rememberSaveable { mutableStateOf(true) }
    var entree by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        if (entree && !operations.occupe) operations.message = null
        entree = false
    }
    val versFichier = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/x-vcard")) { choisi ->
        choisi?.let { operations.exporter(it, complet) }
    }
    val depuisFichier = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { choisi ->
        choisi?.let { operations.ouvrir(it) }
    }
    Cadre(titre = "Importer et exporter", retour = retour, panneau = false) {
        Blocs {
            if (operations.occupe) Aide("En cours…")
            operations.message?.let { Aide(it) }
            TitreBloc("Exporter")
            Bloc {
                LigneChoix("Format", if (complet) COMPLET else COMPATIBLE, listOf(COMPLET to { complet = true }, COMPATIBLE to { complet = false }))
                Filet()
                LigneReglage("Exporter tous les contacts", "Photos, groupes, relations, notes et clés compris") {
                    versFichier.launch(FichierContacts.nomPropose(LocalDate.now()))
                }
            }
            Aide(
                if (complet) {
                    "Le format complet ne perd rien quand OmniContacts le relit. D'autres applications ne lisent que le format compatible."
                } else {
                    "Le format compatible se lit presque partout. Une relation avec quelqu'un dont le nom n'est pas unique n'y figure pas."
                },
            )
            Aide("Ce fichier n'est pas chiffré : qui l'ouvre lit tous vos contacts. Pour une copie protégée, utilisez « Sauvegarde ».")
            TitreBloc("Importer")
            Bloc {
                LigneReglage("Importer un fichier vCard", "Son contenu s'annonce avant tout changement") { depuisFichier.launch(arrayOf("*/*")) }
            }
            Aide("Vos contacts gardent ce qu'ils ont. Le fichier devient une source, que vous pouvez retirer dans « Sources ».")
        }
    }
    operations.lu?.let { fichier ->
        Confirmation(
            "Importer ce fichier ?",
            "${fichier.nom} : ${resumeImport(fichier.apercu)}.",
            "Importer",
            onFermer = { operations.lu = null },
        ) { operations.importer(fichier) }
    }
}
