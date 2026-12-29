// Échéance et texte des rappels, éprouvés sur la JVM.
// [utest->req~rappels-d-anniversaire~1]
package fr.lemesre.unicontacts.rappels

import fr.lemesre.unicontacts.coeur.DateAVenirFfi
import fr.lemesre.unicontacts.coeur.DateFfi
import fr.lemesre.unicontacts.coeur.PorteeRappelsFfi
import fr.lemesre.unicontacts.coeur.RappelFfi
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class RappelsTest {
    private val neuf = LocalTime.of(9, 0)

    private fun le(texte: String) = ZonedDateTime.of(java.time.LocalDateTime.parse(texte), ZoneId.of("Europe/Paris"))

    @Test
    fun `l'echeance passee se reporte au lendemain`() {
        val prochaines = listOf("2026-04-01T08:59", "2026-04-01T09:00").map { Rappels.prochaine(le(it), neuf) }

        assertEquals(listOf(le("2026-04-01T09:00"), le("2026-04-02T09:00")), prochaines)
    }

    @Test
    fun `une heure sautee au passage a l'heure d'ete se reporte apres`() {
        assertEquals(le("2026-03-29T03:30"), Rappels.prochaine(le("2026-03-28T12:00"), LocalTime.of(2, 30)))
    }

    @Test
    fun `le rappel manque telephone eteint se fait encore le jour meme une seule fois`() {
        val midi = le("2026-04-01T12:00")

        val dus = listOf(null, LocalDate.of(2026, 3, 31), LocalDate.of(2026, 4, 1)).map { Rappels.du(midi, neuf, it) }

        assertEquals(listOf(true, true, false), dus)
        assertEquals(false, Rappels.du(le("2026-04-01T08:00"), neuf, null))
    }

    @Test
    fun `une ligne dit qui quoi quand et l'age`() {
        fun date(code: String, libelle: String, dans: UInt, annees: UInt?) =
            DateAVenirFfi("a", "Alix", DateFfi(code, libelle, "--04-01", null, 4u, 1u), dans, annees, RappelFfi.SUIVRE)

        assertEquals(
            listOf(
                "Alix : anniversaire aujourd'hui, 40 ans",
                "Alix : anniversaire demain",
                "Alix : fête du prénom dans 3 jours",
                "Alix : anniversaire aujourd'hui, 1 an",
            ),
            listOf(
                date("naissance", "Anniversaire", 0u, 40u),
                date("naissance", "Anniversaire", 1u, null),
                date("fete", "Fête du prénom", 3u, 12u),
                date("naissance", "Anniversaire", 0u, 1u),
            ).map(Rappels::ligne),
        )
    }

    @Test
    fun `le reglage se relit et l'illisible reprend l'origine`() {
        val regle = ReglageRappels(true, PorteeRappelsFfi.TOUS, LocalTime.of(7, 45), 7, chaqueJour = true, toutesDates = true)
        val mauvais = mapOf("rappels.portee" to "AUTRE", "rappels.heure" to "9999", "rappels.avance" to "-3")

        assertEquals(regle, ReglageRappels.depuis(regle.textes()::get))
        assertEquals(ReglageRappels(), ReglageRappels.depuis(mauvais::get))
    }
}
