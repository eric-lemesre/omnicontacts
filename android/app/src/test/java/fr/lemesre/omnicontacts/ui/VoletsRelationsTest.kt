// [utest->req~relations-de-la-fiche-au-choix~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.CategorieFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class VoletsRelationsTest {
    @Test
    fun `un volet se retient et ce qui est inconnu est deplie`() {
        val voulus = lireVolets(null) + (CategorieFfi.TRAVAIL to Volet.REPLIE) + (CategorieFfi.SANTE to Volet.MASQUE)

        assertEquals(voulus, lireVolets(ecrireVolets(voulus)))
        assertEquals(setOf(Volet.DEPLIE), lireVolets("TRAVAIL:AUTRE,INCONNUE:MASQUE").values.toSet())
    }

    // [utest->req~sections-repliables~2]
    @Test
    fun `un titre a virgule reste replie et l ancien reglage se relit`() {
        val sections = setOf("Famille", "tri:Garage du Port, SARL")

        assertEquals(sections, lireReplis(ecrireReplis(sections)))
        assertEquals(setOf("Favoris", "Famille"), lireReplis("Favoris,Famille"))
        assertEquals(emptySet<String>(), lireReplis(null))
    }
}
