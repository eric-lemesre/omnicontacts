// [utest->req~membres-d-un-groupe~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.RepereTriFfi
import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class MembresTest {
    private val reperes = listOf(
        RepereTriFfi("a", "", "", "", listOf("Club", "Club/Chorale"), emptyList()),
        RepereTriFfi("b", "", "", "", listOf("Club"), emptyList()),
        RepereTriFfi("c", "", "", "", emptyList(), emptyList()),
    )

    @Test
    fun `chaque groupe compte ses contacts`() {
        assertEquals(mapOf("Club" to 2, "Club/Chorale" to 1), effectifs(reperes))
        assertEquals(listOf("Aucun contact", "1 contact", "2 contacts"), (0..2).map(::contacts))
    }

    @Test
    fun `seuls les membres directs sont coches et l ordre recu est garde`() {
        val fiches = listOf("c", "a", "b").map { ResumeFicheFfi(it, it, it, null, null) }

        val membres = membresACocher(fiches, reperes, "Club/Chorale")

        assertEquals(listOf("c" to false, "a" to true, "b" to false), membres.map { it.id to it.cochee })
        assertEquals(listOf("", "Club", "Club"), membres.map { it.precision })
    }
}
