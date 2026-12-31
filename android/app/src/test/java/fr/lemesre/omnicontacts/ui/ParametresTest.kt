// Paramètres et leur recherche, sans appareil.
package fr.lemesre.omnicontacts.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParametresTest {
    private fun ecrans(recherche: String) = chercherParametres(recherche).map { it.ecran }.distinct()

    // [utest->req~parametres-reunis~1]
    @Test
    fun `une recherche descend jusqu aux options sans accents ni casse`() {
        assertEquals(listOf(Trouve("Drapeau du pays devant l'indicatif", "Affichage", Ecran.Noms)), chercherParametres("DRAP"))
        assertEquals(listOf(Ecran.Rappels), ecrans("a l'avance"))
        assertEquals(listOf(Ecran.Decisions), ecrans("doublon"))
        assertEquals(listOf(Ecran.Noms), ecrans("majuscule"))
    }

    // [utest->req~parametres-reunis~1]
    @Test
    fun `rien ne repond a une recherche vide ou inconnue`() {
        assertTrue(chercherParametres("  ").isEmpty())
        assertTrue(chercherParametres("xyz").isEmpty())
    }

    // [utest->req~parametres-reunis~1]
    @Test
    fun `chaque ecran se trouve par son titre`() {
        PARAMETRES.forEach { assertTrue(it.titre, it.ecran in ecrans(it.titre)) }
    }
}
