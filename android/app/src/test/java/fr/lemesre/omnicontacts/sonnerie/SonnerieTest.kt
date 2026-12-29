// [utest->req~sonnerie-d-un-contact~1]
package fr.lemesre.omnicontacts.sonnerie

import org.junit.Assert.assertEquals
import org.junit.Test

class SonnerieTest {
    private val duTelephone = "content://settings/system/ringtone"

    @Test
    fun `le silence ne se confond pas avec la sonnerie du telephone`() {
        assertEquals("", aEnregistrer(null, duTelephone))
        assertEquals(null, aEnregistrer(duTelephone, duTelephone))
    }

    @Test
    fun `chaque choix se retrouve tel quel`() {
        for (choix in listOf(null, duTelephone, "content://media/1")) {
            assertEquals(choix, aMontrer(aEnregistrer(choix, duTelephone), duTelephone))
        }
    }
}
