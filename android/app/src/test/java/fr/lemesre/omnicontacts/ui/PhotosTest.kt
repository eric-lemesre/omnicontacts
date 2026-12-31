// [utest->req~photo-manuelle~2]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class PhotosTest {
    private fun fiche(id: String, nom: String) = ResumeFicheFfi(id, nom, nom, null, null)

    private val fiches = listOf(fiche("a", "Zoé Martin"), fiche("b", "Basile Durand"), fiche("c", "Zoé"))

    private fun ids(texte: String, derniere: String?) = proposees(fiches, texte, derniere).map { it.id }

    @Test
    fun `le contact nomme avec l image passe avant le dernier ouvert`() {
        assertEquals(listOf("a", "b"), ids("Photo de zoe MARTIN, été 2025", derniere = "b"))
    }

    @Test
    fun `un seul prenom ne suffit pas a proposer un contact`() {
        assertEquals(emptyList<String>(), ids("Zoé en vacances", derniere = null))
    }

    @Test
    fun `une fiche disparue n est plus proposee`() {
        assertEquals(emptyList<String>(), ids("", derniere = "z"))
    }
}
