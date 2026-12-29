// [utest->req~photo-poussee-redimensionnee~1]
package fr.lemesre.omnicontacts.photos

import org.junit.Assert.assertEquals
import org.junit.Test

class CadrageTest {
    @Test
    fun `sans geste, le carre prend tout le petit cote, au milieu`() {
        assertEquals(Triple(200, 0, 600), Cadrage().carre(largeur = 1000, hauteur = 600))
    }

    @Test
    fun `glisser vers la droite montre la gauche de l image, sans en sortir`() {
        val glisse = Cadrage().deplace(dx = 5f, dy = 0f, facteur = 1f, largeur = 1000, hauteur = 600)

        assertEquals(Triple(0, 0, 600), glisse.carre(1000, 600))
    }

    @Test
    fun `agrandir deux fois retient un carre deux fois plus petit, au meme centre`() {
        val agrandi = Cadrage().deplace(dx = 0f, dy = 0f, facteur = 2f, largeur = 1000, hauteur = 600)

        assertEquals(Triple(350, 150, 300), agrandi.carre(1000, 600))
    }

    @Test
    fun `reduire au dela de l image n a pas d effet`() {
        assertEquals(Cadrage(), Cadrage().deplace(dx = 0f, dy = 0f, facteur = 0.2f, largeur = 600, hauteur = 600))
    }

    @Test
    fun `une capture tres longue est reduite pour tenir en memoire`() {
        assertEquals(2, echantillon(largeur = 1440, hauteur = 30000))
        assertEquals(1, echantillon(largeur = 3000, hauteur = 2000))
    }
}
