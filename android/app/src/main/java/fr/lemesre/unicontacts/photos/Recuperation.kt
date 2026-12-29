// Photos demandées à des services en ligne : services activés un par un,
// récupération lancée par l'utilisateur seul, photos trouvées à revoir.
// [impl->req~fournisseurs-desactives-par-defaut~1]
// [impl->req~recuperation-a-la-demande~1]
// [impl->req~revue-des-photos-recuperees~1]
package fr.lemesre.unicontacts.photos

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import fr.lemesre.unicontacts.coeur.Coeur
import fr.lemesre.unicontacts.coeur.ErreurFfi
import fr.lemesre.unicontacts.coeur.fournisseursPhotos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/** Photo trouvée en ligne, à revoir. */
data class Trouvaille(val fiche: String, val photo: String) {
    val texte: String get() = "$fiche $photo"

    companion object {
        fun lire(texte: String): Trouvaille? = texte.split(' ').takeIf { it.size == 2 }?.let { (fiche, photo) -> Trouvaille(fiche, photo) }
    }
}

/** Avancement d'une récupération ; [arretes] : services abandonnés en route, et pourquoi. */
data class Avancement(val faites: Int, val total: Int, val trouvees: Int = 0, val arretes: Map<String, String> = emptyMap(), val finie: Boolean = false)

/** Services à interroger encore : choisis, toujours activés, et pas abandonnés en route. */
fun aInterroger(choisis: Set<String>, actifs: Set<String>, arretes: Set<String>): Set<String> = (choisis intersect actifs) - arretes

/** Échecs de suite après lesquels un service est abandonné : il ne répondra pas mieux aux suivantes. */
private const val ECHECS_MAX = 3

class Recuperation(private val preferences: SharedPreferences, private val portee: CoroutineScope, private val ouvrirCoeur: () -> Coeur) {
    /** Codes des services activés ; aucun tant que l'utilisateur n'en active pas. */
    var actifs: Set<String>
        get() = preferences.getStringSet(ACTIFS, null).orEmpty().toSet()
        set(voulus) = preferences.edit { putStringSet(ACTIFS, voulus) }

    /** Photos trouvées, pas encore revues. */
    var aRevoir: List<Trouvaille>
        get() = preferences.getStringSet(A_REVOIR, null).orEmpty().sorted().mapNotNull(Trouvaille::lire)
        private set(voulues) = preferences.edit { putStringSet(A_REVOIR, voulues.map { it.texte }.toSet()) }

    /** Récupération en cours, ou la dernière ; null si aucune depuis l'ouverture. */
    var avancement by mutableStateOf<Avancement?>(null)
        private set

    private var travail: Job? = null

    /** Lance la récupération, seulement à la demande de l'utilisateur ; elle se poursuit hors de l'écran. */
    fun lancer(fiches: List<String>, choisis: Set<String>) {
        if (travail?.isActive == true) return
        avancement = Avancement(0, fiches.size)
        val coeur = ouvrirCoeur()
        val noms = nomsServices()
        travail = portee.launch(Dispatchers.IO) {
            var etat = Avancement(0, fiches.size)
            val echecs = mutableMapOf<String, Int>()
            for (fiche in fiches) {
                for (service in aInterroger(choisis, actifs, etat.arretes.keys)) {
                    ensureActive()
                    try {
                        val images = coeur.chercherPhotos(fiche, service)
                        echecs.remove(service)
                        val nouvelles = images.mapNotNull { ajouter(coeur, fiche, it, noms[service] ?: service) }
                        if (nouvelles.isNotEmpty()) aRevoir = aRevoir + nouvelles
                        etat = etat.copy(trouvees = etat.trouvees + nouvelles.size)
                    } catch (erreur: ErreurFfi.Limite) {
                        etat = etat.copy(arretes = etat.arretes + (service to erreur.message.orEmpty()))
                    } catch (erreur: ErreurFfi.Introuvable) {
                        // Fiche supprimée entre-temps.
                        break
                    } catch (erreur: ErreurFfi) {
                        val suite = (echecs[service] ?: 0) + 1
                        echecs[service] = suite
                        if (suite >= ECHECS_MAX || fiches.size == 1) {
                            etat = etat.copy(arretes = etat.arretes + (service to erreur.message.orEmpty()))
                        }
                    }
                }
                etat = etat.copy(faites = etat.faites + 1)
                avancement = etat
            }
        }.also { lance ->
            lance.invokeOnCompletion { avancement = avancement?.copy(finie = true) }
        }
    }

    fun arreter() {
        travail?.cancel()
    }

    private fun nomsServices(): Map<String, String> = fournisseursPhotos().associate { it.code to it.nom }

    /** Ajoute une image aux candidates ; null si elle est illisible ou déjà connue. */
    private fun ajouter(coeur: Coeur, fiche: String, octets: ByteArray, provenance: String): Trouvaille? {
        val image = decoder(octets, Images.COTE) ?: return null
        val connues = coeur.photos(fiche).map { it.id }.toSet()
        val photo = coeur.ajouterPhoto(fiche, Images.cadrer(image, Cadrage()), provenance, false)
        return Trouvaille(fiche, photo).takeIf { photo !in connues }
    }

    /** Clôt la revue : les photos [retenues] le deviennent, les autres restent candidates sur leur fiche. */
    fun clore(retenues: Collection<Trouvaille>, vues: Collection<Trouvaille>) {
        val coeur = ouvrirCoeur()
        for (trouvaille in retenues) {
            try {
                coeur.retenirPhoto(trouvaille.fiche, trouvaille.photo)
            } catch (_: ErreurFfi.Refuse) {
                // Photo ou fiche disparue depuis : rien à retenir.
            }
        }
        aRevoir = aRevoir - vues.toSet()
    }

    private companion object {
        const val ACTIFS = "photos.services"
        const val A_REVOIR = "photos.a_revoir"
    }
}
