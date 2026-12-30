// [utest->req~identifiants-de-plateformes~1]
package fr.lemesre.omnicontacts.canaux

import fr.lemesre.omnicontacts.ui.comptesAilleurs
import org.junit.Assert.assertEquals
import org.junit.Test

class PlateformesTest {
    private fun compte(nom: String, saisi: String) = Plateformes.compte(checkNotNull(Plateformes.de(nom)), saisi)

    @Test
    fun `une adresse collee rend le compte et un nom perd son arobase`() {
        val lus = listOf(
            compte("LinkedIn", "https://fr.linkedin.com/in/zoé-exemple/?trk=x"),
            compte("Facebook", "https://www.facebook.com/profile.php?ref=1&id=100012345678901"),
            compte("Instagram", " @zoe.exemple "),
            compte("Bluesky", "zoe.bsky.social"),
            compte("Mastodon", "@zoe@exemple.org"),
        )

        assertEquals(listOf("zoé-exemple", "100012345678901", "zoe.exemple", "zoe.bsky.social", "@zoe@exemple.org"), lus)
    }

    @Test
    fun `chaque compte ouvre son profil et un nom Discord n en a pas`() {
        val adresses = listOf(
            "linkedin" to "zoé",
            "Facebook" to "100012345678901",
            "Mastodon" to "@zoe@Exemple.org",
            "Discord" to "123456789012345678",
            "Discord" to "zoe",
        ).map { (code, compte) -> ActionsCanaux.uri(code, compte) }

        assertEquals(
            listOf(
                "https://www.linkedin.com/in/zo%C3%A9/",
                "https://www.facebook.com/profile.php?id=100012345678901",
                "https://exemple.org/@zoe",
                "https://discord.com/users/123456789012345678",
                null,
            ),
            adresses,
        )
    }

    @Test
    fun `un compte malicieux n ouvre rien et un site imite n est pas reconnu`() {
        assertEquals(null, ActionsCanaux.uri("Instagram", "zoe/../../x?y=1#z"))
        assertEquals(null, ActionsCanaux.uri("Mastodon", "zoe@exemple.org/x"))
        assertEquals(null, Plateformes.parmi(checkNotNull(Plateformes.de("GitHub")), listOf("https://github.com.exemple.org/zoe", "github.com/zoe/projet")))
    }

    @Test
    fun `un identifiant numerique ne passe pas pour un numero de telephone`() {
        val canal = canal("Discord", "0612345678")

        assertEquals(listOf(listOf(canal), listOf(canal("appel", "0612345678"))), DetectionCanaux.parCoordonnee(listOf(canal, canal("appel", "0612345678"))))
    }

    // [utest->req~assistant-de-compte~1]
    @Test
    fun `un profil partage se reconnait dans son texte, pas une autre page`() {
        fun lu(texte: String) = Plateformes.reconnaitre(texte)?.let { (plateforme, compte) -> "${plateforme.nom} $compte" }

        assertEquals("Instagram zoe.ex", lu("Voyez le profil de Zoé https://www.instagram.com/zoe.ex?igsh=abc merci"))
        assertEquals("Snapchat zoe", lu("https://www.snapchat.com/add/zoe"))
        assertEquals(listOf(null, null, null), listOf("https://www.facebook.com/share/1AbC/", "https://www.instagram.com/explore/", "bonjour").map(::lu))
    }

    // [utest->req~assistant-de-compte~1]
    @Test
    fun `la recherche part chez la plateforme, sinon sur le web, et nulle part si ses comptes sont prives`() {
        val adresses = listOf("GitHub", "Instagram", "Mastodon", "Discord").map { checkNotNull(Plateformes.de(it)).chercher("Zoé & Co") }

        assertEquals(
            listOf(
                "https://github.com/search?type=users&q=Zo%C3%A9%20%26%20Co",
                "https://duckduckgo.com/?q=site%3Ainstagram.com%20%22Zo%C3%A9%20%26%20Co%22",
                "https://duckduckgo.com/?q=%22Zo%C3%A9%20%26%20Co%22%20Mastodon",
                null,
            ),
            adresses,
        )
    }

    // [utest->req~assistant-de-compte~1]
    @Test
    fun `les noms pris ailleurs sont proposes, sans numero ni doublon`() {
        val canaux = listOf(canal("telegram", "@zoe"), canal("Mastodon", "zoe@exemple.org"), canal("Facebook", "1000123"), canal("signal", "+33639980000"), canal("GitHub", "zex"))

        assertEquals(listOf("zoe"), comptesAilleurs(canaux, checkNotNull(Plateformes.de("GitHub"))))
    }

    private fun canal(code: String, identifiant: String) =
        fr.lemesre.omnicontacts.coeur.CanalFfi("$code:$identifiant", code, code, identifiant, null, true, false, false)
}
