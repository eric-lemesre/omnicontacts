// [utest->req~portrait-du-telephone~1]
package fr.lemesre.omnicontacts.photos

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotosTelephoneTest {
    @Test
    fun `une photo se reduit sans descendre sous la taille affichee`() {
        assertEquals(4, reduction(largeur = 1000, hauteur = 800, cote = 180))
        assertEquals(1, reduction(largeur = 300, hauteur = 300, cote = 180))
    }

    @Test
    fun `une photo plus petite que l affichage, ou illisible, n est pas reduite`() {
        assertEquals(1, reduction(largeur = 96, hauteur = 96, cote = 180))
        assertEquals(1, reduction(largeur = -1, hauteur = -1, cote = 180))
    }
}
