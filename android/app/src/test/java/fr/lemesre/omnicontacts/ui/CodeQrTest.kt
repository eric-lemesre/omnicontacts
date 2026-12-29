// [utest->req~code-qr-d-un-contact~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.CodeQrFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class CodeQrTest {
    @Test
    fun `les cases noires voisines d une ligne font un seul trait`() {
        val code = CodeQrFfi(3u, listOf(true, true, false, false, false, false, true, false, true))

        assertEquals(listOf(Triple(0, 0, 2), Triple(0, 2, 1), Triple(2, 2, 1)), traits(code))
    }
}
