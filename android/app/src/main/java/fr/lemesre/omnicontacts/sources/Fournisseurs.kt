// Fournisseurs proposés à l'ajout d'un carnet : leur serveur suffit, le
// carnet se découvre avec l'identifiant et le mot de passe. Chaque serveur a
// répondu à la découverte (RFC 6764) le 2026-12-28.
// [impl->req~decouverte-du-carnet~1]
package fr.lemesre.omnicontacts.sources

/** Fournisseur de carnets ; sans serveur connu, l'utilisateur le saisit. */
data class Fournisseur(val nom: String, val serveur: String?, val aide: String = AIDE) {
    companion object {
        private const val AIDE =
            "Si votre compte est protégé par une double authentification, créez un mot de passe d'application " +
                "dans ses réglages de sécurité."

        /** Fournisseur dont l'utilisateur donne l'adresse. */
        val AUTRE = Fournisseur("Autre", null, "Adresse du serveur, ou celle du carnet lui-même. $AIDE")

        val TOUS = listOf(
            Fournisseur("Murena", "https://murena.io"),
            Fournisseur("Nextcloud", null, "Adresse de votre Nextcloud, par exemple cloud.exemple.org. $AIDE"),
            Fournisseur("Disroot", "https://cloud.disroot.org"),
            Fournisseur("Fastmail", "https://carddav.fastmail.com", "Fastmail demande un mot de passe d'application."),
            Fournisseur("GMX (gmx.com)", "https://carddav.gmx.com"),
            Fournisseur("GMX (gmx.net, gmx.de…)", "https://carddav.gmx.net"),
            Fournisseur(
                "iCloud",
                "https://contacts.icloud.com",
                "Apple demande un mot de passe pour application, créé sur account.apple.com.",
            ),
            Fournisseur("Infomaniak", "https://sync.infomaniak.com"),
            Fournisseur("Kolab Now", "https://apps.kolabnow.com"),
            Fournisseur("mailbox.org", "https://dav.mailbox.org"),
            Fournisseur("Posteo", "https://posteo.de:8443"),
            Fournisseur("Runbox", "https://dav.runbox.com"),
            Fournisseur("WEB.DE", "https://carddav.web.de"),
            AUTRE,
        )

        /** Adresse saisie, complétée du schéma quand il manque. */
        fun adresse(saisie: String): String = saisie.trim().let { if ("://" in it) it else "https://$it" }

        /** Nom d'une source nouvelle, distinct de ceux des sources en place. */
        fun nomLibre(souhaite: String, pris: Collection<String>): String =
            generateSequence(1) { it + 1 }.map { if (it == 1) souhaite else "$souhaite $it" }.first { it !in pris }
    }
}
