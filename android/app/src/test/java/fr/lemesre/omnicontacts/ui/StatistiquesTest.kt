// Statistiques des anniversaires, éprouvées sur la JVM.
// [utest->req~statistiques-des-anniversaires~1]
package fr.lemesre.omnicontacts.ui

import fr.lemesre.omnicontacts.coeur.DateAVenirFfi
import fr.lemesre.omnicontacts.coeur.DateFfi
import fr.lemesre.omnicontacts.coeur.RappelFfi
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class StatistiquesTest {
    /** Un jeudi. */
    private val jour = LocalDate.of(2026, 12, 31)

    private fun naissance(dans: UInt, annees: UInt?, signe: String? = null, code: String = "naissance"): DateAVenirFfi {
        val fete = jour.plusDays(dans.toLong())
        val date = DateFfi(code, code, "", null, fete.monthValue.toUByte(), fete.dayOfMonth.toUByte(), signe)
        return DateAVenirFfi("$dans", "$dans", date, dans, annees, RappelFfi.SUIVRE)
    }

    private fun comptes(dates: List<DateAVenirFfi>, avecSignes: Boolean = true) =
        statistiques(dates, jour, avecSignes).associate { r -> r.titre to r.parts.filter { it.second > 0 } }

    @Test
    fun `l'age compte est celui du jour et non du prochain anniversaire`() {
        val ages = comptes(listOf(naissance(0u, 40u), naissance(1u, 40u), naissance(2u, null)))["Par âge"]

        assertEquals(listOf("30 à 39 ans" to 1, "40 à 49 ans" to 1), ages)
    }

    @Test
    fun `mois et jours se comptent et les noces n'y sont pas`() {
        val lus = comptes(listOf(naissance(0u, null), naissance(1u, null), naissance(2u, 10u, code = "mariage")))

        assertEquals(
            mapOf("Par mois" to listOf("Janvier" to 1, "Décembre" to 1), "Jour du prochain anniversaire" to listOf("Jeudi" to 1, "Vendredi" to 1)),
            lus,
        )
    }

    @Test
    fun `les signes suivent leur nombre et se taisent si on les masque`() {
        val dates = listOf(naissance(1u, null, "Lion"), naissance(2u, null, "Bélier"), naissance(3u, null, "Lion"))

        assertEquals(listOf(listOf("Lion" to 2, "Bélier" to 1), null), listOf(true, false).map { comptes(dates, it)["Par signe"] })
    }

    @Test
    fun `sans anniversaire il n'y a rien a compter`() {
        assertEquals(emptyList<Repartition>(), statistiques(emptyList(), jour, true))
    }
}
