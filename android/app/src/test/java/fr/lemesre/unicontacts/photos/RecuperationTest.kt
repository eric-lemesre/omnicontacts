// [utest->req~fournisseurs-desactives-par-defaut~1]
// [utest->req~recuperation-a-la-demande~1]
package fr.lemesre.unicontacts.photos

import org.junit.Assert.assertEquals
import org.junit.Test

class RecuperationTest {
    @Test
    fun `sans service active, aucun n est interroge, meme choisi`() {
        assertEquals(emptySet<String>(), aInterroger(setOf("gravatar", "github"), actifs = emptySet(), arretes = emptySet()))
    }

    @Test
    fun `un service desactive ou abandonne en route n est plus interroge`() {
        assertEquals(
            setOf("github"),
            aInterroger(setOf("gravatar", "github", "gitlab"), actifs = setOf("github", "gitlab"), arretes = setOf("gitlab")),
        )
    }

    @Test
    fun `une trouvaille se relit telle qu enregistree`() {
        val trouvaille = Trouvaille("f1", "p1")

        assertEquals(trouvaille, Trouvaille.lire(trouvaille.texte))
        assertEquals(null, Trouvaille.lire("abime"))
    }
}
