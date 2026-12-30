// [utest->req~textes-sans-vide~1]
package fr.lemesre.omnicontacts.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeTest {
    @Test
    fun `la hauteur de ligne suit la taille du texte`() {
        val hauteurs = listOf(TEXTES.bodyLarge, TEXTES.bodyMedium, TEXTES.bodySmall).map { it.lineHeight }

        assertEquals(listOf(true, true, true), hauteurs.map { it.isEm })
    }
}
