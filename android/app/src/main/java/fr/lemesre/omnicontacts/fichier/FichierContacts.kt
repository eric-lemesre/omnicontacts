// Export de tous les contacts dans un fichier vCard, et import d'un tel
// fichier après aperçu (ADR-0030). Le travail survit à l'écran qui le lance.
// [impl->req~export-vcard-complet~1]
// [impl->req~import-d-un-fichier-vcard~1]
package fr.lemesre.omnicontacts.fichier

import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.lemesre.omnicontacts.OmniContactsApp
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.ImportFfi
import fr.lemesre.omnicontacts.compte.Compte
import java.io.IOException
import java.time.LocalDate
import kotlin.concurrent.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Fichier lu, et ce que donnerait son import. */
class FichierLu(val nom: String, val texte: String, val apercu: ImportFfi)

class FichierContacts(private val app: OmniContactsApp) {
    var occupe by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
    var lu by mutableStateOf<FichierLu?>(null)

    private fun lancer(action: suspend () -> String?) {
        if (occupe) return
        occupe = true
        message = null
        app.portee.launch {
            message = try {
                action()
            } catch (erreur: ErreurFfi) {
                erreur.message
            } catch (erreur: IOException) {
                "Fichier inaccessible (${erreur.message ?: erreur.javaClass.simpleName})"
            } catch (erreur: SecurityException) {
                "Accès refusé au fichier (${erreur.javaClass.simpleName})"
            } catch (_: OutOfMemoryError) {
                "Mémoire insuffisante"
            } finally {
                occupe = false
            }
        }
    }

    fun exporter(fichier: Uri, complet: Boolean) = lancer {
        val nombre = withContext(Dispatchers.IO) { ecrire(fichier, complet) }
        if (nombre == 1) "1 contact exporté" else "$nombre contacts exportés"
    }

    private fun ecrire(fichier: Uri, complet: Boolean): Int {
        val ids = app.coeur.fiches().map { it.id }
        val etat = app.synchronisations
        // « wt » : un fichier remplacé ne garde pas la fin du précédent.
        val sortie = app.contentResolver.openOutputStream(fichier, "wt") ?: throw IOException("écriture impossible")
        sortie.buffered().use { flux ->
            // Par lots : toutes les photos ne tiendraient pas en mémoire.
            ids.chunked(LOT).forEach { lot ->
                val portraits = lot.mapNotNull { id -> app.photos.octets(id, etat)?.let { id to it } }.toMap()
                flux.write(app.coeur.exporterVcard(lot, complet, portraits).toByteArray())
            }
        }
        return ids.size
    }

    /** Lit un fichier et en prépare l'aperçu ; rien ne change encore. */
    fun ouvrir(fichier: Uri) = lancer {
        lu = withContext(Dispatchers.IO) {
            val octets = app.contentResolver.openInputStream(fichier)?.use { it.readNBytes(TAILLE_MAX + 1) } ?: throw IOException("lecture impossible")
            if (octets.size > TAILLE_MAX) throw IOException("plus de ${TAILLE_MAX / (1024 * 1024)} Mo")
            val nom = nomDe(fichier)
            val texte = octets.toString(Charsets.UTF_8)
            FichierLu(nom, texte, app.coeur.apercuVcard(nom, texte))
        }
        null
    }

    fun importer(fichier: FichierLu) {
        lu = null
        lancer {
            val bilan = withContext(Dispatchers.IO) { app.verrouSynchro.withLock { app.coeur.importerVcard(fichier.nom, fichier.texte) } }
            app.fichesArrivees()
            Compte.synchroniser()
            "Import terminé : ${resumeImport(bilan)}."
        }
    }

    private fun nomDe(fichier: Uri): String {
        val nom = app.contentResolver.query(fichier, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
        return "Fichier ${nom ?: "de contacts"}"
    }

    companion object {
        private const val LOT = 50

        /** Quelques milliers de contacts et leurs photos. */
        private const val TAILLE_MAX = 64 * 1024 * 1024

        fun nomPropose(jour: LocalDate): String = "contacts-$jour.vcf"
    }
}

/** Ce que fait un import, en une phrase. */
fun resumeImport(bilan: ImportFfi): String {
    fun compte(nombre: UInt, un: String, plusieurs: String) = if (nombre == 0u) null else if (nombre == 1u) "1 $un" else "$nombre $plusieurs"
    return listOfNotNull(
        compte(bilan.creees, "nouveau contact", "nouveaux contacts"),
        compte(bilan.rattachees, "contact déjà présent, complété au besoin", "contacts déjà présents, complétés au besoin"),
        compte(bilan.decisions, "point à trancher dans « Doublons / fusions »", "points à trancher dans « Doublons / fusions »"),
        compte(bilan.illisibles, "carte illisible, laissée de côté", "cartes illisibles, laissées de côté"),
    ).joinToString(", ")
}
