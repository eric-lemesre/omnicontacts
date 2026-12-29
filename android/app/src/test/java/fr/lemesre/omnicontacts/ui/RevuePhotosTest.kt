// [utest->req~revue-des-photos-recuperees~1]
// [utest->req~lancement-recuperation~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.DemandesFfi
import fr.lemesre.omnicontacts.photos.Trouvaille
import org.junit.Assert.assertEquals
import org.junit.Test

class RevuePhotosTest {
    private fun photo(fiche: String, photo: String, dejaRetenue: Boolean = false) =
        ARevoir(Trouvaille(fiche, photo), "Alix", "Gravatar", dejaRetenue)

    @Test
    fun `une photo deja retenue n est pas remplacee d emblee`() {
        assertEquals(listOf("a 1"), cocheesDEmblee(listOf(photo("a", "1"), photo("a", "2"), photo("b", "3", dejaRetenue = true))))
    }

    @Test
    fun `cocher une photo decoche l autre de la meme fiche`() {
        assertEquals(listOf("b 3", "a 2"), basculer(listOf("a 1", "b 3"), Trouvaille("a", "2")))
        assertEquals(listOf("b 3"), basculer(listOf("a 1", "b 3"), Trouvaille("a", "1")))
    }

    @Test
    fun `l annonce nomme les serveurs interroges`() {
        assertEquals(
            "Jusqu'à 2 demandes partiront de ce téléphone vers mastodon.example.",
            annonce(DemandesFfi(2u, listOf("mastodon.example"))),
        )
        assertEquals(true, annonce(DemandesFfi(20u, List(10) { "h$it.example" })).endsWith("h7.example et 2 autres."))
    }
}
