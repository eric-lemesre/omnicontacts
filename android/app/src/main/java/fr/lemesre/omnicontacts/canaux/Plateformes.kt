// Plateformes et réseaux où un contact se désigne par un nom de compte :
// leur adresse de profil, et le compte tiré d'une adresse collée. Le cœur
// les garde comme d'autres messageries, sous leur nom. Code pur, éprouvé sur
// la JVM.
// [impl->req~identifiants-de-plateformes~1]
package fr.lemesre.omnicontacts.canaux

import java.net.URI
import java.net.URISyntaxException

/**
 * Plateforme : son [nom], aussi son code, ses [hotes], ce qui précède le
 * compte dans l'adresse de son profil, la forme d'un compte et les
 * applications qui l'ouvrent. [exemple] guide la saisie.
 */
class Plateforme(
    val nom: String,
    val hotes: List<String>,
    val exemple: String,
    val paquets: List<String>,
    private val chemin: String = "",
    private val forme: Regex = COMPTE,
    private val recherche: String? = null,
    val aide: String = "Ouvrez son profil, puis « Partager » ou « Copier le lien ».",
    private val prive: Boolean = false,
    private val profil: (String) -> String?,
) {
    /** Adresse du profil, ou null si ce compte n'en a pas. */
    fun adresse(compte: String): String? = if (forme.matches(compte)) profil(ActionsCanaux.encoder(compte, "@")) else null

    /**
     * Où chercher [nom] : la recherche de la plateforme, à défaut celle du web
     * limitée à ses pages ; null si ses comptes n'ont pas de page publique.
     */
    fun chercher(nom: String): String? = when {
        nom.isBlank() || prive -> null
        recherche != null -> recherche + ActionsCanaux.encoder(nom)
        hotes.isEmpty() -> WEB + ActionsCanaux.encoder("\"$nom\" ${this.nom}")
        else -> WEB + ActionsCanaux.encoder("site:${hotes.first()} \"$nom\"")
    }

    /** Compte que désigne une adresse de cette plateforme, ou null. */
    fun compte(adresse: URI): String? {
        val hote = adresse.host?.lowercase() ?: return null
        if (hotes.none { hote == it || hote.endsWith(".$it") }) return null
        val segments = adresse.path.orEmpty().split('/').filter { it.isNotEmpty() }
        // Un compte Facebook sans nom : « profile.php?id=123 ».
        if (segments.singleOrNull() == "profile.php") return Regex("(?:^|&)id=(\\d+)").find(adresse.query.orEmpty())?.groupValues?.get(1)
        val lu = when {
            chemin.isEmpty() -> segments.singleOrNull()
            segments.firstOrNull() == chemin -> segments.getOrNull(1)
            else -> null
        }
        return lu?.removePrefix("@")?.takeIf { forme.matches(it) && it.lowercase() !in PAGES }
    }

    companion object {
        private const val WEB = "https://duckduckgo.com/?q="

        /** Pages de ces sites qui ne sont pas des comptes. */
        private val PAGES = setOf(
            "about", "events", "explore", "features", "groups", "help", "home", "login", "marketplace", "messages",
            "notifications", "p", "pages", "people", "profile", "reel", "reels", "search", "settings", "share", "stories", "watch",
        )

        /** Lettres de toute langue, chiffres, point, tiret et souligné : rien qui change le sens d'une adresse. */
        private val COMPTE = Regex("[\\p{L}\\p{N}._-]{1,100}")
    }
}

object Plateformes {
    private val MASTODON = Regex("@?([A-Za-z0-9_.-]+)@([A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,})")

    val TOUTES: List<Plateforme> = listOf(
        // Un nom Discord n'a pas d'adresse ; seul l'identifiant numérique en a une.
        Plateforme("Discord", listOf("discord.com"), "nom ou identifiant numérique", listOf("com.discord"), "users", aide = "Dans Discord, ouvrez son profil et copiez son nom d'utilisateur. Seuls ses contacts le voient : il ne se cherche pas.", prive = true) { compte ->
            compte.takeIf { Regex("\\d{17,20}").matches(it) }?.let { "https://discord.com/users/$it" }
        },
        Plateforme("LinkedIn", listOf("linkedin.com"), "prenom-nom-123", listOf("com.linkedin.android"), "in", recherche = "https://www.linkedin.com/search/results/people/?keywords=") { "https://www.linkedin.com/in/$it/" },
        Plateforme("Facebook", listOf("facebook.com", "fb.com"), "prenom.nom", listOf("com.facebook.katana"), recherche = "https://www.facebook.com/search/people/?q=") { compte ->
            if (compte.all { it.isDigit() }) "https://www.facebook.com/profile.php?id=$compte" else "https://www.facebook.com/$compte"
        },
        Plateforme("Messenger", listOf("m.me"), "prenom.nom", listOf("com.facebook.orca"), aide = "C'est le plus souvent le même compte que sur Facebook.", prive = true) { "https://m.me/$it" },
        Plateforme("Instagram", listOf("instagram.com"), "prenom_nom", listOf("com.instagram.android")) { "https://www.instagram.com/$it/" },
        Plateforme("X", listOf("x.com", "twitter.com"), "nom", listOf("com.twitter.android"), recherche = "https://x.com/search?f=user&q=") { "https://x.com/$it" },
        Plateforme("Mastodon", emptyList(), "nom@serveur.org", listOf("org.joinmastodon.android"), forme = MASTODON) { compte ->
            MASTODON.matchEntire(compte)?.destructured?.let { (nom, serveur) -> "https://${serveur.lowercase()}/@$nom" }
        },
        Plateforme("Bluesky", listOf("bsky.app"), "nom.bsky.social", listOf("xyz.blueskyweb.app"), "profile", recherche = "https://bsky.app/search?q=") { "https://bsky.app/profile/$it" },
        Plateforme("Threads", listOf("threads.com", "threads.net"), "nom", listOf("com.instagram.barcelona"), recherche = "https://www.threads.com/search?q=") { "https://www.threads.com/@$it" },
        Plateforme("Snapchat", listOf("snapchat.com"), "nom", listOf("com.snapchat.android"), "add", aide = "Dans Snapchat, ouvrez son profil : le nom d'utilisateur est sous le nom affiché.", prive = true) { "https://www.snapchat.com/add/$it" },
        Plateforme("TikTok", listOf("tiktok.com"), "nom", listOf("com.zhiliaoapp.musically"), recherche = "https://www.tiktok.com/search/user?q=") { "https://www.tiktok.com/@$it" },
        Plateforme("YouTube", listOf("youtube.com"), "nom", listOf("com.google.android.youtube"), recherche = "https://www.youtube.com/results?search_query=") { "https://www.youtube.com/@$it" },
        Plateforme("GitHub", listOf("github.com"), "nom", listOf("com.github.android"), recherche = "https://github.com/search?type=users&q=") { "https://github.com/$it" },
        Plateforme("GitLab", listOf("gitlab.com"), "nom", emptyList()) { "https://gitlab.com/$it" },
        Plateforme("Threema", listOf("threema.id"), "ABCD1234", listOf("ch.threema.app"), aide = "Son identifiant de huit caractères se lit sur la fiche du contact dans Threema.", prive = true, forme = Regex("[*A-Za-z0-9]{8}")) { "https://threema.id/$it" },
    )

    /** Plateforme de ce nom, quelle que soit la casse ; null pour une messagerie qui a son propre type. */
    fun de(code: String): Plateforme? = TOUTES.firstOrNull { it.nom.equals(code, ignoreCase = true) }

    /**
     * Compte à enregistrer d'après ce qui est saisi ou collé : une adresse de
     * profil rend son compte, un nom perd son « @ ». Ce qui n'est pas reconnu
     * reste tel quel.
     */
    fun compte(plateforme: Plateforme, saisi: String): String {
        val texte = saisi.trim()
        return lire(texte)?.let(plateforme::compte) ?: if (plateforme.nom == "Mastodon") texte else texte.removePrefix("@")
    }

    /** Compte de cette plateforme que donne un des [sites] de la fiche, ou null. */
    fun parmi(plateforme: Plateforme, sites: List<String>): String? = sites.firstNotNullOfOrNull { lire(it.trim())?.let(plateforme::compte) }

    /** Première adresse de profil reconnue dans un texte partagé ou copié : sa plateforme et son compte. */
    fun reconnaitre(texte: String): Pair<Plateforme, String>? = texte.split(Regex("\\s+")).firstNotNullOfOrNull { mot ->
        lire(mot)?.let { adresse -> TOUTES.firstNotNullOfOrNull { plateforme -> plateforme.compte(adresse)?.let { plateforme to it } } }
    }

    private fun lire(texte: String): URI? = try {
        // Sans barre, c'est un nom : « nom.bsky.social » n'est pas une adresse de site.
        if ('/' in texte) URI(if ("://" in texte) texte else "https://$texte") else null
    } catch (_: URISyntaxException) {
        null
    }
}
