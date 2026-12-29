// [utest->req~edition-par-blocs~1]
package fr.lemesre.omnicontacts.ui

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class RouesDateTest {
    private val jour = LocalDate.of(2026, 12, 28)

    @Test
    fun `une date garde son ecriture, avec ou sans annee`() {
        val textes = listOf("1959-02-27", "--02-29", "0987-01-05")

        assertEquals(textes, textes.map { DateChoisie.depuis(it, jour).texte })
    }

    @Test
    fun `un texte qui n est pas une date part du jour meme`() {
        assertEquals(listOf("2026-12-28", "2026-12-28", "2026-12-28"), listOf("vers 1980", "1980-13-01", null).map { DateChoisie.depuis(it, jour).texte })
    }

    @Test
    fun `un mois plus court ramene au dernier jour`() {
        val fin = DateChoisie(31, 1, 2023, avecAnnee = true)

        assertEquals("2023-02-28", fin.copy(mois = 2).ajustee().texte)
        assertEquals("--02-29", fin.copy(mois = 2, avecAnnee = false).ajustee().texte)
    }

    @Test
    fun `le titre donne le jour de la semaine quand l annee est connue`() {
        assertEquals("vendredi 27 février 1959", DateChoisie.depuis("1959-02-27").titre)
        assertEquals("27 février", DateChoisie.depuis("--02-27").titre)
    }
}
