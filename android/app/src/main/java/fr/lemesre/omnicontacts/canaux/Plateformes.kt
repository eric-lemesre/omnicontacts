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
 * applications qui l'ouvrent. [exemple] guide la saisie. [code] la désigne
 * dans la fiche ; [arobase] : le compte s'y garde avec son « @ ».
 */
class Plateforme(
    val nom: String,
    val hotes: List<String>,
    val exemple: String,
    val paquets: List<String>,
    private val chemin: String = "",
    private val forme: Regex = COMPTE,
    private val recherche: String? = null,
    private val web: Boolean = true,
    val aide: String = "Ouvrez son profil, puis « Partager » ou « Copier le lien ».",
    val code: String = nom,
    private val arobase: Boolean = false,
    private val profil: (String) -> String?,
) {
    /** Adresse du profil, ou null si ce compte n'en a pas. */
    fun adresse(compte: String): String? =
        sansArobase(compte).takeIf { forme.matches(it) }?.let { profil(ActionsCanaux.encoder(it, "@")) }

    private fun sansArobase(compte: String) = if (arobase) compte.removePrefix("@") else compte

    /** Compte tel que la fiche le garde. */
    fun range(saisi: String): String = when {
        forme === MASTODON -> saisi
        !arobase -> saisi.removePrefix("@")
        // Un numéro reste un numéro.
        else -> saisi.removePrefix("@").let { if (forme.matches(it)) "@$it" else saisi }
    }

    /** Recherche de [nom] chez la plateforme ; null si elle n'en offre pas à une adresse. */
    fun chercher(nom: String): String? = recherche?.takeIf { nom.isNotBlank() }?.plus(ActionsCanaux.encoder(nom))

    /**
     * Recherche de [nom] sur le web : parmi les profils de la plateforme, ou,
     * s'ils ne sont pas publics, les pages où la personne donne son compte.
     * Null si ces comptes ne s'y trouvent pas.
     */
    fun chercherSurLeWeb(nom: String): String? = when {
        nom.isBlank() || !web -> null
        chemin == NON_PUBLIC || hotes.isEmpty() -> WEB + ActionsCanaux.encoder("\"$nom\" ${this.nom}")
        else -> WEB + ActionsCanaux.encoder("site:${hotes.first()} \"$nom\"")
    }

    /** Compte que désigne une adresse de cette plateforme, ou null. */
    fun compte(adresse: URI): String? {
        val hote = adresse.host?.lowercase() ?: return null
        if (hotes.none { hote == it || hote.endsWith(".$it") }) return null
        val segments = (if (chemin == FRAGMENT) adresse.fragment.orEmpty().substringBefore('?') else adresse.path.orEmpty()).split('/').filter { it.isNotEmpty() }
        // Un compte Facebook sans nom : « profile.php?id=123 ».
        if (segments.singleOrNull() == "profile.php") return Regex("(?:^|&)id=(\\d+)").find(adresse.query.orEmpty())?.groupValues?.get(1)
        val lu = when {
            chemin.isEmpty() || chemin == FRAGMENT -> segments.singleOrNull()
            segments.firstOrNull() == chemin.removePrefix("!") -> segments.getOrNull(1)
            else -> null
        }
        return lu?.removePrefix("@")?.takeIf { forme.matches(it) && it.lowercase() !in PAGES }?.let(::range)
    }

    companion object {
        /** Le compte se lit après le « # » de l'adresse. */
        const val FRAGMENT = "#"

        /** Chemin des profils Discord, que seul un membre connecté voit. */
        const val NON_PUBLIC = "!users"

        val MASTODON = Regex("@?([A-Za-z0-9_.-]+)@([A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,})")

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
    val TOUTES: List<Plateforme> = listOf(
        // Un nom Discord n'a pas d'adresse ; seul l'identifiant numérique en a une.
        Plateforme("Discord", listOf("discord.com"), "nom ou identifiant numérique", listOf("com.discord"), Plateforme.NON_PUBLIC, aide = "Discord ne cherche pas par le vrai nom. Dans l'application, ouvrez son profil depuis un serveur ou un message, puis copiez son nom d'utilisateur.") { compte ->
            compte.takeIf { Regex("\\d{17,20}").matches(it) }?.let { "https://discord.com/users/$it" }
        },
        Plateforme("LinkedIn", listOf("linkedin.com"), "prenom-nom-123", listOf("com.linkedin.android"), "in", recherche = "https://www.linkedin.com/search/results/people/?keywords=") { "https://www.linkedin.com/in/$it/" },
        Plateforme("Facebook", listOf("facebook.com", "fb.com"), "prenom.nom", listOf("com.facebook.katana"), recherche = "https://www.facebook.com/search/people/?q=") { compte ->
            if (compte.all { it.isDigit() }) "https://www.facebook.com/profile.php?id=$compte" else "https://www.facebook.com/$compte"
        },
        Plateforme("Messenger", listOf("m.me", "facebook.com", "fb.com"), "prenom.nom", listOf("com.facebook.orca"), recherche = "https://www.facebook.com/search/people/?q=", web = false, aide = "C'est le plus souvent le même compte que sur Facebook : le lien de ce profil convient.") { "https://m.me/$it" },
        Plateforme("Instagram", listOf("instagram.com"), "prenom_nom", listOf("com.instagram.android")) { "https://www.instagram.com/$it/" },
        Plateforme("X", listOf("x.com", "twitter.com"), "nom", listOf("com.twitter.android"), recherche = "https://x.com/search?f=user&q=") { "https://x.com/$it" },
        Plateforme("Mastodon", emptyList(), "nom@serveur.org", listOf("org.joinmastodon.android"), forme = Plateforme.MASTODON) { compte ->
            Plateforme.MASTODON.matchEntire(compte)?.destructured?.let { (nom, serveur) -> "https://${serveur.lowercase()}/@$nom" }
        },
        Plateforme("Bluesky", listOf("bsky.app"), "nom.bsky.social", listOf("xyz.blueskyweb.app"), "profile", recherche = "https://bsky.app/search?q=") { "https://bsky.app/profile/$it" },
        Plateforme("Threads", listOf("threads.com", "threads.net"), "nom", listOf("com.instagram.barcelona"), recherche = "https://www.threads.com/search?q=") { "https://www.threads.com/@$it" },
        Plateforme("Snapchat", listOf("snapchat.com"), "nom", listOf("com.snapchat.android"), "add", aide = "Dans Snapchat, ouvrez son profil : le nom d'utilisateur est sous le nom affiché.") { "https://www.snapchat.com/add/$it" },
        Plateforme("TikTok", listOf("tiktok.com"), "nom", listOf("com.zhiliaoapp.musically"), recherche = "https://www.tiktok.com/search/user?q=") { "https://www.tiktok.com/@$it" },
        Plateforme("YouTube", listOf("youtube.com"), "nom", listOf("com.google.android.youtube"), recherche = "https://www.youtube.com/results?search_query=") { "https://www.youtube.com/@$it" },
        Plateforme("GitHub", listOf("github.com"), "nom", listOf("com.github.android"), recherche = "https://github.com/search?type=users&q=") { "https://github.com/$it" },
        Plateforme("GitLab", listOf("gitlab.com"), "nom", emptyList()) { "https://gitlab.com/$it" },
        Plateforme("Threema", listOf("threema.id"), "ABCD1234", listOf("ch.threema.app"), aide = "Son identifiant de huit caractères se lit sur la fiche du contact dans Threema.", web = false, forme = Regex("[*A-Za-z0-9]{8}")) { "https://threema.id/$it" },
    )

    /** Messageries qui ont leur propre type, et où la personne peut n'avoir donné qu'un nom de compte. */
    private val MESSAGERIES: List<Plateforme> = listOf(
        Plateforme("Signal", emptyList(), "@nom.42", emptyList(), forme = Regex("[A-Za-z_][A-Za-z0-9_]{2,31}\\.\\d{2,}"), web = false, code = "signal", arobase = true, aide = "Un nom Signal ne se cherche pas : il se demande. La personne le lit dans Signal, sous son profil.") { null },
        Plateforme("Telegram", listOf("t.me", "telegram.me"), "@nom", emptyList(), forme = Regex("[A-Za-z][A-Za-z0-9_]{4,31}"), code = "telegram", arobase = true, aide = "Dans Telegram, le nom d'utilisateur se lit sur son profil, s'il en a choisi un.") { "https://t.me/$it" },
        Plateforme("Matrix", listOf("matrix.to"), "@nom:serveur.org", emptyList(), Plateforme.FRAGMENT, forme = Regex("[A-Za-z0-9._=+-]{1,200}:[A-Za-z0-9.-]+(?::\\d{1,5})?"), web = false, code = "matrix", arobase = true, aide = "Dans Element, « Nouvelle conversation » cherche par nom sur votre serveur ; son identifiant se lit sur son profil.") { "https://matrix.to/#/@$it" },
    )

    /** Plateforme ou messagerie dont un compte se cherche avec l'assistant. */
    fun assistee(code: String): Plateforme? = de(code) ?: MESSAGERIES.firstOrNull { it.code == code }

    /** Plateforme de ce nom, quelle que soit la casse ; null pour une messagerie qui a son propre type. */
    fun de(code: String): Plateforme? = TOUTES.firstOrNull { it.nom.equals(code, ignoreCase = true) }

    /**
     * Compte à enregistrer d'après ce qui est saisi ou collé : une adresse de
     * profil rend son compte, un nom perd son « @ ». Ce qui n'est pas reconnu
     * reste tel quel.
     */
    fun compte(plateforme: Plateforme, saisi: String): String {
        val texte = saisi.trim()
        return lire(texte)?.let(plateforme::compte) ?: plateforme.range(texte)
    }

    /** Compte de cette plateforme que donne un des [sites] de la fiche, ou null. */
    fun parmi(plateforme: Plateforme, sites: List<String>): String? = sites.firstNotNullOfOrNull { lire(it.trim())?.let(plateforme::compte) }

    /** Première adresse de profil reconnue dans un texte partagé ou copié : sa plateforme et son compte. */
    fun reconnaitre(texte: String): Pair<Plateforme, String>? = texte.split(Regex("\\s+")).firstNotNullOfOrNull { mot ->
        lire(mot)?.let { adresse -> (TOUTES + MESSAGERIES).firstNotNullOfOrNull { plateforme -> plateforme.compte(adresse)?.let { plateforme to it } } }
    }

    private fun lire(texte: String): URI? = try {
        // Sans barre, c'est un nom : « nom.bsky.social » n'est pas une adresse de site.
        if ('/' in texte) URI(if ("://" in texte) texte else "https://$texte") else null
    } catch (_: URISyntaxException) {
        null
    }
}
