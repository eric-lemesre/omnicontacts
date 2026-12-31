// Verrouillage : moment où il s'applique, éprouvé sur la JVM.
// [utest->req~verrouillage~1]
package fr.lemesre.omnicontacts.protection

import org.junit.Assert.assertEquals
import org.junit.Test

class ProtectionTest {
    @Test
    fun `une absence d'une minute verrouille et une plus courte non`() {
        assertEquals(listOf(false, true), listOf(ABSENCE_TOLEREE - 1, ABSENCE_TOLEREE).map { verrouillerAuRetour(true, 1_000, 1_000 + it) })
    }

    @Test
    fun `sans sortie ou sans verrou rien ne se verrouille`() {
        assertEquals(listOf(false, false), listOf(verrouillerAuRetour(true, null, 1_000_000), verrouillerAuRetour(false, 0, 1_000_000)))
    }

    // [utest->req~verrouillage~1]
    @Test
    fun `un départ ne compte qu'une fois`() {
        val absence = Absence().apply { partir(0) }
        assertEquals(listOf(true, false), List(2) { absence.revenir(true, ABSENCE_TOLEREE) })
    }

    // [utest->req~captures-interdites~1]
    @Test
    fun `tout est eteint au depart`() {
        assertEquals(listOf(false, false), ReglageProtection().run { listOf(verrou, sansCapture) })
    }
}
