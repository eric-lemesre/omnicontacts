// « Qui recontacter ? » : textes, éprouvés sur la JVM.
// [utest->req~qui-recontacter~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.RelanceFfi
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class RecontacterTest {
    @Test
    fun `l'anciennete se dit en jours, puis en mois, puis en annees`() {
        assertEquals(
            listOf("aujourd'hui", "hier", "il y a 60 jours", "il y a 2 mois", "il y a 24 mois", "il y a 2 ans"),
            listOf(0L, 1L, 60L, 61L, 729L, 730L).map(::ilYA),
        )
    }

    @Test
    fun `une relance donne le dernier echange et le rythme`() {
        val jour = LocalDate.of(2026, 4, 1)
        val relance = RelanceFfi("a", "Alix", 30u, jour.toEpochDay() - 45, -15)

        assertEquals("Dernier échange il y a 45 jours · chaque mois", detailRelance(relance, jour))
        assertEquals("Aucun échange noté · tous les 10 jours", detailRelance(relance.copy(rythme = 10u, dernierEchange = null), jour))
    }
}
