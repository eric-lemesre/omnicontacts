// [utest->req~classements-pro-perso~2]
package fr.lemesre.omnicontacts.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class MoyensPreferesTest {
    @Test
    fun `mettre un moyen en premier garde l ordre des autres`() {
        assertEquals(listOf("c", "a", "b"), enTete(listOf("a", "b", "c"), "c"))
        assertEquals(listOf("a"), enTete(emptyList(), "a"))
    }
}
