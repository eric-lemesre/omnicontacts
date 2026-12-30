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
    private val profil: (String) -> String?,
) {
    /** Adresse du profil, ou null si ce compte n'en a pas. */
    fun adresse(compte: String): String? = if (forme.matches(compte)) profil(ActionsCanaux.encoder(compte, "@")) else null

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
        return lu?.removePrefix("@")?.takeIf { forme.matches(it) }
    }

    companion object {
        /** Lettres de toute langue, chiffres, point, tiret et souligné : rien qui change le sens d'une adresse. */
        private val COMPTE = Regex("[\\p{L}\\p{N}._-]{1,100}")
    }
}

object Plateformes {
    private val MASTODON = Regex("@?([A-Za-z0-9_.-]+)@([A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,})")

    val TOUTES: List<Plateforme> = listOf(
        // Un nom Discord n'a pas d'adresse ; seul l'identifiant numérique en a une.
        Plateforme("Discord", listOf("discord.com"), "nom ou identifiant numérique", listOf("com.discord"), "users") { compte ->
            compte.takeIf { Regex("\\d{17,20}").matches(it) }?.let { "https://discord.com/users/$it" }
        },
        Plateforme("LinkedIn", listOf("linkedin.com"), "prenom-nom-123", listOf("com.linkedin.android"), "in") { "https://www.linkedin.com/in/$it/" },
        Plateforme("Facebook", listOf("facebook.com", "fb.com"), "prenom.nom", listOf("com.facebook.katana")) { compte ->
            if (compte.all { it.isDigit() }) "https://www.facebook.com/profile.php?id=$compte" else "https://www.facebook.com/$compte"
        },
        Plateforme("Messenger", listOf("m.me"), "prenom.nom", listOf("com.facebook.orca")) { "https://m.me/$it" },
        Plateforme("Instagram", listOf("instagram.com"), "prenom_nom", listOf("com.instagram.android")) { "https://www.instagram.com/$it/" },
        Plateforme("X", listOf("x.com", "twitter.com"), "nom", listOf("com.twitter.android")) { "https://x.com/$it" },
        Plateforme("Mastodon", emptyList(), "nom@serveur.org", listOf("org.joinmastodon.android"), forme = MASTODON) { compte ->
            MASTODON.matchEntire(compte)?.destructured?.let { (nom, serveur) -> "https://${serveur.lowercase()}/@$nom" }
        },
        Plateforme("Bluesky", listOf("bsky.app"), "nom.bsky.social", listOf("xyz.blueskyweb.app"), "profile") { "https://bsky.app/profile/$it" },
        Plateforme("Threads", listOf("threads.com", "threads.net"), "nom", listOf("com.instagram.barcelona")) { "https://www.threads.com/@$it" },
        Plateforme("Snapchat", listOf("snapchat.com"), "nom", listOf("com.snapchat.android"), "add") { "https://www.snapchat.com/add/$it" },
        Plateforme("TikTok", listOf("tiktok.com"), "nom", listOf("com.zhiliaoapp.musically")) { "https://www.tiktok.com/@$it" },
        Plateforme("YouTube", listOf("youtube.com"), "nom", listOf("com.google.android.youtube")) { "https://www.youtube.com/@$it" },
        Plateforme("GitHub", listOf("github.com"), "nom", listOf("com.github.android")) { "https://github.com/$it" },
        Plateforme("GitLab", listOf("gitlab.com"), "nom", emptyList()) { "https://gitlab.com/$it" },
        Plateforme("Threema", listOf("threema.id"), "ABCD1234", listOf("ch.threema.app"), forme = Regex("[*A-Za-z0-9]{8}")) { "https://threema.id/$it" },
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

    private fun lire(texte: String): URI? = try {
        // Sans barre, c'est un nom : « nom.bsky.social » n'est pas une adresse de site.
        if ('/' in texte) URI(if ("://" in texte) texte else "https://$texte") else null
    } catch (_: URISyntaxException) {
        null
    }
}
