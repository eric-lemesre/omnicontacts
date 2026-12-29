// [utest->req~revue-des-photos-recuperees~1]
package fr.lemesre.unicontacts.ui

import fr.lemesre.unicontacts.photos.Trouvaille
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
}
