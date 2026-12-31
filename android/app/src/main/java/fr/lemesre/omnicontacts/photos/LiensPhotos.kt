// Services où l'utilisateur va lui-même chercher une photo : le profil ou la
// recherche s'ouvre dans leur application, et l'image revient par « Partager ».
// L'application n'y lit rien. Sans Android : éprouvé sur la JVM.
// [impl->req~liens-vers-les-services-de-photos~2]
package fr.lemesre.omnicontacts.photos

import java.net.URI
import java.net.URISyntaxException
import java.net.URLEncoder

/** Ce qu'un toucher ouvre : une adresse, au besoin dans le [navigateur], ou une application par son paquet. */
data class LienPhotos(val service: String, val detail: String, val adresse: String?, val paquet: String?, val navigateur: Boolean = false)

private data class Service(val nom: String, val hote: String, val recherche: String, val paquet: String? = null)

private val SERVICES = listOf(
    Service("LinkedIn", "linkedin.com", "https://www.linkedin.com/search/results/people/?keywords=", "com.linkedin.android"),
    Service("Facebook", "facebook.com", "https://www.facebook.com/search/people/?q=", "com.facebook.katana"),
    Service("Google Photos", "photos.google.com", "https://photos.google.com/search/"),
)

/** Applications de ces services, où une photo de profil ne se partage pas : le navigateur est alors proposé aussi. */
val APPLICATIONS_DE_PROFILS: Set<String> = SERVICES.mapNotNull { it.paquet }.toSet()

/** Photothèques sans adresse de recherche : seule leur application s'ouvre. */
val PHOTOTHEQUES: Map<String, String> = mapOf("app.alextran.immich" to "Immich", "com.synology.projectkailash" to "Synology Photos")

/** Adresse sûre d'un site de la fiche chez cet hôte, ou null. */
private fun profil(site: String, hote: String): String? {
    val adresse = site.trim().let { if ("://" in it) it else "https://$it" }.replaceFirst(Regex("^http://", RegexOption.IGNORE_CASE), "https://")
    val lue = try {
        URI(adresse)
    } catch (_: URISyntaxException) {
        return null
    }
    val sien = lue.host?.lowercase() ?: return null
    return adresse.takeIf { lue.scheme.equals("https", ignoreCase = true) && lue.userInfo == null && (sien == hote || sien.endsWith(".$hote")) }
}

/** Liens d'une personne : son profil si la fiche le donne, sinon la recherche de son [nom] ; sans nom, rien à chercher. */
fun liensPhotos(nom: String?, sites: List<String>, installes: Set<String>): List<LienPhotos> =
    SERVICES.flatMap { service ->
        val profil = sites.firstNotNullOfOrNull { profil(it, service.hote) }
        val lien = when {
            profil != null -> LienPhotos(service.nom, "Ouvrir le profil", profil, null)
            nom.isNullOrBlank() -> null
            else -> LienPhotos(service.nom, "Chercher « $nom »", service.recherche + URLEncoder.encode(nom, "UTF-8").replace("+", "%20"), null)
        }
        listOfNotNull(
            lien,
            lien?.takeIf { service.paquet in installes }
                ?.copy(service = "${service.nom}, dans le navigateur", detail = "Pour partager la photo d'un appui long, si le site le permet", navigateur = true),
        )
    } + PHOTOTHEQUES.filterKeys { it in installes }.map { (paquet, service) -> LienPhotos(service, "Ouvrir l'application", null, paquet) }
