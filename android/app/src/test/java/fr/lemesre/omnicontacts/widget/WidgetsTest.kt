// Widgets : personnes et dates retenues, éprouvées sur la JVM.
// [utest->req~widgets~1]
package fr.lemesre.omnicontacts.widget

import fr.lemesre.omnicontacts.coeur.DateAVenirFfi
import fr.lemesre.omnicontacts.coeur.DateFfi
import fr.lemesre.omnicontacts.coeur.RappelFfi
import fr.lemesre.omnicontacts.coeur.ResumeFicheFfi
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetsTest {
    private fun fiche(id: String) = ResumeFicheFfi(id, id, id, null, null)

    @Test
    fun `un proche favori ne parait qu'une fois, a sa place de proche`() {
        val retenues = Widgets.personnes(listOf(fiche("Alix"), fiche("Eva")), listOf(fiche("Zoé"), fiche("Élise"), fiche("Alix")))

        assertEquals(listOf("Alix", "Eva", "Élise", "Zoé"), retenues.map { it.id })
    }

    @Test
    fun `une personne enlevee des rappels n'est pas parmi les dates`() {
        val dates = RappelFfi.entries.map {
            DateAVenirFfi(it.name, it.name, DateFfi("naissance", "Anniversaire", "--04-01", null, 4u, 1u), 1u, null, it)
        }

        assertEquals(listOf("SUIVRE", "TOUJOURS"), Widgets.dates(dates).map { it.nom })
    }
}
