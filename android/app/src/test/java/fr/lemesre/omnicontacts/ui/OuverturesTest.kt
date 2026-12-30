// [utest->req~applications-dans-leur-tache~1]
package fr.lemesre.omnicontacts.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class OuverturesTest {
    @Test
    fun `seuls les ecrans de l application restent dans sa tache`() {
        val cibles = listOf("fr.lemesre.omnicontacts", "org.exemple.sms", null)

        assertEquals(listOf(false, true, true), cibles.map { horsDeLApplication(it, "fr.lemesre.omnicontacts") })
    }
}
