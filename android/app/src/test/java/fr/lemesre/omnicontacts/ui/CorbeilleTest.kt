package fr.lemesre.omnicontacts.ui

import org.junit.Assert.assertEquals
import org.junit.Test

private const val JOUR = 24 * 60 * 60 * 1000L

class CorbeilleTest {
    // [utest->req~corbeille-de-trente-jours~1]
    @Test
    fun `le temps restant compte les jours entamés`() {
        assertEquals("Effacé dans 30 jours", resteEnCorbeille(30 * JOUR, 0))
        assertEquals("Effacé dans 2 jours", resteEnCorbeille(30 * JOUR, 28 * JOUR + 1))
        assertEquals("Effacé dans moins d'un jour", resteEnCorbeille(30 * JOUR, 29 * JOUR))
        assertEquals("Effacé dans moins d'un jour", resteEnCorbeille(0, JOUR))
    }
}
