// [utest->req~groupes-suivis~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.BilanGroupesFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class GroupesSuivisTest {
    @Test
    fun `une relecture dit ce qu'elle a change et rien d'autre`() {
        assertEquals("Rien n'a changé", resume(BilanGroupesFfi(0u, 0u)))
        assertEquals("1 contact rangé", resume(BilanGroupesFfi(1u, 0u)))
        assertEquals("3 contacts rangés, 1 contact sorti d'un groupe", resume(BilanGroupesFfi(3u, 1u)))
    }
}
