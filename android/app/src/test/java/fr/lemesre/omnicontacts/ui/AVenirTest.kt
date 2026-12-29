// Dates à venir : ordre et texte, éprouvés sur la JVM.
// [utest->req~a-venir-triee-et-cherchee~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.DateAVenirFfi
import fr.lemesre.omnicontacts.coeur.DateFfi
import fr.lemesre.omnicontacts.coeur.RappelFfi
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class AVenirTest {
    private fun date(nom: String, dans: UInt, annees: UInt? = null, rappel: RappelFfi = RappelFfi.SUIVRE) =
        DateAVenirFfi(nom, nom, DateFfi("naissance", "Anniversaire", "--02-29", null, 2u, 29u), dans, annees, rappel)

    private val dates = listOf(
        date("Zoé", 1u, 30u),
        date("Élise", 2u, null, RappelFfi.JAMAIS),
        date("Eva", 3u, 50u),
        date("Alix", 4u, 30u),
    )

    private fun noms(reglage: ReglageAVenir) = ranger(dates.reversed(), reglage).map { it.nom }

    @Test
    fun `chaque tri a son ordre et l'age inconnu vient en dernier`() {
        assertEquals(
            listOf(listOf("Zoé", "Élise", "Eva", "Alix"), listOf("Eva", "Zoé", "Alix", "Élise"), listOf("Alix", "Élise", "Eva", "Zoé")),
            TriAVenir.entries.map { noms(ReglageAVenir(it)) },
        )
    }

    @Test
    fun `des noces ne se classent pas parmi les ages`() {
        val noces = date("Zoé", 1u, 40u).let { it.copy(date = it.date.copy(code = "mariage")) }

        assertEquals(listOf("Alix", "Zoé"), ranger(listOf(noces, date("Alix", 4u, 30u)), ReglageAVenir(TriAVenir.AGE)).map { it.nom })
    }

    @Test
    fun `une personne enlevee des rappels se masque`() {
        assertEquals(listOf("Zoé", "Eva", "Alix"), noms(ReglageAVenir(masquerEnlevees = true)))
    }

    // [utest->req~signes-de-naissance~1]
    @Test
    fun `les signes connus se suivent et leur absence ne laisse rien`() {
        val nue = DateFfi("naissance", "Anniversaire", "--04-01", null, 4u, 1u)

        assertEquals(
            listOf("Bélier · Chien", "Bélier", null),
            listOf(nue.copy(astrologique = "Bélier", chinois = "Chien"), nue.copy(astrologique = "Bélier"), nue).map(::signes),
        )
    }

    @Test
    fun `l'echeance donne le jour fete et non celui de naissance`() {
        assertEquals("samedi 28 février, dans 2 jours, 40 ans", echeance(date("Alix", 2u, 40u), LocalDate.of(2026, 2, 26)))
        assertEquals("dimanche 1er mars, aujourd'hui", echeance(date("Alix", 0u, 0u), LocalDate.of(2026, 3, 1)))
    }
}
