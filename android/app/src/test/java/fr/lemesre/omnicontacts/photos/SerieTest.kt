// [utest->req~photos-manquantes-en-serie~1]
package fr.lemesre.omnicontacts.photos

import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class SerieTest {
    private fun fiche(id: String, nom: String = "Nom $id") = ResumeFicheFfi(id, nom, nom, null, null)

    @Test
    fun `les proches puis les favoris passent devant, sans ceux qui ont une photo, sont passes ou n ont pas de nom`() {
        val fiches = listOf(fiche("a"), fiche("b"), fiche("c"), fiche("d"), fiche("e"), fiche("f", "f@exemple.org"), fiche("g", "+33 6 39 98 00 00"))

        val restantes = manquantes(fiches, illustrees = setOf("a"), passees = setOf("b"), premiers = listOf(setOf("e"), setOf("d", "e")))

        assertEquals(listOf("e", "d", "c"), restantes.map { it.id })
    }

    @Test
    fun `une attente se retient une demi-heure`() {
        val attente = Attente("fiche", "Google Photos", 1_000)

        assertEquals(attente, Attente.lire(attente.texte))
        assertEquals(listOf(true, false, false), listOf(1_801_000L, 1_801_001L, 999L).map(attente::tient))
        assertEquals(null, Attente.lire("fiche"))
    }
}
