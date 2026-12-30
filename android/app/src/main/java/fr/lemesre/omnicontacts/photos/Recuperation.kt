// Photos demandées à des services en ligne : services activés un par un,
// récupération lancée par l'utilisateur seul, photos trouvées à revoir.
// [impl->req~fournisseurs-desactives-par-defaut~1]
// [impl->req~recuperation-a-la-demande~1]
// [impl->req~revue-des-photos-recuperees~1]
package fr.lemesre.omnicontacts.photos

import android.content.SharedPreferences
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.core.graphics.get
import fr.lemesre.omnicontacts.coeur.Coeur
import fr.lemesre.omnicontacts.coeur.ErreurFfi
import fr.lemesre.omnicontacts.coeur.RechercheFfi
import fr.lemesre.omnicontacts.coeur.fournisseursPhotos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Photo trouvée en ligne, à revoir. */
data class Trouvaille(val fiche: String, val photo: String) {
    val texte: String get() = "$fiche $photo"

    companion object {
        fun lire(texte: String): Trouvaille? = texte.split(' ').takeIf { it.size == 2 }?.let { (fiche, photo) -> Trouvaille(fiche, photo) }
    }
}

/** Échecs d'un service : en tout, de suite, et le dernier motif ; [abandonne] s'il n'est plus interrogé. */
data class Echecs(val nombre: Int, val suite: Int, val motif: String, val abandonne: Boolean)

/** Avancement d'une récupération. */
data class Avancement(
    val faites: Int,
    val total: Int,
    val trouvees: Int = 0,
    val echecs: Map<String, Echecs> = emptyMap(),
    val arret: Boolean = false,
    val finie: Boolean = false,
) {
    /** Compte la réponse d'un service ; une fiche pour laquelle il n'a pas été interrogé n'y change rien. */
    fun apres(service: String, reponse: RechercheFfi): Avancement {
        if (!reponse.interroge) return this
        val avant = echecs[service]
        val motif = reponse.echec ?: return if (avant == null) this else copy(echecs = echecs + (service to avant.copy(suite = 0)))
        val suite = (avant?.suite ?: 0) + 1
        return copy(echecs = echecs + (service to Echecs((avant?.nombre ?: 0) + 1, suite, motif, reponse.limite || suite >= ECHECS_MAX)))
    }
}

/** Services enregistrés dans [texte] ; aucun tant que l'utilisateur n'en active pas. */
fun servicesActifs(texte: String?): Set<String> = texte?.split(' ')?.filter { it.isNotEmpty() }?.toSet().orEmpty()

/** Services à interroger encore : choisis, toujours activés, et pas abandonnés en route. */
fun aInterroger(choisis: Set<String>, actifs: Set<String>, echecs: Map<String, Echecs>): Set<String> =
    (choisis intersect actifs).filterNot { echecs[it]?.abandonne == true }.toSet()

/** Échecs de suite après lesquels un service est abandonné : il ne répondra pas mieux aux demandes suivantes. */
private const val ECHECS_MAX = 3

/** Points comparés par côté pour reconnaître un motif. */
private const val GRILLE = 60

/** Image à deux couleurs au plus : le motif que GitHub donne aux comptes sans photo, jamais un portrait. */
private fun estUnMotif(image: Bitmap): Boolean {
    val couleurs = HashSet<Int>()
    for (y in 0 until GRILLE) {
        for (x in 0 until GRILLE) {
            couleurs += image[x * image.width / GRILLE, y * image.height / GRILLE]
            if (couleurs.size > 2) return false
        }
    }
    return true
}

class Recuperation(private val preferences: SharedPreferences, private val portee: CoroutineScope, private val ouvrirCoeur: () -> Coeur) {
    /** Codes des services activés. En texte, comme les autres réglages, pour suivre la sauvegarde. */
    var actifs: Set<String>
        get() = servicesActifs(preferences.getString(ACTIFS, null))
        set(voulus) = preferences.edit { putString(ACTIFS, voulus.joinToString(" ")) }

    /** Photos trouvées, pas encore revues. */
    var aRevoir by mutableStateOf(lireARevoir())
        private set

    /** Récupération en cours, ou la dernière ; null si aucune depuis l'ouverture. */
    var avancement by mutableStateOf<Avancement?>(null)
        private set

    private var travail: Job? = null

    /** Tenu le temps d'écrire une trouvaille ou de changer la liste à revoir. */
    private val verrou = Any()

    private fun lireARevoir(): List<Trouvaille> = preferences.getString(A_REVOIR, null)?.lines().orEmpty().mapNotNull(Trouvaille::lire)

    private fun changerARevoir(changement: (List<Trouvaille>) -> List<Trouvaille>) = synchronized(verrou) {
        aRevoir = changement(aRevoir)
        preferences.edit { putString(A_REVOIR, aRevoir.joinToString("\n") { it.texte }) }
    }

    /** Lance la récupération, seulement à la demande de l'utilisateur ; elle se poursuit hors de l'écran. */
    fun lancer(fiches: List<String>, choisis: Set<String>) {
        if (travail?.isActive == true) return
        avancement = Avancement(0, fiches.size)
        travail = portee.launch(Dispatchers.IO) {
            val coeur = ouvrirCoeur()
            val noms = fournisseursPhotos().associate { it.code to it.nom }
            var etat = Avancement(0, fiches.size)
            for (fiche in fiches) {
                for (service in aInterroger(choisis, actifs, etat.echecs)) {
                    ensureActive()
                    val reponse = coeur.chercherPhotos(fiche, service)
                    for (image in reponse.images) {
                        val nouvelle = synchronized(verrou) { if (isActive) ajouter(coeur, fiche, image, noms[service] ?: service) else null }
                        if (nouvelle != null) {
                            changerARevoir { it + nouvelle }
                            etat = etat.copy(trouvees = etat.trouvees + 1)
                        }
                    }
                    etat = etat.apres(service, reponse)
                }
                etat = etat.copy(faites = etat.faites + 1)
                if (isActive) avancement = etat
            }
        }.also { lance ->
            lance.invokeOnCompletion { avancement = avancement?.copy(finie = true) }
        }
    }

    /** Arrête la récupération ; la demande déjà partie s'achève, sans que sa réponse serve. */
    fun arreter() = synchronized(verrou) {
        if (travail?.isActive == true) {
            avancement = avancement?.copy(arret = true)
            travail?.cancel()
        }
    }

    /** La base et les réglages viennent d'être remplacés. */
    fun recharger() = synchronized(verrou) {
        aRevoir = lireARevoir()
        avancement = null
    }

    /** Met à la revue une image venue de [provenance] ; faux si elle ne convient pas ou est déjà connue. */
    fun proposer(fiche: String, octets: ByteArray, provenance: String): Boolean = synchronized(verrou) {
        val nouvelle = ajouter(ouvrirCoeur(), fiche, octets, provenance) ?: return false
        changerARevoir { it + nouvelle }
        true
    }

    /** Ajoute une image aux candidates ; null si elle ne convient pas, est déjà connue, ou si la fiche a disparu. */
    private fun ajouter(coeur: Coeur, fiche: String, octets: ByteArray, provenance: String): Trouvaille? {
        val image = decoder(octets, Images.COTE)?.takeUnless(::estUnMotif) ?: return null
        return try {
            val connues = coeur.photos(fiche).map { it.id }.toSet()
            val photo = coeur.ajouterPhoto(fiche, Images.cadrer(image, Cadrage()), provenance, false)
            Trouvaille(fiche, photo).takeIf { photo !in connues }
        } catch (_: ErreurFfi.Refuse) {
            null
        } catch (_: ErreurFfi.Introuvable) {
            null
        }
    }

    /** Clôt la revue des photos [vues] : les [retenues] le deviennent, les autres restent candidates sur leur fiche. */
    fun clore(retenues: Collection<Trouvaille>, vues: Collection<Trouvaille>) {
        val coeur = ouvrirCoeur()
        for (trouvaille in retenues) {
            try {
                coeur.retenirPhoto(trouvaille.fiche, trouvaille.photo)
            } catch (_: ErreurFfi.Refuse) {
                // Photo ou fiche disparue depuis : rien à retenir.
            }
        }
        oublier(vues)
    }

    /** Retire de la revue des photos revues, ou dont la fiche n'existe plus. */
    fun oublier(photos: Collection<Trouvaille>) = changerARevoir { it - photos.toSet() }

    private companion object {
        const val ACTIFS = "photos.services"
        const val A_REVOIR = "photos.a_revoir"
    }
}
