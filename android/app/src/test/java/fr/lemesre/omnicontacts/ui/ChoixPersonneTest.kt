// [utest->req~relier-une-relation~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class ChoixPersonneTest {
    private fun ranger(recherche: String, vararg noms: String) =
        debutsDeMotDAbord(noms.map { ResumeFicheFfi(it, it, it, null, null) }, recherche).map { it.nom }

    @Test
    fun `un prenom exact passe avant ceux qui le contiennent et personne n est ecarte`() {
        val autres = (1..25).map { "Élise Fictive$it" }.toTypedArray()

        assertEquals(listOf("Lise Exemple") + autres, ranger("lise", *autres, "Lise Exemple"))
    }

    @Test
    fun `le nom et le prenom inverses ou sans accent passent aussi devant`() {
        assertEquals(listOf("EXEMPLE Élise", "Annélise Témoin"), ranger("elise", "Annélise Témoin", "EXEMPLE Élise"))
        assertEquals(listOf("Lise Exemple", "Élise Exemple"), ranger("Lise Ex", "Élise Exemple", "Lise Exemple"))
    }

    @Test
    fun `une recherche par numero garde l ordre des noms`() {
        assertEquals(listOf("Alix", "Basile"), ranger("06 39", "Alix", "Basile"))
    }
}
