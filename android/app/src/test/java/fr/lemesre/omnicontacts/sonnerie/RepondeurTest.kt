package fr.lemesre.omnicontacts.sonnerie

import org.junit.Assert.assertEquals
import org.junit.Test

class RepondeurTest {
    // [utest->req~appels-au-repondeur~1]
    @Test
    fun `l'action dit ce qu'elle fera`() {
        assertEquals("Envoyer ses appels au répondeur", ReglageRepondeur(false) {}.action)
        assertEquals("Laisser sonner ses appels", ReglageRepondeur(true) {}.action)
    }
}
