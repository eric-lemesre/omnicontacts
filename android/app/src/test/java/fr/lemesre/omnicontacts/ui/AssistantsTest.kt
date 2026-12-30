// [utest->req~assistants-de-services~1]
package fr.lemesre.omnicontacts.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class AssistantsTest {
    @Test
    fun `la page des cles s ouvre sur le serveur saisi, quelle que soit son ecriture`() {
        assertEquals(
            listOf("https://photos.exemple.org/user-settings?isOpen=api-keys", "http://192.168.1.20:2283/user-settings?isOpen=api-keys"),
            listOf("photos.exemple.org/", " http://192.168.1.20:2283/api/ ").map(::pageDesCles),
        )
    }
}
